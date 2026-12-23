package io.github.raghavsatyadev.tvfreedom.tv

import android.util.Log
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import io.github.muntashirakon.adb.AdbPairingRequiredException
import io.github.muntashirakon.adb.AdbStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import okio.Path
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.math.BigInteger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.cert.Certificate
import java.security.cert.CertificateFactory
import java.security.interfaces.RSAPublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64
import java.util.Date
import java.util.concurrent.TimeUnit

/** The phone's adb identity: one RSA key and self-signed certificate, made once, kept in private storage. */
class AdbKeys(dir: File) {
    private val keyFile = File(dir, "adbkey")
    private val certFile = File(dir, "adbkey.crt")
    val privateKey: PrivateKey
    val certificate: Certificate
    /** Exact 524-byte Android ADB RSAPublicKey blob, base64-encoded (matches /data/misc/adb/adb_keys). */
    val publicKeyBase64: String
    /** Colon-separated uppercase MD5 fingerprint shown on the TV's "Allow debugging?" prompt. */
    val fingerprint: String

    /** A key or certificate cut short by a crash would throw on every start, so make a new pair instead. */
    private fun readable(): Boolean = runCatching {
        KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(keyFile.readBytes()))
        certFile.inputStream().use { CertificateFactory.getInstance("X.509").generateCertificate(it) }
    }.isSuccess

    init {
        if (!keyFile.exists() || !certFile.exists() || !readable()) generate()
        privateKey = KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(keyFile.readBytes()))
        certificate = certFile.inputStream().use { CertificateFactory.getInstance("X.509").generateCertificate(it) }
        val adbPub = encodeAndroidRsaPublicKey(certificate.publicKey as RSAPublicKey)
        publicKeyBase64 = Base64.getEncoder().encodeToString(adbPub)
        fingerprint = MessageDigest.getInstance("MD5").digest(adbPub).joinToString(":") { "%02X".format(it) }
    }

    private fun generate() {
        val kp = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val name = X500Name("CN=TVFreedom")
        val now = System.currentTimeMillis()
        val holder = JcaX509v3CertificateBuilder(name, BigInteger.valueOf(now), Date(now - 86_400_000L),
            Date(now + 30L * 365 * 86_400_000L), name, kp.public)
            .build(JcaContentSignerBuilder("SHA256withRSA").build(kp.private))
        val cert = JcaX509CertificateConverter().getCertificate(holder)
        keyFile.parentFile?.mkdirs()
        keyFile.writeBytes(kp.private.encoded)
        certFile.writeBytes(cert.encoded)
    }

    /** Encode an RSA-2048 public key into AOSP's 524-byte RSAPublicKey binary struct (little-endian). */
    private fun encodeAndroidRsaPublicKey(pub: RSAPublicKey): ByteArray {
        val words = 64 // 2048 / 32
        val r32 = BigInteger.ZERO.setBit(32)
        var n = pub.modulus
        val n0inv = r32.subtract(n.modInverse(r32)).toInt()
        var rr = BigInteger.ONE.shiftLeft(2048 * 2).mod(n)
        val nWords = IntArray(words)
        val rrWords = IntArray(words)
        for (i in 0 until words) {
            val nd = n.divideAndRemainder(r32)
            n = nd[0]
            nWords[i] = nd[1].toInt()
            val rd = rr.divideAndRemainder(r32)
            rr = rd[0]
            rrWords[i] = rd[1].toInt()
        }
        val buf = ByteBuffer.allocate(524).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(words)
        buf.putInt(n0inv)
        nWords.forEach { buf.putInt(it) }
        rrWords.forEach { buf.putInt(it) }
        buf.putInt(pub.publicExponent.toInt())
        return buf.array()
    }
}

private class Manager(private val keys: AdbKeys, timeoutS: Long) : AbsAdbConnectionManager() {
    init {
        setTimeout(timeoutS, TimeUnit.SECONDS)
    }

    override fun getPrivateKey(): PrivateKey = keys.privateKey
    override fun getCertificate(): Certificate = keys.certificate
    override fun getDeviceName(): String = "TVFreedom"
}

