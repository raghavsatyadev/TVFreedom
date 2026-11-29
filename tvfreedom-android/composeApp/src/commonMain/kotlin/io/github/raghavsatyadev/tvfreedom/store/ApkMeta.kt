package io.github.raghavsatyadev.tvfreedom.store

import okio.Path

/** One APK file staged in cache ready to stream to the TV (single APK or part of a split bundle). */
data class StagedApk(val name: String, val path: Path, val sizeBytes: Long)

/** Pre-install inspection metadata for a picked APK, split APKs, or .apks/.xapk/.apkm bundle. */
data class ApkMeta(
    val pkg: String,
    val label: String,
    val versionName: String,
    val versionCode: Long,
    val totalBytes: Long,
    val splits: List<StagedApk>,
    val stagingDir: Path,
    val sourceName: String,
)

sealed interface ApkInspectResult {
    data class Ok(val meta: ApkMeta) : ApkInspectResult
    data class Failed(val why: String) : ApkInspectResult
}

/** One local file staged from the phone's document picker to upload to the TV. */
data class PickedLocalFile(val name: String, val path: Path, val sizeBytes: Long, val stagingDir: Path)

/** Result of verifying a downloaded APK's package name and signing certificate SHA-256. */
data class ApkSigCheck(
    val pkg: String,
    val versionName: String,
    val versionCode: Long,
    val certSha256: String,
    val trusted: Boolean,
)
