package io.github.raghavsatyadev.tvfreedom.tv

import kotlin.math.roundToInt
import kotlin.time.Clock

data class CpuSnap(val total: Long, val idle: Long)
data class NetSnap(val rxBytes: Long, val txBytes: Long, val timeMs: Long)
data class NetPoint(val rxKbps: Float, val txKbps: Float)
data class ConnectedDevice(val name: String, val address: String, val connected: Boolean)

data class TvVitals(
    val cpuPct: Int = 0,
    val ramUsedMb: Int = 0,
    val ramTotalMb: Int = 0,
    val storageUsedMb: Long = 0L,
    val storageTotalMb: Long = 0L,
    val rxKbps: Float = 0f,
    val txKbps: Float = 0f,
    val uptimeSec: Long = 0L,
) {
    val ramPct: Float get() = if (ramTotalMb > 0) (ramUsedMb.toFloat() / ramTotalMb).coerceIn(0f, 1f) else 0f
    val storagePct: Float get() = if (storageTotalMb > 0L) (storageUsedMb.toFloat() / storageTotalMb).coerceIn(0f, 1f) else 0f
    val storageFreeMb: Long get() = (storageTotalMb - storageUsedMb).coerceAtLeast(0L)
}

data class TvFacts(
    val resolution: String = "",
    val density: String = "",
    val soc: String = "",
    val abi: String = "",
    val securityPatch: String = "",
    val wifiSsid: String = "",
    val ipAddress: String = "",
    val bluetooth: List<ConnectedDevice> = emptyList(),
    val usb: List<String> = emptyList(),
)

data class AppProc(val pid: Int, val uid: Int, val cpuPct: Float, val rssKb: Long, val name: String)
data class NetConn(val proto: String, val remote: String, val state: String, val uid: Int)

data class AppMonitorRow(
    val pkg: String,
    val uid: Int,
    val cpuPct: Float,
    val rssMb: Float,
    val rxBytes: Long,
    val txBytes: Long,
    val processes: List<AppProc>,
    val connections: List<NetConn>,
) {
    val totalBytes: Long get() = rxBytes + txBytes
}

/** Reads live CPU, RAM, storage, network speed, hardware facts, Bluetooth/USB and per-app telemetry over ADB. */
class MonitorOps(private val tv: Tv) {

    /** Fast batched read of vitals; pass previous [CpuSnap] and [NetSnap] for accurate deltas. */
    suspend fun sampleVitals(prevCpu: CpuSnap?, prevNet: NetSnap?): Triple<TvVitals, CpuSnap?, NetSnap?> {
        val raw = tv.sh(
            "echo ===STAT===; head -n 1 /proc/stat; " +
                "echo ===MEM===; cat /proc/meminfo; " +
                "echo ===DF===; df -k /data; " +
                "echo ===NET===; cat /proc/net/dev; " +
                "echo ===UP===; cat /proc/uptime"
        )
        val nowMs = Clock.System.now().toEpochMilliseconds()
        val sections = MonitorParse.sections(raw)
        val cpuNow = MonitorParse.cpuSnap(sections["STAT"].orEmpty())
        val cpuPct = if (prevCpu != null && cpuNow != null) MonitorParse.cpuPercent(prevCpu, cpuNow) else 0
        val (ramUsed, ramTotal) = MonitorParse.memMb(sections["MEM"].orEmpty())
        val (diskUsed, diskTotal) = MonitorParse.dfDataMb(sections["DF"].orEmpty())
        val netNow = MonitorParse.netSnap(sections["NET"].orEmpty(), nowMs)
        val (rxKbps, txKbps) = if (prevNet != null && netNow != null) MonitorParse.netRates(prevNet, netNow) else 0f to 0f
        val uptime = MonitorParse.uptimeSec(sections["UP"].orEmpty())
        val vitals = TvVitals(
            cpuPct = cpuPct,
            ramUsedMb = ramUsed,
            ramTotalMb = ramTotal,
            storageUsedMb = diskUsed,
            storageTotalMb = diskTotal,
            rxKbps = rxKbps,
            txKbps = txKbps,
            uptimeSec = uptime,
        )
        return Triple(vitals, cpuNow, netNow)
    }