/**
 * One TV over adb (classic ip:5555 with the "Allow debugging?" prompt, or TLS wireless debugging after pairing).
 * A fresh connection manager is made for every connect, so a reboot never leaves a stale transport behind.
 */
class AdbTv(override val host: String, override val port: Int, private val keys: AdbKeys) : Tv {
    private var mgr: Manager? = null

    /** Connect; waits up to [timeoutS] for the user to accept "Allow debugging?" on the TV. */
    override suspend fun connect(timeoutS: Long): ConnectResult = withContext(Dispatchers.IO) {
        close()
        val m = Manager(keys, timeoutS)
        try {
            Log.d(TAG, "connect $address")
            val ok = m.connect(host, port)
            Log.d(TAG, "connect $address -> $ok")
            if (ok) {
                mgr = m
                ConnectResult.Ok
            } else {
                m.close()
                ConnectResult.Failed("the TV did not answer")
            }
        } catch (e: AdbPairingRequiredException) {
            m.close()
            ConnectResult.PairingRequired
        } catch (e: Exception) {
            runCatching { m.close() }
            ConnectResult.Failed(e.message ?: e.javaClass.simpleName)
        }
    }

    override val connected get() = mgr?.isConnected == true

    /**
     * Run [cmd]. If the connection has dropped (adbd often restarts once more just after a boot, and libadb then
     * throws "connect() must be called first"), connect again once and retry. Same when adbd turns down a new
     * stream ("Stream open actively rejected", seen on a Mi Box mid-run): wait a moment and try once more.
     */
    override suspend fun sh(cmd: String): String = retry("sh $cmd") { shOnce(cmd) }

    private suspend fun <T> retry(what: String, block: suspend () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e // a timeout or cancel is an IllegalStateException too; never retry it
    } catch (e: IllegalStateException) {
        Log.d(TAG, "$what: ${e.message}; reconnecting")
        if (connect(30) != ConnectResult.Ok) throw e
        block()
    } catch (e: IOException) {
        if (e.message?.contains("rejected", ignoreCase = true) != true) throw e
        Log.d(TAG, "$what: ${e.message}; trying again")
        delay(1_500)
        if (!connected && connect(30) != ConnectResult.Ok) throw e
        block()
    }

    override suspend fun exec(cmd: String, input: ByteArray?, timeoutMs: Long): ByteArray = retry("exec $cmd") {
        withContext(Dispatchers.IO) {
            val m = mgr ?: throw IllegalStateException("not connected to $address")
            Log.d(TAG, "exec $cmd")
            withTimeout(timeoutMs) {
                m.openStream("exec:$cmd").use { s ->
                    input?.let { feed(s, it.inputStream()) } // a new stream per try, so a retry starts from byte 0
                    readAll(s)
                }
            }
        }
    }

    /** Write [input] in small packets, well under any adbd's maximum payload. */
    private fun feed(s: AdbStream, input: InputStream) {
        val buf = ByteArray(4 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            s.write(buf, 0, n)
        }
        s.flush()
    }

    private suspend fun shOnce(cmd: String): String = withContext(Dispatchers.IO) {
        val m = mgr ?: throw IllegalStateException("not connected to $address")
        Log.d(TAG, "sh $cmd")
        withTimeout(120_000) {
            m.openStream("shell:$cmd").use { s -> readAll(s).toString(Charsets.UTF_8).replace("\r\n", "\n").trim() }
        }
    }

