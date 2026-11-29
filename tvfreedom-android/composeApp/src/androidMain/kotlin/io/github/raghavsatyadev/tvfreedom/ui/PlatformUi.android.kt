package io.github.raghavsatyadev.tvfreedom.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import io.github.raghavsatyadev.tvfreedom.store.ApkInspectResult
import io.github.raghavsatyadev.tvfreedom.store.ApkInspector
import io.github.raghavsatyadev.tvfreedom.store.PickedLocalFile
import kotlinx.coroutines.launch

actual fun decodeImage(bytes: ByteArray, maxWidth: Int): ImageBitmap? {
    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
    if (o.outWidth <= 0) return null
    o.inSampleSize = generateSequence(1) { it * 2 }.first { o.outWidth / it <= maxWidth }
    o.inJustDecodeBounds = false
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)?.asImageBitmap()
}

@Composable
actual fun rememberImagePicker(onPicked: (ByteArray) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { u -> ctx.contentResolver.openInputStream(u)?.use { it.readBytes() } }?.let(onPicked)
    }
    return { launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
}

@Composable
actual fun rememberApkPicker(onPicked: (ApkInspectResult) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch { onPicked(ApkInspector.inspect(ctx, uris)) }
    }
    return { launcher.launch(arrayOf("*/*")) }
}

@Composable
actual fun rememberFilesPicker(onPicked: (List<PickedLocalFile>) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch { onPicked(ApkInspector.stageLocalFiles(ctx, uris)) }
    }
    return { launcher.launch(arrayOf("*/*")) }
}

@Composable
actual fun rememberOpenUrl(): (String) -> Unit {
    val ctx = LocalContext.current
    return { url ->
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(intent)
        }
    }
}

@Composable
actual fun rememberCopyText(): (String) -> Unit {
    val ctx = LocalContext.current
    return { text ->
        runCatching {
            val cm = ctx.getSystemService(ClipboardManager::class.java)
            cm?.setPrimaryClip(ClipData.newPlainText("TVFreedom", text))
        }
    }
}

@Composable
actual fun rememberPermission(p: Permission, onResult: (Boolean) -> Unit): PermissionAsk {
    val ctx = LocalContext.current
    val name = when (p) {
        Permission.LOCATION -> Manifest.permission.ACCESS_COARSE_LOCATION
        Permission.LOCAL_NETWORK -> "android.permission.ACCESS_LOCAL_NETWORK"
    }
    val needed = p != Permission.LOCAL_NETWORK || Build.VERSION.SDK_INT >= 37
    fun check() = !needed || ContextCompat.checkSelfPermission(ctx, name) == PackageManager.PERMISSION_GRANTED
    var answered by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { answered = it; onResult(it) }
    return object : PermissionAsk {
        override val granted get() = answered || check()
        override fun ask() = launcher.launch(name)
    }
}
