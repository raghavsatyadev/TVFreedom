package io.github.raghavsatyadev.tvfreedom.ui

import androidx.lifecycle.viewModelScope
import io.github.raghavsatyadev.tvfreedom.store.PickedLocalFile
import io.github.raghavsatyadev.tvfreedom.tv.AppOps
import io.github.raghavsatyadev.tvfreedom.tv.FileOps
import io.github.raghavsatyadev.tvfreedom.tv.OpenMediaResult
import io.github.raghavsatyadev.tvfreedom.tv.TvFile
import io.github.raghavsatyadev.tvfreedom.tv.TvFileKind
import io.github.raghavsatyadev.tvfreedom.tv.TvOps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class FilesUi(
    val currentDir: String = FileOps.DIR_DOWNLOAD,
    val files: List<TvFile> = emptyList(),
    val loading: Boolean = false,
    val transferLabel: String = "",
    val transferProgress: Float? = null,
    val offerVlcFor: TvFile? = null,
)

internal fun TvFreedomViewModel.setFiles(f: FilesUi.() -> FilesUi) = update { copy(files = files.f()) }

fun TvFreedomViewModel.openFiles(initialDir: String = state.files.currentDir) {
    update { copy(screen = Screen.FILES, notice = "") }
    browseTvDir(initialDir)
}

fun TvFreedomViewModel.browseTvDir(dir: String) {
    val clean = FileOps.sanitizeRemoteDir(dir)
    setFiles { copy(currentDir = clean, loading = true) }
    viewModelScope.launch {
        try {
            val t = ensureConnected() ?: return@launch tell("Lost connection to the TV.")
            val list = withContext(Dispatchers.IO) { FileOps(t).list(clean) }
            setFiles { copy(files = list) }
        } catch (e: Exception) {
            tell("Could not list $clean: ${e.message}")
        } finally {
            setFiles { copy(loading = false) }
        }
    }
}

fun TvFreedomViewModel.goParentTvDir() {
    val cur = state.files.currentDir.trimEnd('/')
    if (cur == "/sdcard" || cur == "/storage/emulated/0") return
    val parent = cur.substringBeforeLast('/', FileOps.DIR_DOWNLOAD)
    if (parent.startsWith("/sdcard") || parent.startsWith("/storage/emulated/0")) {
        browseTvDir(parent)
    }
}

fun TvFreedomViewModel.sendFilesToTv(picked: List<PickedLocalFile>) = job("Sending files to TV") {
    if (picked.isEmpty()) return@job
    val t = ensureConnected() ?: return@job tell("Lost connection to the TV.")
    val dir = state.files.currentDir
    val total = picked.sumOf { it.sizeBytes }.coerceAtLeast(1L)
    var sentBefore = 0L
    try {
        for (file in picked) {
            setFiles { copy(transferLabel = "Sending ${file.name}", transferProgress = sentBefore.toFloat() / total) }
            val remotePath = "$dir/${file.name}"
            withContext(Dispatchers.IO) {
                t.pushFile(file.path, remotePath) { sent, _ ->
                    setFiles { copy(transferProgress = ((sentBefore + sent).toFloat() / total).coerceIn(0f, 1f)) }
                }
            }
            sentBefore += file.sizeBytes
        }
        update { copy(notice = "Sent ${picked.size} file${if (picked.size == 1) "" else "s"} to $dir.") }
        browseTvDir(dir)
    } finally {
        setFiles { copy(transferLabel = "", transferProgress = null) }
        picked.map { it.stagingDir }.distinct().forEach { d ->
            withContext(Dispatchers.IO) { storage.deletePath(d) }
        }
    }
}

