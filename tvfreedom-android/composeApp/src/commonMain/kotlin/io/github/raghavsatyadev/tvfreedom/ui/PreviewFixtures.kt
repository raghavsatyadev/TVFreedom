package io.github.raghavsatyadev.tvfreedom.ui

import io.github.raghavsatyadev.tvfreedom.core.TvInfo
import io.github.raghavsatyadev.tvfreedom.tv.TvVitals

internal val PREVIEW_INFO = TvInfo(
    host = "192.168.1.108:5555",
    model = "MiTV-MOOR0",
    device = "taro",
    brand = "Xiaomi",
    android = "11",
    sdk = "30",
    serial = "MI123456",
)

internal val PREVIEW_VITALS = TvVitals(
    cpuPct = 24,
    ramUsedMb = 980,
    ramTotalMb = 1787,
    storageUsedMb = 2400,
    storageTotalMb = 11_400,
    rxKbps = 420f,
    txKbps = 48f,
    uptimeSec = 91_200,
)

internal val PREVIEW_APPS = listOf(
    "com.netflix.ninja",
    "com.amazon.amazonvideo.livingroom",
    "com.google.android.youtube.tv",
    "com.plexapp.android",
    "com.spotify.tv.android",
)