    /** Hardware facts, resolution, Wi-Fi info, paired Bluetooth devices and plugged-in USB devices. */
    suspend fun readFacts(): TvFacts {
        val raw = tv.sh(
            "echo ===SOC===; getprop ro.board.platform; " +
                "echo ===ABI===; getprop ro.product.cpu.abi; " +
                "echo ===PATCH===; getprop ro.build.version.security_patch; " +
                "echo ===SIZE===; wm size; " +
                "echo ===DENS===; wm density; " +
                "echo ===WIFI===; dumpsys wifi | grep -E 'mWifiInfo|SSID:' | head -n 4; " +
                "echo ===IP===; ip -4 addr show | grep 'inet ' | grep -v '127.0.0.1' | head -n 3; " +
                "echo ===USB===; cat /sys/bus/usb/devices/*/product 2>/dev/null | sort -u; " +
                "echo ===BT===; dumpsys bluetooth_manager | grep -A 40 'Bonded devices:' | head -n 45"
        )
        val s = MonitorParse.sections(raw)
        return TvFacts(
            resolution = MonitorParse.wmValue(s["SIZE"].orEmpty()),
            density = MonitorParse.wmValue(s["DENS"].orEmpty()),
            soc = s["SOC"].orEmpty().trim(),
            abi = s["ABI"].orEmpty().trim(),
            securityPatch = s["PATCH"].orEmpty().trim(),
            wifiSsid = MonitorParse.ssid(s["WIFI"].orEmpty()),
            ipAddress = MonitorParse.ipv4(s["IP"].orEmpty()),
            bluetooth = MonitorParse.bluetooth(s["BT"].orEmpty()),
            usb = s["USB"].orEmpty().lines().map { it.trim() }.filter { it.isNotEmpty() && !it.contains("Host Controller", ignoreCase = true) },
        )
    }

