package io.github.emotionalleaves.lumen.root

import android.content.Context
import android.os.Build
import io.github.emotionalleaves.lumen.data.Combo
import io.github.emotionalleaves.lumen.data.PerfMode
import java.io.File
import java.util.concurrent.TimeUnit

data class ShellResult(val ok: Boolean, val out: String)

/**
 * Runs commands as root through `su`. Every call is blocking, so call from a background thread.
 * Nothing here throws: on a device without root every call just reports failure.
 */
object Root {
    @Volatile private var cached: Boolean? = null

    /** Forgets the last answer so the next call asks `su` again (and the root manager can prompt). */
    fun recheck() { cached = null }

    fun available(): Boolean = cached ?: run("id").let { (it.ok && it.out.contains("uid=0")).also { ok -> cached = ok } }

    fun run(cmd: String, timeoutSec: Long = 20): ShellResult = try {
        val p = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
        val done = p.waitFor(timeoutSec, TimeUnit.SECONDS)
        if (!done) { p.destroy(); ShellResult(false, "timed out") }
        else ShellResult(p.exitValue() == 0, p.inputStream.bufferedReader().readText().trim())
    } catch (e: Exception) {
        ShellResult(false, e.message ?: "no su")
    }

    // ---- Power ---------------------------------------------------------------------------------

    fun sleep() = run("input keyevent 223")
    fun reboot() = run("svc power reboot || reboot")
    fun powerOff() = run("svc power shutdown || reboot -p")

    // ---- Performance ---------------------------------------------------------------------------

    private const val CPUS = "/sys/devices/system/cpu/cpufreq/policy*/scaling_governor /sys/devices/system/cpu/cpu*/cpufreq/scaling_governor"

    fun availableGovernors(): List<String> =
        run("cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_available_governors").out
            .split(' ', '\n').map { it.trim() }.filter { it.isNotEmpty() && !it.contains(' ') }

    fun currentGovernor(): String? =
        run("cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor").takeIf { it.ok }?.out

    /** Picks the governor for a mode from what this kernel offers. */
    fun governorFor(mode: PerfMode, available: List<String>): String? {
        val wanted = when (mode) {
            PerfMode.Default -> return null
            PerfMode.Battery -> listOf("powersave", "conservative", "schedutil")
            PerfMode.Balanced -> listOf("schedutil", "walt", "interactive", "ondemand")
            PerfMode.Performance -> listOf("performance")
        }
        return wanted.firstOrNull { it in available }
    }

    fun applyPerf(mode: PerfMode): ShellResult {
        if (mode == PerfMode.Default) return ShellResult(true, "unchanged")
        val gov = governorFor(mode, availableGovernors()) ?: return ShellResult(false, "this kernel has no governor for ${mode.label}")
        return run("for f in $CPUS; do [ -w \"\$f\" ] && echo $gov > \"\$f\"; done; true")
    }

    /** The package of the app in front right now, read from the activity manager. */
    fun foregroundPackage(): String? =
        parseForeground(run("dumpsys activity activities | grep -m2 -E 'topResumedActivity|mResumedActivity'", 8).out)

    fun parseForeground(dump: String): String? =
        Regex("""ActivityRecord\{\S+ u\d+ ([A-Za-z0-9_.]+)/""").find(dump)?.groupValues?.get(1)

    // ---- Full screen everywhere ------------------------------------------------------------------

    /** Android 10 and older honor a global immersive policy. Newer versions removed it. */
    val globalImmersiveSupported get() = Build.VERSION.SDK_INT <= 29

    fun setImmersiveEverywhere(on: Boolean): ShellResult = if (on) {
        // Also mark the "swipe from the edge" hint as seen so it doesn't pop up in every game.
        run("settings put secure immersive_mode_confirmations confirmed; settings put global policy_control immersive.full=*")
    } else {
        run("settings put global policy_control null")
    }

    // ---- Controller combo that returns to Lumen -----------------------------------------------------

    private const val SCRIPT = "/data/local/tmp/lumen-combo.sh"

    /**
     * A small root shell script that watches every input device and brings Lumen to the front when the
     * chosen combo is pressed. It runs on its own, so it keeps working while a game is in front.
     */
    const val CAPTURES = "/sdcard/Pictures/Lumen"

