package io.github.emotionalleaves.lumen.data

import io.github.emotionalleaves.lumen.root.Root

/** One reading of the device's vital signs. Any value the device doesn't expose is null. */
data class Vitals(
    val cpuMhz: List<Int>,
    val cpuTemp: Float?,
    val gpuLoad: Int?,
    val gpuMhz: Int?,
    val gpuTemp: Float?,
    val batteryTemp: Float?,
    val watts: Float?,
    val fanRpm: Int?,
    val memUsedMb: Int?,
    val memTotalMb: Int?,
)

/**
 * Reads CPU and GPU speed and load, temperatures, memory, battery draw and fan speed in one shell call.
 * Uses root when available (some kernel files need it), plain reads otherwise.
 */
object Monitor {
    private const val CMD = "cat /sys/devices/system/cpu/cpufreq/policy*/scaling_cur_freq 2>/dev/null; echo @@; " +
        "for z in /sys/class/thermal/thermal_zone*; do echo \"$(cat \$z/type 2>/dev/null) $(cat \$z/temp 2>/dev/null)\"; done; echo @@; " +
        "cat /sys/class/kgsl/kgsl-3d0/gpu_busy_percentage 2>/dev/null; echo @@; " +
        "cat /sys/class/kgsl/kgsl-3d0/devfreq/cur_freq 2>/dev/null || cat /sys/class/kgsl/kgsl-3d0/gpuclk 2>/dev/null; echo @@; " +
        "cat /sys/class/power_supply/battery/current_now /sys/class/power_supply/battery/voltage_now 2>/dev/null; echo @@; " +
        "cat /sys/class/hwmon/hwmon*/fan*_input /sys/class/*/fan*/cur_speed /sys/devices/platform/*fan*/*speed* 2>/dev/null | head -1; echo @@; " +
        "cat /proc/meminfo | head -3"

    fun read(useRoot: Boolean): Vitals {
        val out = if (useRoot) Root.run(CMD, 5).out else runCatching {
            ProcessBuilder("sh", "-c", CMD).redirectErrorStream(true).start().inputStream.bufferedReader().readText()
        }.getOrDefault("")
        return parse(out)
    }

    /** Parses the output of [CMD]: seven sections separated by "@@" lines. */
    fun parse(out: String): Vitals {
        val sec = out.split("@@").map { it.trim().lines().map(String::trim).filter(String::isNotEmpty) }
        fun s(i: Int) = sec.getOrElse(i) { emptyList() }
        val cpu = s(0).mapNotNull { it.toLongOrNull()?.let { khz -> (khz / 1000).toInt() } }
        val zones = s(1).mapNotNull { line ->
            val parts = line.split(' ')
            val v = parts.lastOrNull()?.toFloatOrNull() ?: return@mapNotNull null
            parts.dropLast(1).joinToString(" ").lowercase() to (if (v > 1000) v / 1000f else v)
        }.filter { it.second in 1f..150f }
        fun hottest(vararg prefixes: String) = zones.filter { (t, _) -> prefixes.any { t.startsWith(it) } }.maxOfOrNull { it.second }
        val gpuLoad = s(2).firstOrNull()?.removeSuffix("%")?.trim()?.toIntOrNull()
        val gpuMhz = s(3).firstOrNull()?.toLongOrNull()?.let { if (it > 10_000_000) (it / 1_000_000).toInt() else if (it > 10_000) (it / 1000).toInt() else it.toInt() }
        val power = s(4).mapNotNull { it.toLongOrNull() }
        val watts = if (power.size >= 2 && power[1] > 0) {
            val amps = kotlin.math.abs(power[0]) / (if (kotlin.math.abs(power[0]) > 20_000) 1_000_000f else 1_000f)
            val volts = power[1] / (if (power[1] > 100_000) 1_000_000f else 1_000f)
            (amps * volts).takeIf { it in 0.01f..60f }
        } else null
        val fan = s(5).firstOrNull()?.toIntOrNull()
        val mem = s(6).associate { line -> line.substringBefore(':') to (line.substringAfter(':').trim().substringBefore(' ').toLongOrNull() ?: 0L) }
        val total = mem["MemTotal"]?.takeIf { it > 0 }
        val avail = mem["MemAvailable"]
        return Vitals(
            cpuMhz = cpu,
            cpuTemp = hottest("cpu", "cpuss", "cpu-", "tsens_tz_sensor"),
            gpuLoad = gpuLoad,
            gpuMhz = gpuMhz,
            gpuTemp = hottest("gpu", "gpuss"),
            batteryTemp = zones.firstOrNull { it.first == "battery" }?.second,
            watts = watts,
            fanRpm = fan,
            memUsedMb = if (total != null && avail != null) ((total - avail) / 1024).toInt() else null,
            memTotalMb = total?.let { (it / 1024).toInt() },
        )
    }
}
