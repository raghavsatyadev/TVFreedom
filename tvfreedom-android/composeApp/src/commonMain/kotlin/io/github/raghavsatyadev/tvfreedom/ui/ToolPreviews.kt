@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.tvfreedom.core.TvInfo
import io.github.raghavsatyadev.tvfreedom.store.ReleaseInfo
import io.github.raghavsatyadev.tvfreedom.tv.AccessReport
import io.github.raghavsatyadev.tvfreedom.tv.AdbClient
import io.github.raghavsatyadev.tvfreedom.tv.AppMonitorRow
import io.github.raghavsatyadev.tvfreedom.tv.AppProc
import io.github.raghavsatyadev.tvfreedom.tv.AuthorizedKey
import io.github.raghavsatyadev.tvfreedom.tv.ConnectedDevice
import io.github.raghavsatyadev.tvfreedom.tv.NetConn
import io.github.raghavsatyadev.tvfreedom.tv.NetPoint
import io.github.raghavsatyadev.tvfreedom.tv.RemoteMode
import io.github.raghavsatyadev.tvfreedom.tv.STREAMING_CATALOG
import io.github.raghavsatyadev.tvfreedom.tv.TvApp
import io.github.raghavsatyadev.tvfreedom.tv.TvFacts
import io.github.raghavsatyadev.tvfreedom.tv.TvFile
import io.github.raghavsatyadev.tvfreedom.tv.TvFileKind
import io.github.raghavsatyadev.tvfreedom.tv.TvVitals
import io.github.raghavsatyadev.tvfreedom.tv.TweaksState

private val SAMPLE_INFO = TvInfo(
    host = "192.168.1.108:5555",
    model = "MiTV-MOOR0",
    device = "taro",
    brand = "Xiaomi",
    android = "11",
    sdk = "30",
    serial = "MI123456",
)

private val SAMPLE_VITALS = TvVitals(
    cpuPct = 24,
    ramUsedMb = 980,
    ramTotalMb = 1787,
    storageUsedMb = 2400,
    storageTotalMb = 11_400,
    rxKbps = 420f,
    txKbps = 48f,
    uptimeSec = 91_200,
)

@Preview(showBackground = true)
@Composable
fun TvHubPreview() {
    TvFreedomTheme {
        TvHubContent(
            title = "Living Room TV",
            subtitle = "Android 11 · 192.168.1.108:5555",
            state = UiState(info = SAMPLE_INFO, monitor = MonitorUi(vitals = SAMPLE_VITALS)),
        )
    }
}

@Preview(showBackground = true)
@Composable
fun MonitorPreview() {
    val pts = listOf(120f, 340f, 280f, 510f, 430f, 690f, 420f).map { NetPoint(it, it * 0.12f) }
    val facts = TvFacts(
        resolution = "1920x1080",
        density = "320",
        soc = "mt9611",
        abi = "armeabi-v7a",
        securityPatch = "2025-11-05",
        wifiSsid = "HomeWiFi-5G",
        ipAddress = "192.168.1.108",
        bluetooth = listOf(ConnectedDevice("Xiaomi RC", "AA:BB:CC:11:22:33", true)),
        usb = listOf("SanDisk Ultra 64GB"),
    )
    val apps = listOf(
        AppMonitorRow(
            pkg = "com.netflix.ninja",
            uid = 10042,
            cpuPct = 11.4f,
            rssMb = 245f,
            rxBytes = 840_000_000L,
            txBytes = 12_000_000L,
            processes = listOf(AppProc(2104, 10042, 11.4f, 250_880, "com.netflix.ninja")),
            connections = listOf(NetConn("TCP", "52.84.12.40:443", "ESTABLISHED", 10042)),
        )
    )
    TvFreedomTheme {
        MonitorContent(
            state = UiState(
                info = SAMPLE_INFO,
                monitor = MonitorUi(vitals = SAMPLE_VITALS, facts = facts, netHistory = pts, apps = apps),
            )
        )
    }
}

@Preview(showBackground = true)
@Composable
fun AppsPreview() {
    val list = listOf(
        TvApp("org.smarttube.stable", "SmartTube", isUser = true, isDisabled = false, isRunning = true, guardReason = "", breakageWarning = null),
        TvApp("com.netflix.ninja", "Netflix", isUser = false, isDisabled = false, isRunning = false, guardReason = "", breakageWarning = null),
        TvApp("com.google.android.katniss", "Google Assistant", isUser = false, isDisabled = false, isRunning = true, guardReason = "voice", breakageWarning = "Stops voice search from the remote."),
    )
    TvFreedomTheme {
        AppsContent(state = UiState(info = SAMPLE_INFO, apps = AppsUi(apps = list)))
    }
}

@Preview(showBackground = true)
@Composable
fun RemoteDpadPreview() {
    TvFreedomTheme {
        RemoteContent(
            title = "Living Room TV",
            notice = "",
            remote = RemoteUi(mode = RemoteMode.DPAD, shortcuts = STREAMING_CATALOG.take(3), ready = true),
        )
    }
}

@Preview(showBackground = true)
@Composable
fun RemoteGamepadPreview() {
    TvFreedomTheme {
        RemoteContent(
            title = "Living Room TV",
            notice = "",
            remote = RemoteUi(mode = RemoteMode.GAMEPAD, shortcuts = STREAMING_CATALOG.take(3), ready = true),
        )
    }
}