    /** Per-app CPU, memory, live processes, open TCP/UDP sockets and RX/TX network usage. */
    suspend fun readPerApp(): List<AppMonitorRow> {
        val raw = tv.sh(
            "echo ===UIDS===; pm list packages -U; " +
                "echo ===TOP===; top -b -n 1 -s 3 -o PID,UID,%CPU,RES,ARGS 2>/dev/null | head -n 80; " +
                "echo ===CPUINFO===; dumpsys cpuinfo 2>/dev/null | head -n 60; " +
                "echo ===PS===; ps -A -o PID,UID,RSS,NAME 2>/dev/null | head -n 220; " +
                "echo ===TCP===; cat /proc/net/tcp 2>/dev/null; " +
                "echo ===TCP6===; cat /proc/net/tcp6 2>/dev/null; " +
                "echo ===UDP===; cat /proc/net/udp 2>/dev/null; " +
                "echo ===UDP6===; cat /proc/net/udp6 2>/dev/null; " +
                "echo ===QTAG===; cat /proc/net/xt_qtaguid/stats 2>/dev/null | head -n 300; " +
                "echo ===NSTATS===; dumpsys netstats detail 2>/dev/null | sed -n '/UID stats:/,/UID tag stats:/p' | grep -E 'uid=|rb=' | head -n 3000"
        )
        val s = MonitorParse.sections(raw)
        val pkgToUid = Parse.uids(s["UIDS"].orEmpty())
        val uidToPkgs = mutableMapOf<Int, MutableList<String>>()
        pkgToUid.forEach { (pkg, uid) -> uidToPkgs.getOrPut(uid) { mutableListOf() } += pkg }

        val topProcs = MonitorParse.topProcesses(s["TOP"].orEmpty())
        val psProcs = MonitorParse.psProcesses(s["PS"].orEmpty())
        val cpuInfo = MonitorParse.cpuInfo(s["CPUINFO"].orEmpty())
        val procs = mergeCpuAndPs(topProcs, psProcs, cpuInfo)

        val conns = MonitorParse.procNet(s["TCP"].orEmpty(), "TCP", ipv6 = false) +
            MonitorParse.procNet(s["TCP6"].orEmpty(), "TCP6", ipv6 = true) +
            MonitorParse.procNet(s["UDP"].orEmpty(), "UDP", ipv6 = false) +
            MonitorParse.procNet(s["UDP6"].orEmpty(), "UDP6", ipv6 = true)

        val qtag = MonitorParse.qtaguid(s["QTAG"].orEmpty())
        val traffic = if (qtag.isNotEmpty()) qtag else MonitorParse.dumpsysNetstats(s["NSTATS"].orEmpty())

        val activeUids = (procs.map { it.uid } + conns.map { it.uid } + traffic.keys)
            .filter { it >= 10_000 }
            .toSet()

        return activeUids.mapNotNull { uid ->
            val pkgs = uidToPkgs[uid] ?: return@mapNotNull null
            val uProcs = procs.filter { it.uid == uid }
            val primaryPkg = uProcs.firstOrNull { p -> pkgs.any { p.name.startsWith(it) } }?.let { p ->
                pkgs.firstOrNull { p.name.startsWith(it) }
            } ?: pkgs.first()
            val uConns = conns.filter { it.uid == uid }
            val (rx, tx) = traffic[uid] ?: (0L to 0L)
            AppMonitorRow(
                pkg = primaryPkg,
                uid = uid,
                cpuPct = uProcs.sumOf { it.cpuPct.toDouble() }.toFloat(),
                rssMb = uProcs.sumOf { it.rssKb } / 1024f,
                rxBytes = rx,
                txBytes = tx,
                processes = uProcs.sortedByDescending { it.rssKb },
                connections = uConns,
            )
        }.filter { it.processes.isNotEmpty() || it.connections.isNotEmpty() || it.totalBytes > 0L }
            .sortedByDescending { it.rssMb }
    }

    private fun mergeCpuAndPs(top: List<AppProc>, ps: List<AppProc>, cpuInfo: Map<Int, Float>): List<AppProc> {
        val cpuByPid = top.associate { it.pid to it.cpuPct }
        val byPid = linkedMapOf<Int, AppProc>()
        ps.forEach { p ->
            val cpu = cpuByPid[p.pid]?.takeIf { it > 0f } ?: cpuInfo[p.pid] ?: p.cpuPct
            byPid[p.pid] = p.copy(cpuPct = cpu)
        }
        top.forEach { t ->
            if (t.pid !in byPid) {
                val cpu = t.cpuPct.takeIf { it > 0f } ?: cpuInfo[t.pid] ?: 0f
                byPid[t.pid] = t.copy(cpuPct = cpu)
            }
        }
        return byPid.values.toList()
    }
}

/** Pure parsers for /proc, df, top, ps, dumpsys and human-readable formatters (commonMain safe). */
object MonitorParse {
    fun sections(raw: String): Map<String, String> {
        val out = linkedMapOf<String, StringBuilder>()
        var cur: StringBuilder? = null
        raw.lines().forEach { line ->
            val m = Regex("^===([A-Z0-9_]+)===$").matchEntire(line.trim())
            if (m != null) {
                cur = out.getOrPut(m.groupValues[1]) { StringBuilder() }
            } else {
                cur?.appendLine(line)
            }
        }
        return out.mapValues { it.value.toString() }
    }

    fun cpuSnap(stat: String): CpuSnap? {
        val line = stat.lines().firstOrNull { it.startsWith("cpu ") } ?: return null
        val nums = line.trim().split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
        if (nums.size < 4) return null
        val idle = nums[3] + (nums.getOrNull(4) ?: 0L)
        return CpuSnap(total = nums.sum(), idle = idle)
    }

    fun cpuPercent(prev: CpuSnap, now: CpuSnap): Int {
        val dt = now.total - prev.total
        val di = now.idle - prev.idle
        if (dt <= 0L) return 0
        return (((dt - di).coerceAtLeast(0L) * 100.0) / dt).roundToInt().coerceIn(0, 100)
    }