    /**
     * Read a stream to its end, working around two libadb-android 3.1.1 races:
     * - When the TV's close arrives while output is still queued, libadb only sets a private "pending close"
     *   flag. Once the queue is drained, read() waits forever. So pending close plus nothing left counts as the end.
     * - read() throws "Stream closed." instead of returning -1 if the close lands between its checks.
     */
    private fun readAll(s: AdbStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        while (true) {
            val n = try {
                if (drained(s)) -1 else s.read(buf, 0, buf.size)
            } catch (e: IOException) {
                if (s.isClosed) -1 else throw e
            }
            if (n < 0) break
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    /** The TV has closed [s] and every byte it sent has been read (nothing more can arrive after a close). */
    private fun drained(s: AdbStream): Boolean {
        val pending = pendingClose?.let { runCatching { it.getBoolean(s) }.getOrDefault(false) } ?: false
        return s.isClosed || (pending && s.available() == 0)
    }

    /** Open a persistent exec stream for bidirectional line-based commands (Remote helper). */
    override suspend fun openInteractive(cmd: String): InteractiveStream = retry("interactive $cmd") {
        withContext(Dispatchers.IO) {
            val m = mgr ?: throw IllegalStateException("not connected to $address")
            val stream = m.openStream("exec:$cmd")
            AdbInteractiveStream(stream)
        }
    }

    override suspend fun pushBytes(remotePath: String, bytes: ByteArray, onProgress: (Long, Long) -> Unit) =
        retry("push $remotePath") {
            withContext(Dispatchers.IO) {
                val m = mgr ?: throw IllegalStateException("not connected to $address")
                runCatching { AdbSync.pushBytes(m, remotePath, bytes, onProgress) }.getOrElse {
                    exec("head -c ${bytes.size} > ${HomeOps.quote(remotePath)}", bytes, 180_000)
                    onProgress(bytes.size.toLong(), bytes.size.toLong())
                }
            }
        }

    override suspend fun pushFile(localPath: Path, remotePath: String, onProgress: (Long, Long) -> Unit) =
        retry("pushFile $remotePath") {
            withContext(Dispatchers.IO) {
                val m = mgr ?: throw IllegalStateException("not connected to $address")
                AdbSync.pushFile(m, localPath.toFile(), remotePath, onProgress)
            }
        }

    override suspend fun pullFile(remotePath: String, localPath: Path, onProgress: (Long) -> Unit) =
        retry("pullFile $remotePath") {
            withContext(Dispatchers.IO) {
                val m = mgr ?: throw IllegalStateException("not connected to $address")
                AdbSync.pullFile(m, remotePath, localPath.toFile(), onProgress)
            }
        }

    /** Reboot the TV and drop this connection (the daemon goes away with it). */
    override suspend fun reboot(): Unit = withContext(Dispatchers.IO) {
        try {
            mgr?.openStream("reboot:")?.close()
        } catch (e: Exception) {
            Log.d(TAG, "reboot $address: ${e.message ?: e.javaClass.simpleName}")
        } finally {
            close()
        }
    }

    override fun close() {
        runCatching { mgr?.close() }
        mgr = null
    }

    companion object {
        private const val TAG = "tvfreedom.adb"

        /** libadb's private AdbStream.mPendingClose (see [readAll]); null if a library update renamed it. */
        private val pendingClose = runCatching {
            AdbStream::class.java.getDeclaredField("mPendingClose").apply { isAccessible = true }
        }.getOrNull()

        /** Android 11+ wireless debugging: pair once with the 6-digit code the TV shows. */
        suspend fun pair(host: String, port: Int, code: String, keys: AdbKeys): String = withContext(Dispatchers.IO) {
            val m = Manager(keys, 30)
            try {
                if (m.pair(host, port, code.trim())) "paired" else "pairing failed"
            } catch (e: Exception) {
                "pairing failed: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                runCatching { m.close() }
            }
        }
    }
}

private class AdbInteractiveStream(private val s: AdbStream) : InteractiveStream {
    private val reader = BufferedReader(InputStreamReader(s.openInputStream(), Charsets.UTF_8))
    private val writeLock = Any()

    override val isOpen: Boolean get() = !s.isClosed

    override suspend fun writeLine(line: String) = withContext(Dispatchers.IO) {
        synchronized(writeLock) {
            if (s.isClosed) return@withContext
            val bytes = (line + "\n").toByteArray(Charsets.UTF_8)
            s.write(bytes, 0, bytes.size)
            s.flush()
        }
    }

    override suspend fun readLine(): String? = withContext(Dispatchers.IO) {
        runCatching { reader.readLine() }.getOrNull()
    }

    override fun close() {
        runCatching { s.close() }
    }
}