    fun comboScript(combo: Combo, component: String, capture: Boolean = false): String {
        val trigger = when (combo) {
            Combo.SelectStart -> "[ \$sel = 1 ] && [ \$sta = 1 ]"
            Combo.HomeButton -> "[ \$mode = 1 ]"
            Combo.Off -> "false"
        }
        return """
            #!/system/bin/sh
            # Lumen controller combo watcher. Started by the Lumen launcher; safe to delete.
            sel=0; sta=0; mode=0; r1=0; last=0; shot=0
            getevent -ql 2>/dev/null | while read dev type code value; do
              [ "${'$'}type" = "EV_KEY" ] || continue
              case "${'$'}value" in DOWN|00000001) v=1 ;; UP|00000000) v=0 ;; *) continue ;; esac
              case "${'$'}code" in
                BTN_SELECT|KEY_SELECT) sel=${'$'}v ;;
                BTN_START|KEY_ENTER_START) sta=${'$'}v ;;
                BTN_MODE|KEY_HOMEPAGE) mode=${'$'}v ;;
                BTN_TR|BTN_TR2) r1=${'$'}v ;;
                *) continue ;;
              esac
              if $capture && [ ${'$'}sel = 1 ] && [ ${'$'}r1 = 1 ]; then
                now=${'$'}(date +%s)
                if [ ${'$'}((now - shot)) -ge 2 ]; then
                  shot=${'$'}now
                  mkdir -p $CAPTURES
                  f="$CAPTURES/Lumen_${'$'}(date +%Y%m%d_%H%M%S).png"
                  screencap -p "${'$'}f" && cmd vibrator_manager synced oneshot 60 >/dev/null 2>&1
                fi
                continue
              fi
              if $trigger; then
                now=${'$'}(date +%s)
                if [ ${'$'}((now - last)) -ge 2 ]; then
                  last=${'$'}now
                  am start -n $component -a android.intent.action.MAIN -c android.intent.category.HOME -f 0x10200000 >/dev/null 2>&1
                fi
              fi
            done
        """.trimIndent() + "\n"
    }

    // The bracket in each pattern keeps pkill/pgrep from matching the shell that runs them.
    fun stopCombo() = run("pkill -f 'lumen-comb[o].sh'; pkill -f 'getevent -q[l]'; true")

    fun startCombo(context: Context, combo: Combo, capture: Boolean = false): ShellResult {
        stopCombo()
        if (combo == Combo.Off && !capture) return ShellResult(true, "off")
        val component = "${context.packageName}/.MainActivity"
        val local = File(context.filesDir, "lumen-combo.sh").apply { writeText(comboScript(combo, component, capture)) }
        val started = run("cp '${local.absolutePath}' $SCRIPT && chmod 755 $SCRIPT && (nohup sh $SCRIPT >/dev/null 2>&1 &)")
        if (!started.ok) return started
        Thread.sleep(400)
        return if (comboRunning()) ShellResult(true, "running") else ShellResult(false, "the watcher did not start")
    }

    fun comboRunning(): Boolean = run("pgrep -f 'lumen-comb[o].sh' >/dev/null").ok

    // ---- Games and home screen -------------------------------------------------------------------

    /** Gives an app "All files access" (only used for Lumen itself and for emulators that ask for it). */
    fun grantAllFiles(pkg: String) = run("appops set --uid $pkg MANAGE_EXTERNAL_STORAGE allow 2>/dev/null || appops set $pkg MANAGE_EXTERNAL_STORAGE allow")

    fun grantUsageAccess(pkg: String) = run("appops set $pkg GET_USAGE_STATS allow")

    fun forceStop(pkg: String) = run("am force-stop $pkg")

    /** Core files RetroArch has installed, or null if they can't be read. */
    fun retroArchCores(pkg: String): Set<String>? =
        run("ls /data/data/$pkg/cores/ 2>/dev/null").takeIf { it.ok && it.out.isNotBlank() }?.out?.lines()?.map { it.trim() }?.toSet()

    /** Makes an activity the home screen, the same as picking it and tapping "Always". */
    fun setHome(component: String) = run("cmd package set-home-activity $component")

    // ---- Speed ------------------------------------------------------------------------------------

    /** Android's own window and transition animations: 0.5 feels snappy, 1 is Android's default. */
    fun setAnimationScale(scale: Float) = run(
        "settings put global window_animation_scale $scale; settings put global transition_animation_scale $scale; settings put global animator_duration_scale $scale",
    )

    /**
     * Before a game: close background apps and free cached memory so the emulator has the most room.
     * Nothing the person has open in front is touched, and Lumen itself is left alone by the system.
     */
    /** Do Not Disturb and no pop-up notifications while a game runs. Returns what to restore afterwards. */
    fun quietOn(): String {
        val zen = run("settings get global zen_mode").out.trim()
        val heads = run("settings get global heads_up_notifications_enabled").out.trim()
        run("cmd notification set_dnd priority; settings put global heads_up_notifications_enabled 0")
        return "$zen|$heads"
    }

    fun quietOff(previous: String) {
        val (zen, heads) = previous.split('|').let { it.getOrElse(0) { "0" } to it.getOrElse(1) { "1" } }
        run("cmd notification set_dnd ${if (zen == "0" || zen == "null" || zen.isBlank()) "off" else "priority"}; settings put global heads_up_notifications_enabled ${if (heads == "0") "0" else "1"}")
    }

    fun boostForGame() = run("am kill-all; sync; echo 3 > /proc/sys/vm/drop_caches; true", 20)

    // ---- Updates ---------------------------------------------------------------------------------------

    /** Installs an APK silently. Lumen restarts on its own afterwards because it is the home app. */
    fun install(apk: File): ShellResult {
        val tmp = "/data/local/tmp/lumen-update.apk"
        return run("cp '${apk.absolutePath}' $tmp && chmod 644 $tmp && pm install -r $tmp; r=\$?; rm -f $tmp; exit \$r", 180)
    }
}