    fun memMb(meminfo: String): Pair<Int, Int> {
        fun kb(k: String) = Regex("^$k:\\s+(\\d+) kB", RegexOption.MULTILINE).find(meminfo)?.groupValues?.get(1)?.toLongOrNull()
        val total = kb("MemTotal") ?: return 0 to 0
        val avail = kb("MemAvailable") ?: kb("MemFree") ?: return 0 to (total / 1024).toInt()
        return ((total - avail).coerceAtLeast(0L) / 1024).toInt() to (total / 1024).toInt()
    }

    fun dfDataMb(df: String): Pair<Long, Long> {
        val row = df.lines().drop(1).firstOrNull { it.isNotBlank() && Regex("\\d+").containsMatchIn(it) } ?: return 0L to 0L
        val cols = row.trim().split(Regex("\\s+"))
        val totalKb = cols.getOrNull(1)?.toLongOrNull() ?: return 0L to 0L
        val usedKb = cols.getOrNull(2)?.toLongOrNull() ?: 0L
        return (usedKb / 1024L) to (totalKb / 1024L)
    }

    fun netSnap(dev: String, nowMs: Long): NetSnap? {
        var rx = 0L
        var tx = 0L
        var any = false
        dev.lines().forEach { line ->
            if (':' !in line) return@forEach
            val iface = line.substringBefore(':').trim()
            if (iface == "lo" || iface.startsWith("dummy")) return@forEach
            val cols = line.substringAfter(':').trim().split(Regex("\\s+"))
            val r = cols.getOrNull(0)?.toLongOrNull() ?: return@forEach
            val t = cols.getOrNull(8)?.toLongOrNull() ?: return@forEach
            rx += r; tx += t; any = true
        }
        return if (any) NetSnap(rx, tx, nowMs) else null
    }

    fun netRates(prev: NetSnap, now: NetSnap): Pair<Float, Float> {
        val dtSec = ((now.timeMs - prev.timeMs) / 1000.0).coerceAtLeast(0.2)
        val rx = ((now.rxBytes - prev.rxBytes).coerceAtLeast(0L) / 1024.0 / dtSec).toFloat()
        val tx = ((now.txBytes - prev.txBytes).coerceAtLeast(0L) / 1024.0 / dtSec).toFloat()
        return rx to tx
    }

    fun uptimeSec(raw: String): Long = raw.trim().substringBefore(' ').substringBefore('.').toLongOrNull() ?: 0L

    fun wmValue(raw: String): String =
        raw.lines().map { it.trim() }.lastOrNull { ':' in it }?.substringAfter(':')?.trim().orEmpty()

    fun ssid(raw: String): String =
        Regex("""SSID:\s*"?([^",\n]+)"?""").find(raw)?.groupValues?.get(1)?.trim()
            ?.takeIf { it != "<unknown ssid>" && it != "0x" }.orEmpty()

    fun ipv4(raw: String): String =
        Regex("""inet\s+(\d+\.\d+\.\d+\.\d+)""").find(raw)?.groupValues?.get(1).orEmpty()

    fun bluetooth(raw: String): List<ConnectedDevice> {
        val out = mutableListOf<ConnectedDevice>()
        val macRx = Regex("""([0-9A-Fa-f]{2}(?::[0-9A-Fa-f]{2}){5})""")
        val bracketRx = Regex("""^\s*\[[^\]]*]\s*""")
        raw.lines().forEach { line ->
            val t = line.trim()
            if ('{' in t || "profile connection" in t || "metadata(" in t) return@forEach
            val mac = macRx.find(t)?.groupValues?.get(1) ?: return@forEach
            val afterMac = t.substringAfter(mac).trim()
            val stripped = bracketRx.replace(afterMac, "").trim()
            val parenName = Regex("""\(([^)=|]+)\)""").find(stripped)?.groupValues?.get(1)?.trim()
            val name = when {
                !parenName.isNullOrEmpty() -> parenName
                stripped.isNotEmpty() -> stripped.substringBefore(" [").trim()
                else -> mac
            }
            val connected = "connected" in t.lowercase() && "disconnected" !in t.lowercase()
            if (out.none { it.address == mac }) out += ConnectedDevice(name, mac, connected)
        }
        return out
    }

