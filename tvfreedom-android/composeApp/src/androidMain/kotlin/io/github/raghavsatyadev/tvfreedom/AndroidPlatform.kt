package io.github.raghavsatyadev.tvfreedom

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.ContextCompat
import io.github.raghavsatyadev.tvfreedom.ai.ClaudeClassifier
import io.github.raghavsatyadev.tvfreedom.ai.NanoClassifier
import io.github.raghavsatyadev.tvfreedom.ai.NoOpTermuxApkInstaller
import io.github.raghavsatyadev.tvfreedom.ai.TermuxApkInstaller
import io.github.raghavsatyadev.tvfreedom.ai.TermuxClaude
import io.github.raghavsatyadev.tvfreedom.core.Classifier
import io.github.raghavsatyadev.tvfreedom.flow.RunService
import io.github.raghavsatyadev.tvfreedom.store.ApkInspector
import io.github.raghavsatyadev.tvfreedom.store.ApkSigCheck
import io.github.raghavsatyadev.tvfreedom.store.Assets
import io.github.raghavsatyadev.tvfreedom.store.Brand
import io.github.raghavsatyadev.tvfreedom.store.Images
import io.github.raghavsatyadev.tvfreedom.store.LauncherDownload
import io.github.raghavsatyadev.tvfreedom.store.Net
import io.github.raghavsatyadev.tvfreedom.store.PhoneLocation
import io.github.raghavsatyadev.tvfreedom.store.Prefs
import io.github.raghavsatyadev.tvfreedom.store.Settings
import io.github.raghavsatyadev.tvfreedom.store.Storage
import io.github.raghavsatyadev.tvfreedom.store.httpBytes
import io.github.raghavsatyadev.tvfreedom.tv.AndroidTvLink
import io.github.raghavsatyadev.tvfreedom.ui.AppPlatform
import io.github.raghavsatyadev.tvfreedom.ui.Place
import io.github.raghavsatyadev.tvfreedom.ui.Progress
import io.github.raghavsatyadev.tvfreedom.ui.TermuxStep
import io.github.raghavsatyadev.appkit.updater.AppUpdates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** The Android side of [AppPlatform]: files, prefs, adb, the foreground service, AI and location. */
class AndroidPlatform(
    private val ctx: Context,
    override val open: StateFlow<Int>,
    override val selfUpdate: Boolean,
    updates: () -> AppUpdates,
    termuxInstaller: () -> TermuxApkInstaller = { NoOpTermuxApkInstaller },
) : AppPlatform {
    override val updates: AppUpdates by lazy(updates)
    val termuxInstaller: TermuxApkInstaller by lazy(termuxInstaller)
    override val storage = Storage(FileSystem.SYSTEM, ctx.filesDir.toOkioPath(), ctx.cacheDir.toOkioPath(),
        AndroidAssets(ctx), SharedPrefs(ctx.getSharedPreferences("tvfreedom", Context.MODE_PRIVATE)))
    override val brand = Brand(FileSystem.SYSTEM, ctx.filesDir.toOkioPath(), AndroidImages, storage.settings)
    override val link by lazy { AndroidTvLink(ctx, storage.keysDir.toFile()) }
    override val net = Net { url -> httpBytes(url) }

    override fun startJob(p: Progress) = RunService.start(ctx, p)
    override fun updateJob(p: Progress) = RunService.update(ctx, p)
    override fun stopJob() = RunService.stop(ctx)

    override fun classifier(ai: Settings.Ai, settings: Settings, waitOpen: suspend () -> Unit, log: (String) -> Unit): Classifier? =
        when (ai) {
            Settings.Ai.TERMUX -> TermuxClaude(ctx, settings.termuxModel.alias, waitOpen)
            Settings.Ai.NANO -> NanoClassifier(waitOpen)
            Settings.Ai.CLAUDE -> settings.claudeKey.takeIf { it.isNotBlank() }?.let { ClaudeClassifier(it, settings.claudeModel) }
                ?: null.also { log("no Claude API key: only the guard and the lists decide") }
            Settings.Ai.NONE -> null
        }

    override suspend fun checkAi(ai: Settings.Ai, settings: Settings, log: (String) -> Unit): String = when (ai) {
        Settings.Ai.TERMUX -> TermuxClaude(ctx, settings.termuxModel.alias).check().let { if (it == TermuxClaude.READY) "Claude is ready" else it }
        Settings.Ai.NANO -> NanoClassifier().let { n -> try { n.prepare(log) } finally { n.close() } }
        Settings.Ai.CLAUDE -> if (settings.claudeKey.isBlank()) "add a Claude API key" else verifyClaudeKey(settings.claudeKey) ?: "Claude API key verified"
        Settings.Ai.NONE -> "no AI: only the guard and the lists decide"
    }

    override suspend fun verifyClaudeKey(apiKey: String): String? = withContext(Dispatchers.IO) {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) return@withContext "Enter a Claude API key."
        val conn = runCatching {
            (URI("https://api.anthropic.com/v1/models").toURL().openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 15_000
                instanceFollowRedirects = false
                setRequestProperty("x-api-key", trimmed)
                setRequestProperty("anthropic-version", "2023-06-01")
            }
        }.getOrNull() ?: return@withContext "Could not reach Anthropic to verify this API key."
        try {
            when (val code = conn.responseCode) {
                in 200..299 -> null
                401, 403 -> "Anthropic rejected this API key. Check that it is valid and active."
                else -> "Anthropic returned HTTP $code while verifying the API key."
            }
        } catch (_: Exception) {
            "Could not reach Anthropic to verify this API key."
        } finally {
            conn.disconnect()
        }
    }

    override suspend fun termuxStep(log: (String) -> Unit): TermuxStep = TermuxClaude(ctx).probe(log)

    override fun locationGranted() =
        ContextCompat.checkSelfPermission(ctx, PhoneLocation.PERMISSION) == PackageManager.PERMISSION_GRANTED

    override suspend fun phonePlace(): Place? = PhoneLocation.find(ctx)

    private val launcher = LauncherDownload(ctx)

    override suspend fun launcherApk(log: (String) -> Unit) = launcher.get(log)

    override suspend fun saveToPhone(localFile: okio.Path, fileName: String, mimeType: String, pictures: Boolean): String =
        ApkInspector.saveToPhone(ctx, localFile, fileName, mimeType, pictures)

    override fun verifyApkSignature(apkBytes: ByteArray, expectedPkg: String, allowedSha256: Set<String>): ApkSigCheck =
        ApkInspector.verifyApkSignature(ctx, apkBytes, expectedPkg, allowedSha256)

    override val appVersionName: String
        get() = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName.orEmpty() }.getOrDefault("0.5.1")
}