@Preview(showBackground = true)
@Composable
fun FilesPreview() {
    val files = listOf(
        TvFile("Movies", "/sdcard/Download/Movies", true, 4096, "2026-11-28 20:15", TvFileKind.FOLDER, "inode/directory"),
        TvFile("Documentary_4K.mkv", "/sdcard/Download/Documentary_4K.mkv", false, 1_850_000_000L, "2026-11-29 19:00", TvFileKind.VIDEO, "video/x-matroska"),
        TvFile("SmartTube.apk", "/sdcard/Download/SmartTube.apk", false, 36_500_000L, "2026-11-29 18:10", TvFileKind.APK, "application/vnd.android.package-archive"),
    )
    TvFreedomTheme {
        FilesContent(state = UiState(info = SAMPLE_INFO, files = FilesUi(files = files)))
    }
}

@Preview(showBackground = true)
@Composable
fun TweaksPreview() {
    TvFreedomTheme {
        TweaksContent(
            state = UiState(
                info = SAMPLE_INFO,
                tweaks = TweaksUi(
                    state = TweaksState(
                        sdk = 30,
                        currentHomePkg = "com.google.android.tvlauncher",
                        stockHomePkg = "com.google.android.tvlauncher",
                        dnsEnabled = true,
                        dnsHost = "dns.adguard-dns.com",
                        fastAnimations = true,
                        animScale = "0.5",
                        freeStorageMb = 8900,
                    )
                ),
            )
        )
    }
}

@Preview(showBackground = true)
@Composable
fun ShellPreview() {
    val entries = listOf(
        ShellEntry(1L, "getprop ro.product.model", "MiTV-MOOR0"),
        ShellEntry(2L, "df -h /data", "/dev/block/dm-3  11G  2.4G  8.8G  21% /data"),
    )
    TvFreedomTheme {
        ShellContent(state = UiState(info = SAMPLE_INFO, shell = ShellUi(entries = entries)))
    }
}

@Preview(showBackground = true)
@Composable
fun AccessPreview() {
    val report = AccessReport(
        connected = listOf(
            AdbClient("192.168.1.37", 49122, 5555, isThisPhone = true, markedMine = true),
            AdbClient("192.168.1.50", 51404, 5555, isThisPhone = false, markedMine = false),
        ),
        keys = listOf(
            AuthorizedKey("This phone (TVFreedom)", "A2:37:F4:1B:78:70:38:6B:55:CE:A6:FC:38:79:ED:6E", "just now", true, ""),
            AuthorizedKey("raghav@laptop", "14:9A:0B:33:E1:72:44:8F:01:22:33:44:55:66:77:88", "2d ago", false, ""),
        ),
    )
    TvFreedomTheme {
        AccessContent(state = UiState(info = SAMPLE_INFO, access = AccessUi(report = report)))
    }
}

@Preview(showBackground = true)
@Composable
fun ChangelogPreview() {
    val releases = listOf(
        ReleaseInfo("v0.6.0", "TVFreedom 0.6.0", "- Full Remote with mouse pointer & gamepad\n- App manager, APK/bundle sideloader & Wi-Fi files", "", "2026-11-30", true),
        ReleaseInfo("v0.5.1", "TVFreedom 0.5.1", "- Bundled TVFreedomHome.apk and plain restore labels", "", "2026-11-26", false),
    )
    TvFreedomTheme {
        ChangelogContent(
            state = UiState(updates = UpdatesUi(releases = releases, latestNew = releases.first())),
            appVersion = "0.5.1",
        )
    }
}

@Preview(showBackground = true)
@Composable
fun DesignsPreview() {
    val sampleApps = listOf(
        "com.netflix.ninja", "com.amazon.amazonvideo.livingroom",
        "com.google.android.youtube.tv", "com.plexapp.android", "com.spotify.tv.android",
    )
    val picked = io.github.raghavsatyadev.tvfreedom.design.Looks.ALL.first()
    TvFreedomTheme {
        DesignsContent(
            state = UiState(info = SAMPLE_INFO, designs = DesignsUi(apps = sampleApps, columns = 5, picked = picked)),
            aiReady = true,
            onBack = {}, onPick = {}, onCustomize = {}, onDeletePreset = {},
            onAskAi = {}, onOpenSettings = {}, onSend = {}, onUndo = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
fun A2uiCustomizerPreview() {
    val sampleApps = listOf(
        "com.netflix.ninja", "com.amazon.amazonvideo.livingroom",
        "com.google.android.youtube.tv", "com.plexapp.android", "com.spotify.tv.android",
    )
    val split = io.github.raghavsatyadev.tvfreedom.design.Looks.ALL[1]
    TvFreedomTheme {
        A2uiCustomizerContent(
            design = split,
            apps = sampleApps,
            columns = 5,
            busy = false,
            headline = "",
            notice = "",
            aiReady = true,
            onBack = {}, onUpdateDoc = {}, onSavePreset = {},
            onAskAiTweak = {}, onOpenSettings = {}, onSend = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
fun A2uiFullPreviewPortraitPreview() {
    val sampleApps = listOf(
        "com.netflix.ninja", "com.amazon.amazonvideo.livingroom",
        "com.google.android.youtube.tv", "com.plexapp.android", "com.spotify.tv.android",
    )
    val all = io.github.raghavsatyadev.tvfreedom.design.Looks.ALL
    TvFreedomTheme {
        A2uiFullPreviewContent(
            design = all[9],
            allDesigns = all,
            apps = sampleApps,
            columns = 5,
        )
    }
}

@Preview(showBackground = true)
@Composable
fun A2uiFullPreviewHorizontalPreview() {
    val sampleApps = listOf(
        "com.netflix.ninja", "com.amazon.amazonvideo.livingroom",
        "com.google.android.youtube.tv", "com.plexapp.android", "com.spotify.tv.android",
    )
    val all = io.github.raghavsatyadev.tvfreedom.design.Looks.ALL
    TvFreedomTheme {
        A2uiFullPreviewContent(
            design = all[8],
            allDesigns = all,
            apps = sampleApps,
            columns = 5,
            initialHorizontal = true,
        )
    }
}