    fun topProcesses(raw: String): List<AppProc> {
        val out = mutableListOf<AppProc>()
        raw.lines().forEach { line ->
            val cols = line.trim().split(Regex("\\s+"), limit = 5)
            if (cols.size < 5) return@forEach
            val pid = cols[0].toIntOrNull() ?: return@forEach
            val uid = parseUid(cols[1]) ?: return@forEach
            val cpu = cols[2].removeSuffix("%").toFloatOrNull() ?: 0f
            val rssKb = parseMemKb(cols[3])
            val name = cols[4].substringBefore(' ').trim()
            if (name.isNotEmpty()) out += AppProc(pid, uid, cpu, rssKb, name)
        }
        return out
    }

    fun psProcesses(raw: String): List<AppProc> {
        val out = mutableListOf<AppProc>()
        raw.lines().drop(1).forEach { line ->
            val cols = line.trim().split(Regex("\\s+"), limit = 4)
            if (cols.size < 4) return@forEach
            val pid = cols[0].toIntOrNull() ?: return@forEach
            val uid = parseUid(cols[1]) ?: return@forEach
            val rssKb = cols[2].toLongOrNull() ?: 0L
            val name = cols[3].trim()
            if (name.isNotEmpty()) out += AppProc(pid, uid, 0f, rssKb, name)
        }
        return out
    }

    private fun parseUid(token: String): Int? {
        token.toIntOrNull()?.let { return it }
        val m = Regex("""^u(\d+)_a(\d+)$""").matchEntire(token) ?: return null
        return m.groupValues[1].toInt() * 100_000 + 10_000 + m.groupValues[2].toInt()
    }

    private fun parseMemKb(token: String): Long {
        val t = token.trim().uppercase()
        val num = t.dropLastWhile { !it.isDigit() && it != '.' }.toDoubleOrNull() ?: return 0L
        return when {
            t.endsWith("G") -> (num * 1024 * 1024).toLong()
            t.endsWith("M") -> (num * 1024).toLong()
            else -> num.toLong()
        }
    }

    private val TCP_STATES = mapOf(
        "01" to "ESTABLISHED", "02" to "SYN_SENT", "03" to "SYN_RECV",
        "04" to "FIN_WAIT1", "05" to "FIN_WAIT2", "06" to "TIME_WAIT",
        "07" to "CLOSE", "08" to "CLOSE_WAIT", "09" to "LAST_ACK", "0A" to "LISTEN",
    )

    fun procNet(raw: String, proto: String, ipv6: Boolean): List<NetConn> {
        val out = mutableListOf<NetConn>()
        raw.lines().drop(1).forEach { line ->
            val cols = line.trim().split(Regex("\\s+"))
            if (cols.size < 8) return@forEach
            val uid = cols[7].toIntOrNull() ?: return@forEach
            if (uid < 10_000) return@forEach
            val remoteParts = cols[2].split(':')
            if (remoteParts.size != 2) return@forEach
            val port = remoteParts[1].toIntOrNull(16) ?: 0
            val ip = if (ipv6) decodeHexIp6(remoteParts[0]) else decodeHexIp4(remoteParts[0])
            if (port == 0 && (ip == "0.0.0.0" || ip == "::")) return@forEach
            val st = TCP_STATES[cols[3].uppercase()] ?: cols[3]
            out += NetConn(proto, "$ip:$port", st, uid)
        }
        return out
    }

    fun decodeHexIp4(hex: String): String {
        if (hex.length != 8) return hex
        val b = (0..3).map { hex.substring(it * 2, it * 2 + 2).toIntOrNull(16) ?: 0 }
        return "${b[3]}.${b[2]}.${b[1]}.${b[0]}"
    }

