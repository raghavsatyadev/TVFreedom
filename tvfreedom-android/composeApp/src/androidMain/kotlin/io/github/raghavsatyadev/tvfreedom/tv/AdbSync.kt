package io.github.raghavsatyadev.tvfreedom.tv

import io.github.muntashirakon.adb.AbsAdbConnectionManager
import io.github.muntashirakon.adb.AdbStream
import java.io.ByteArrayInputStream
import java.io.EOFException
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets

/**
 * Standard ADB sync: protocol client (SEND / DATA / DONE / RECV) over an [AbsAdbConnectionManager].
 * Streams multi-GB files chunk by chunk (64 KB packets) with exact byte progress and no shell quoting issues.
 */
internal object AdbSync {
    private const val MAX_CHUNK = 64 * 1024

    fun push(mgr: AbsAdbConnectionManager, remotePath: String, input: InputStream, totalBytes: Long, onProgress: (Long, Long) -> Unit) {
        mgr.openStream("sync:").use { s ->
            val spec = "$remotePath,0644".toByteArray(StandardCharsets.UTF_8)
            writeHeader(s, "SEND", spec.size)
            s.write(spec, 0, spec.size)
            val buf = ByteArray(MAX_CHUNK)
            var sent = 0L
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                if (n == 0) continue
                writeHeader(s, "DATA", n)
                s.write(buf, 0, n)
                sent += n
                onProgress(sent, totalBytes)
            }
            val mtime = (System.currentTimeMillis() / 1000L).toInt()
            writeHeader(s, "DONE", mtime)
            s.flush()
            val status = readHeader(s)
            if (status.first == "FAIL") {
                val msg = readExact(s, status.second).toString(StandardCharsets.UTF_8)
                throw IOException("ADB push failed: $msg")
            }
            if (status.first != "OKAY") throw IOException("ADB push unexpected reply: ${status.first}")
        }
    }

    fun pushBytes(mgr: AbsAdbConnectionManager, remotePath: String, bytes: ByteArray, onProgress: (Long, Long) -> Unit) {
        ByteArrayInputStream(bytes).use { push(mgr, remotePath, it, bytes.size.toLong(), onProgress) }
    }

    fun pushFile(mgr: AbsAdbConnectionManager, localFile: File, remotePath: String, onProgress: (Long, Long) -> Unit) {
        localFile.inputStream().buffered().use { push(mgr, remotePath, it, localFile.length(), onProgress) }
    }

    fun pull(mgr: AbsAdbConnectionManager, remotePath: String, output: OutputStream, onProgress: (Long) -> Unit) {
        mgr.openStream("sync:").use { s ->
            val pathBytes = remotePath.toByteArray(StandardCharsets.UTF_8)
            writeHeader(s, "RECV", pathBytes.size)
            s.write(pathBytes, 0, pathBytes.size)
            s.flush()
            var received = 0L
            val buf = ByteArray(MAX_CHUNK)
            while (true) {
                val (tag, len) = readHeader(s)
                when (tag) {
                    "DATA" -> {
                        var left = len
                        while (left > 0) {
                            val take = minOf(left, buf.size)
                            readInto(s, buf, take)
                            output.write(buf, 0, take)
                            left -= take
                            received += take
                        }
                        onProgress(received)
                    }
                    "DONE" -> break
                    "FAIL" -> {
                        val msg = readExact(s, len).toString(StandardCharsets.UTF_8)
                        throw IOException("ADB pull failed: $msg")
                    }
                    else -> throw IOException("ADB pull unexpected chunk: $tag")
                }
            }
            output.flush()
        }
    }

    fun pullFile(mgr: AbsAdbConnectionManager, remotePath: String, localFile: File, onProgress: (Long) -> Unit) {
        localFile.parentFile?.mkdirs()
        localFile.outputStream().buffered().use { pull(mgr, remotePath, it, onProgress) }
    }

    private fun writeHeader(s: AdbStream, id: String, value: Int) {
        val hdr = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
        hdr.put(id.toByteArray(StandardCharsets.US_ASCII), 0, 4)
        hdr.putInt(value)
        val arr = hdr.array()
        s.write(arr, 0, arr.size)
    }

    private fun readHeader(s: AdbStream): Pair<String, Int> {
        val raw = readExact(s, 8)
        val tag = String(raw, 0, 4, StandardCharsets.US_ASCII)
        val len = ByteBuffer.wrap(raw, 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
        return tag to len
    }

    private fun readExact(s: AdbStream, len: Int): ByteArray {
        val out = ByteArray(len)
        readInto(s, out, len)
        return out
    }

    private fun readInto(s: AdbStream, out: ByteArray, len: Int) {
        var off = 0
        while (off < len) {
            val n = s.read(out, off, len - off)
            if (n < 0) throw EOFException("ADB sync stream closed early")
            off += n
        }
    }
}