private class SharedPrefs(private val p: SharedPreferences) : Prefs {
    override fun string(key: String, default: String) = p.getString(key, default) ?: default
    override fun putString(key: String, value: String) = p.edit().putString(key, value).apply()
    override fun secretString(key: String, default: String): String {
        val raw = p.getString(key, null) ?: return default
        if (raw.isEmpty()) return default
        if (raw.startsWith(ENC_PREFIX)) {
            return KeystoreSecretCipher.decrypt(raw.removePrefix(ENC_PREFIX)) ?: default
        }
        // Migrate legacy plaintext value to Android Keystore AES-GCM at rest immediately.
        putSecretString(key, raw)
        return raw
    }
    override fun putSecretString(key: String, value: String) {
        if (value.isEmpty()) {
            p.edit().remove(key).apply()
            return
        }
        val encrypted = KeystoreSecretCipher.encrypt(value)
        if (encrypted != null) {
            p.edit().putString(key, ENC_PREFIX + encrypted).apply()
        }
    }
    override fun bool(key: String, default: Boolean) = p.getBoolean(key, default)
    override fun putBool(key: String, value: Boolean) = p.edit().putBoolean(key, value).apply()

    private companion object {
        const val ENC_PREFIX = "enc:v1:"
    }
}

private object KeystoreSecretCipher {
    private const val KEYSTORE = "AndroidKeyStore"
    private const val ALIAS = "tvfreedom_secret_prefs_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128

    @Synchronized
    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        gen.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    fun encrypt(plaintext: String): String? = runCatching {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ct = cipher.doFinal(plaintext.encodeToByteArray())
        val combined = ByteArray(iv.size + ct.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(ct, 0, combined, iv.size, ct.size)
        Base64.encodeToString(combined, Base64.NO_WRAP)
    }.getOrNull()

    fun decrypt(encoded: String): String? = runCatching {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        if (combined.size <= IV_BYTES) return null
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            getOrCreateKey(),
            GCMParameterSpec(TAG_BITS, combined, 0, IV_BYTES),
        )
        cipher.doFinal(combined, IV_BYTES, combined.size - IV_BYTES).decodeToString()
    }.getOrNull()
}

private class AndroidAssets(private val ctx: Context) : Assets {
    override fun read(path: String) = ctx.assets.open(path).use { it.readBytes() }
    override fun list(dir: String) = ctx.assets.list(dir).orEmpty().toList()
}

private object AndroidImages : Images {
    override fun shrinkToPng(bytes: ByteArray, maxSide: Int): ByteArray {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "that file is not an image this phone can read" }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: error("could not read the image")
        val scale = maxSide.toFloat() / maxOf(decoded.width, decoded.height)
        val bitmap = if (scale < 1f) Bitmap.createScaledBitmap(decoded, (decoded.width * scale).toInt().coerceAtLeast(1),
            (decoded.height * scale).toInt().coerceAtLeast(1), true) else decoded
        return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    }

    override fun shrinkToJpeg(bytes: ByteArray, maxWidth: Int, quality: Int): ByteArray {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "that file is not an image this phone can read" }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxWidth) sample *= 2
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: error("could not read the image")
        val scale = maxWidth.toFloat() / maxOf(decoded.width, decoded.height)
        val bitmap = if (scale < 1f) Bitmap.createScaledBitmap(decoded, (decoded.width * scale).toInt().coerceAtLeast(1),
            (decoded.height * scale).toInt().coerceAtLeast(1), true) else decoded
        return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(60, 95), it) }.toByteArray()
    }

    override fun samplePixels(bytes: ByteArray, maxSamples: Int): IntArray {
        val b = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return IntArray(0)
        val step = maxOf(1, maxOf(b.width, b.height) / maxSamples)
        return buildList {
            for (y in 0 until b.height step step) for (x in 0 until b.width step step) add(b.getPixel(x, y))
        }.toIntArray()
    }
}