    fun decodeHexIp6(hex: String): String {
        if (hex.length != 32) return hex
        if (hex.startsWith("0000000000000000FFFF0000", ignoreCase = true)) {
            return decodeHexIp4(hex.substring(24, 32))
        }
        if (hex.all { it == '0' }) return "::"
        return hex.chunked(4).joinToString(":")
    }

    fun qtaguid(raw: String): Map<Int, Pair<Long, Long>> {
        val map = mutableMapOf<Int, Pair<Long, Long>>()
        raw.lines().drop(1).forEach { line ->
            val c = line.trim().split(Regex("\\s+"))
            val uid = c.getOrNull(3)?.toIntOrNull() ?: return@forEach
            val rx = c.getOrNull(5)?.toLongOrNull() ?: 0L
            val tx = c.getOrNull(7)?.toLongOrNull() ?: 0L
            val prev = map[uid] ?: (0L to 0L)
            map[uid] = (prev.first + rx) to (prev.second + tx)
        }
        return map
    }

    fun cpuInfo(raw: String): Map<Int, Float> {
        val out = mutableMapOf<Int, Float>()
        val rx = Regex("""^\s*(\d+(?:\.\d+)?)%\s+(\d+)/""")
        raw.lines().forEach { line ->
            val m = rx.find(line) ?: return@forEach
            val pct = m.groupValues[1].toFloatOrNull() ?: return@forEach
            val pid = m.groupValues[2].toIntOrNull() ?: return@forEach
            if (pct > 0f) out[pid] = pct
        }
        return out
    }

    fun dumpsysNetstats(raw: String): Map<Int, Pair<Long, Long>> {
        val map = mutableMapOf<Int, Pair<Long, Long>>()
        var curUid: Int? = null
        val uidRx = Regex("""uid=(\d+)""")
        val rbRx = Regex("""rb=(\d+)""")
        val tbRx = Regex("""tb=(\d+)""")
        raw.lines().forEach { line ->
            if ("uid=" in line) {
                val tagged = "tag=" in line && "tag=0x0" !in line
                curUid = if (tagged) null else uidRx.find(line)?.groupValues?.get(1)?.toIntOrNull()
                return@forEach
            }
            val uid = curUid ?: return@forEach
            val rb = rbRx.find(line)?.groupValues?.get(1)?.toLongOrNull()
            val tb = tbRx.find(line)?.groupValues?.get(1)?.toLongOrNull()
            if (rb != null || tb != null) {
                val prev = map[uid] ?: (0L to 0L)
                map[uid] = (prev.first + (rb ?: 0L)) to (prev.second + (tb ?: 0L))
            }
        }
        return map
    }

    fun formatBytes(bytes: Long): String = when {
        bytes >= 1_073_741_824L -> "${oneDecimal(bytes / 1_073_741_824.0)} GB"
        bytes >= 1_048_576L -> "${oneDecimal(bytes / 1_048_576.0)} MB"
        bytes >= 1024L -> "${bytes / 1024L} KB"
        else -> "$bytes B"
    }

    fun formatRate(kbps: Float): String = when {
        kbps >= 1024f -> "${oneDecimal(kbps / 1024.0)} MB/s"
        kbps >= 10f -> "${kbps.roundToInt()} KB/s"
        else -> "${oneDecimal(kbps.toDouble())} KB/s"
    }

    fun formatUptime(sec: Long): String {
        if (sec <= 0L) return "—"
        val d = sec / 86_400
        val h = (sec % 86_400) / 3600
        val m = (sec % 3600) / 60
        return buildList {
            if (d > 0) add("${d}d")
            if (h > 0) add("${h}h")
            add("${m}m")
        }.joinToString(" ")
    }

    fun oneDecimal(v: Double): String {
        val tenths = (v * 10.0).roundToInt()
        return "${tenths / 10}.${kotlin.math.abs(tenths % 10)}"
    }
}