fun TvFreedomViewModel.saveTvFileToPhone(file: TvFile) = job("Saving ${file.name}") {
    val t = ensureConnected() ?: return@job tell("Lost connection to the TV.")
    val tmpDir = withContext(Dispatchers.IO) { storage.tempDir("pull") }
    val local = tmpDir / file.name
    val total = file.sizeBytes.coerceAtLeast(1L)
    setFiles { copy(transferLabel = "Saving ${file.name}", transferProgress = 0f) }
    try {
        withContext(Dispatchers.IO) {
            t.pullFile(file.path, local) { got ->
                setFiles { copy(transferProgress = (got.toFloat() / total).coerceIn(0f, 1f)) }
            }
        }
        val isPic = file.kind == TvFileKind.IMAGE
        val saved = withContext(Dispatchers.IO) { platform.saveToPhone(local, file.name, file.mimeType, pictures = isPic) }
        update { copy(notice = "Saved to $saved.") }
    } finally {
        setFiles { copy(transferLabel = "", transferProgress = null) }
        withContext(Dispatchers.IO) { storage.deletePath(local) }
    }
}

fun TvFreedomViewModel.deleteTvFile(file: TvFile) = job("Deleting ${file.name}") {
    val t = ensureConnected() ?: return@job tell("Lost connection to the TV.")
    withContext(Dispatchers.IO) { FileOps(t).delete(file) }
    setFiles { copy(files = files.filterNot { it.path == file.path }) }
    update { copy(notice = "Deleted ${file.name} on TV.") }
}

fun TvFreedomViewModel.openTvFile(file: TvFile) = job("Opening ${file.name} on TV") {
    val t = ensureConnected() ?: return@job tell("Lost connection to the TV.")
    when (val res = withContext(Dispatchers.IO) { FileOps(t).openOnTv(file) }) {
        is OpenMediaResult.Opened -> update { copy(notice = "Opened on TV (${res.handler}).") }
        OpenMediaResult.NeedsPlayer -> setFiles { copy(offerVlcFor = file) }
        is OpenMediaResult.Failed -> tell(res.why)
    }
}

fun TvFreedomViewModel.dismissVlcOffer() = setFiles { copy(offerVlcFor = null) }

fun TvFreedomViewModel.installVlcFromStore() {
    setFiles { copy(offerVlcFor = null) }
    openTvStore(FileOps.VLC_PKG)
}

/** Download VLC directly from VideoLAN, verify official VideoLAN signing certificate, install on TV, and play the file. */
fun TvFreedomViewModel.installVlcFromVideoLan() = job("Installing VLC from VideoLAN") {
    val pendingFile = state.files.offerVlcFor
    setFiles { copy(offerVlcFor = null) }
    val t = ensureConnected() ?: return@job tell("Lost connection to the TV.")
    val abi = withContext(Dispatchers.IO) { TvOps(t, t.address).getprop("ro.product.cpu.abi") }
    update { copy(headline = "Finding VLC for $abi") }
    val url = withContext(Dispatchers.IO) { FileOps.resolveVlcApkUrl(platform.net, abi) }
    update { copy(headline = "Downloading VLC from VideoLAN") }
    val bytes = withContext(Dispatchers.IO) { platform.net.get(url) }
    update { copy(headline = "Checking VideoLAN signature") }
    val check = withContext(Dispatchers.IO) {
        platform.verifyApkSignature(bytes, FileOps.VLC_PKG, setOf(FileOps.VLC_CERT_SHA256))
    }
    if (!check.trusted) {
        return@job tell("Refused to install VLC: signature (${check.certSha256}) did not match VideoLAN's official signing key.")
    }
    update { copy(headline = "Installing VLC ${check.versionName} on TV") }
    val out = withContext(Dispatchers.IO) { AppOps(t).installBytes(bytes) }
    if ("Success" !in out) return@job tell("VLC install failed: $out")
    if (pendingFile != null) {
        withContext(Dispatchers.IO) { FileOps(t).openOnTv(pendingFile) }
        update { copy(notice = "Installed VLC ${check.versionName} and opened ${pendingFile.name} on TV.") }
    } else {
        update { copy(notice = "Installed VLC ${check.versionName} on TV.") }
    }
}
