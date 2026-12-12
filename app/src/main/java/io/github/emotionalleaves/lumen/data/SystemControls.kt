package io.github.emotionalleaves.lumen.data

import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.BatteryManager
import android.provider.Settings
import io.github.emotionalleaves.lumen.root.Root

data class WifiNetwork(val ssid: String, val signal: Int, val security: String, val connected: Boolean = false, val saved: Boolean = false)
data class BtDevice(val name: String, val address: String, val connected: Boolean)
data class BatteryInfo(val percent: Int?, val charging: Boolean, val tempC: Float?, val health: String)

/**
 * The device controls Lumen's own Settings change directly, so Android's settings app is rarely needed.
 * Volume works without root; the rest uses root through Android's own `cmd` and `settings` tools.
 */
class SystemControls(private val context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)

    // ---- Sound ----
    fun volume(): Float = audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    fun setVolume(f: Float) {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, (f.coerceIn(0f, 1f) * max).toInt(), 0)
    }

    // ---- Screen ----
    fun brightness(): Float = runCatching { Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f }.getOrDefault(0.5f)
    fun setBrightness(f: Float) = Root.run("settings put system screen_brightness_mode 0; settings put system screen_brightness ${(f.coerceIn(0.02f, 1f) * 255).toInt()}")

    /** Dark mode plus Lumen's blue as Android's accent color, for Android's own screens. */
    fun setAndroidTheme(on: Boolean) = if (on) {
        Root.run(
            "cmd uimode night yes; settings put secure theme_customization_overlay_packages " +
                "'{\"android.theme.customization.color_source\":\"preset\",\"android.theme.customization.system_palette\":\"3A5BD9\",\"android.theme.customization.accent_color\":\"3A5BD9\",\"android.theme.customization.theme_style\":\"TONAL_SPOT\"}'",
        )
    } else {
        Root.run("settings delete secure theme_customization_overlay_packages")
    }

    // ---- Battery ----
    fun battery(): BatteryInfo {
        val i: Intent? = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val status = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val temp = i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        val health = when (i?.getIntExtra(BatteryManager.EXTRA_HEALTH, 0)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"; BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Too hot"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Worn out"; BatteryManager.BATTERY_HEALTH_COLD -> "Cold"; else -> "Unknown"
        }
        return BatteryInfo(
            if (level >= 0 && scale > 0) level * 100 / scale else null,
            status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL,
            if (temp != Int.MIN_VALUE) temp / 10f else null, health,
        )
    }

    // ---- Wi-Fi (root) ----
    fun wifiEnabled(): Boolean = Root.run("cmd wifi status").out.contains("Wifi is enabled", ignoreCase = true)
    fun setWifi(on: Boolean) = Root.run("cmd wifi set-wifi-enabled ${if (on) "enabled" else "disabled"}")
    fun wifiScan(): List<WifiNetwork> {
        Root.run("cmd wifi start-scan")
        Thread.sleep(2500)
        val connected = parseConnected(Root.run("cmd wifi status").out)
        val saved = parseSaved(Root.run("cmd wifi list-networks").out)
        return parseScan(Root.run("cmd wifi list-scan-results").out)
            .map { it.copy(connected = it.ssid == connected, saved = it.ssid in saved) }
            .sortedWith(compareByDescending<WifiNetwork> { it.connected }.thenByDescending { it.saved }.thenByDescending { it.signal })
    }

    fun connect(n: WifiNetwork, password: String?) = Root.run(
        if (n.security == "open") "cmd wifi connect-network '${q(n.ssid)}' open"
        else "cmd wifi connect-network '${q(n.ssid)}' ${n.security} '${q(password ?: "")}'",
        30,
    )

    // ---- Bluetooth ----
    fun bluetoothEnabled(): Boolean = runCatching { context.getSystemService(BluetoothManager::class.java).adapter?.isEnabled == true }.getOrDefault(false)
    fun setBluetooth(on: Boolean) = Root.run("cmd bluetooth_manager ${if (on) "enable" else "disable"}")

    @android.annotation.SuppressLint("MissingPermission")
    fun pairedDevices(): List<BtDevice> = runCatching {
        if (android.os.Build.VERSION.SDK_INT >= 31) Root.run("pm grant ${context.packageName} android.permission.BLUETOOTH_CONNECT")
        val adapter = context.getSystemService(BluetoothManager::class.java).adapter ?: return emptyList()
        adapter.bondedDevices.map { d ->
            val connected = runCatching { d.javaClass.getMethod("isConnected").invoke(d) as Boolean }.getOrDefault(false)
            BtDevice(d.name ?: d.address, d.address, connected)
        }.sortedByDescending { it.connected }
    }.getOrDefault(emptyList())

    companion object {
        private fun q(s: String) = s.replace("'", "'\\''")

        /** Parses `cmd wifi list-scan-results`: BSSID, frequency, RSSI, age, then SSID (may have spaces), then [flags]. */
        fun parseScan(out: String): List<WifiNetwork> = out.lines().drop(1).mapNotNull { line ->
            val t = line.trim().split(Regex("\\s+"))
            if (t.size < 5 || !t[0].contains(':')) return@mapNotNull null
            val rssi = t[2].toIntOrNull() ?: return@mapNotNull null
            val rest = t.drop(4)
            val flagsAt = rest.indexOfFirst { it.startsWith("[") }.let { if (it < 0) rest.size else it }
            val ssid = rest.take(flagsAt).joinToString(" ")
            val flags = rest.drop(flagsAt).joinToString("")
            if (ssid.isBlank()) return@mapNotNull null
            val sec = when { flags.contains("EAP") -> "eap"; flags.contains("SAE") && !flags.contains("PSK") -> "wpa3"; flags.contains("PSK") -> "wpa2"; flags.contains("WEP") -> "wep"; else -> "open" }
            WifiNetwork(ssid, ((rssi + 100) * 2).coerceIn(0, 100), sec)
        }.groupBy { it.ssid }.map { (_, v) -> v.maxBy { it.signal } }

        fun parseConnected(status: String): String? = Regex("""connected to "([^"]*)"""", RegexOption.IGNORE_CASE).find(status)?.groupValues?.get(1)
            ?: Regex("""SSID: "([^"]*)"""").find(status)?.groupValues?.get(1)

        fun parseSaved(out: String): Set<String> = out.lines().drop(1).mapNotNull { line ->
            val t = line.trim().split(Regex("\\s{2,}|\\t"))
            t.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
        }.toSet()
    }
}
