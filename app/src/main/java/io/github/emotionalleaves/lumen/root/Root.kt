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
    /** The `su` to call. Only the device tests change it (to a stand-in on the CI emulator). */
    @Volatile var su: String = "su"
        set(v) { field = v; cached = null }

    @Volatile private var cached: Boolean? = null

    /** Forgets the last answer so the next call asks `su` again (and the root manager can prompt). */
    fun recheck() { cached = null }

    fun available(): Boolean = cached ?: run("id").let { (it.ok && it.out.contains("uid=0")).also { ok -> cached = ok } }

    /** Root commands that took over half a second, newest last (for the launch report). */
    val slowCalls: java.util.concurrent.ConcurrentLinkedDeque<String> = java.util.concurrent.ConcurrentLinkedDeque()

    fun run(cmd: String, timeoutSec: Long = 20): ShellResult {
        val t = System.currentTimeMillis()
        val r = try {
            val p = ProcessBuilder(su, "-c", cmd).redirectErrorStream(true).start()
            // Read the output while the command runs: a command that prints more than the pipe holds
            // (about 64 KB, e.g. RetroArch's settings file) would otherwise stall until the timeout.
            val out = StringBuilder()
            val reader = Thread { runCatching { p.inputStream.bufferedReader().use { r -> val buf = CharArray(8192); while (true) { val n = r.read(buf); if (n < 0) break; synchronized(out) { out.append(buf, 0, n) } } } } }
            reader.isDaemon = true
            reader.start()
            val done = p.waitFor(timeoutSec, TimeUnit.SECONDS)
            if (!done) { p.destroy(); reader.join(500); ShellResult(false, "timed out") }
            else { reader.join(5000); ShellResult(p.exitValue() == 0, synchronized(out) { out.toString() }.trim()) }
        } catch (e: Exception) {
            ShellResult(false, e.message ?: "no su")
        }
        val ms = System.currentTimeMillis() - t
        if (ms > 500) {
            slowCalls.addLast("${ms} ms${if (r.out == "timed out") " (TIMED OUT)" else ""}: ${cmd.replace('\n', ' ').take(90)}")
            while (slowCalls.size > 20) slowCalls.pollFirst()
        }
        return r
    }

    // ---- Power ---------------------------------------------------------------------------------

    fun sleep() = run("input keyevent 223")

    private const val SLEEP_PID = "/data/local/tmp/lumen-sleep.pid"

    /**
     * Puts the device to sleep after [minutes] (0 cancels), from a root shell of its own, so it still happens
     * while a game is in front or Lumen is closed. A new timer replaces the old one.
     */
    fun sleepTimer(minutes: Int) = run(buildString {
        // The waiting shell leads its own session: end the whole group (shell and its sleep), so it can't fire later.
        append("if [ -f $SLEEP_PID ]; then p=${'$'}(cat $SLEEP_PID); pkill -9 -P ${'$'}p 2>/dev/null; kill -9 -${'$'}p ${'$'}p 2>/dev/null; fi; rm -f $SLEEP_PID; ")
        if (minutes > 0) append("setsid sh -c 'sleep ${minutes * 60}; rm -f $SLEEP_PID; input keyevent 223' >/dev/null 2>&1 < /dev/null & echo ${'$'}! > $SLEEP_PID")
    })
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

    /**
     * A capture's file name: "Lumen_Pokemon-Emerald_20261214_183000.png", so Captures can say which game it's
     * from. The title keeps letters, digits and dashes only (safe in any file system and in the shell).
     */
    fun captureName(title: String?, stamp: String, ext: String): String {
        val t = captureTitle(title)
        return if (t.isEmpty()) "Lumen_$stamp.$ext" else "Lumen_${t}_$stamp.$ext"
    }

    /** "Pokémon Emerald" → "Pokemon-Emerald": accents dropped, anything but letters and digits made a dash. */
    fun captureTitle(title: String?): String =
        java.text.Normalizer.normalize(title.orEmpty(), java.text.Normalizer.Form.NFKD).replace(Regex("\\p{M}+"), "")
            .replace("&", " and ").replace(Regex("[^A-Za-z0-9]+"), "-").trim('-').take(40)

    /** (game title or null, when) from a capture's file name; null for names Lumen didn't make. */
    fun captureInfo(fileName: String): Pair<String?, java.time.LocalDateTime>? {
        // Asked for on every frame Home or Captures draws, so each name is worked out once.
        captureInfoCache[fileName]?.let { return it.orElse(null) }
        return parseCaptureInfo(fileName).also { if (captureInfoCache.size < 5000) captureInfoCache[fileName] = java.util.Optional.ofNullable(it) }
    }
    private val captureInfoCache = java.util.concurrent.ConcurrentHashMap<String, java.util.Optional<Pair<String?, java.time.LocalDateTime>>>()

    private fun parseCaptureInfo(fileName: String): Pair<String?, java.time.LocalDateTime>? {
        val m = Regex("""^Lumen_(?:(.+)_)?(\d{8}_\d{6})\.\w+$""").find(fileName) ?: return null
        val at = runCatching { java.time.LocalDateTime.parse(m.groupValues[2], java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) }.getOrNull() ?: return null
        return m.groupValues[1].ifEmpty { null }?.replace('-', ' ') to at
    }

    fun comboScript(combo: Combo, component: String, capture: Boolean = false, gameMenu: Boolean = false): String {
        val menuComponent = component.substringBefore('/') + "/.GameMenuActivity"
        // The game being played, read from Lumen's own settings file, for naming captures.
        val prefsFile = "/data/data/${component.substringBefore('/')}/shared_prefs/lumen.xml"
        val trigger = when (combo) {
            Combo.SelectStart -> "[ \$sel = 1 ] && [ \$sta = 1 ]"
            Combo.HomeButton -> "[ \$mode = 1 ]"
            Combo.Off -> "false"
        }
        return """
            #!/system/bin/sh
            # Lumen controller combo watcher. Started by the Lumen launcher; safe to delete.
            sel=0; sta=0; mode=0; r1=0; l1=0; l3=0; r3=0; last=0; shot=0; clip=0; menu=0; recpid=""
            # "Pokemon-Emerald_" for the game Lumen started (empty when there's none), like Root.captureName.
            gamename() {
              t=${'$'}(sed -n 's/.*name="np_file">\([A-Za-z0-9-]*\)<.*/\1/p' $prefsFile 2>/dev/null | head -1)
              [ -n "${'$'}t" ] && echo "${'$'}{t}_"
            }
            getevent -ql 2>/dev/null | while read dev type code value; do
              [ "${'$'}type" = "EV_KEY" ] || continue
              case "${'$'}value" in DOWN|00000001) v=1 ;; UP|00000000) v=0 ;; *) continue ;; esac
              case "${'$'}code" in
                BTN_SELECT|KEY_SELECT) sel=${'$'}v ;;
                BTN_START|KEY_ENTER_START) sta=${'$'}v ;;
                BTN_MODE|KEY_HOMEPAGE) mode=${'$'}v ;;
                BTN_TR|BTN_TR2) r1=${'$'}v ;;
                BTN_TL|BTN_TL2) l1=${'$'}v ;;
                BTN_THUMBL) l3=${'$'}v ;;
                BTN_THUMBR) r3=${'$'}v ;;
                *) continue ;;
              esac
              if $capture && [ ${'$'}sel = 1 ] && [ ${'$'}r1 = 1 ]; then
                now=${'$'}(date +%s)
                if [ ${'$'}((now - shot)) -ge 2 ]; then
                  shot=${'$'}now
                  mkdir -p $CAPTURES
                  f="$CAPTURES/Lumen_${'$'}(gamename)${'$'}(date +%Y%m%d_%H%M%S).png"
                  screencap -p "${'$'}f" && cmd vibrator_manager synced oneshot 60 >/dev/null 2>&1
                fi
                continue
              fi
              if $gameMenu && [ ${'$'}l3 = 1 ] && [ ${'$'}r3 = 1 ]; then
                now=${'$'}(date +%s)
                if [ ${'$'}((now - menu)) -ge 2 ]; then
                  menu=${'$'}now
                  am start -n $menuComponent -f 0x10000000 >/dev/null 2>&1
                fi
                continue
              fi
              if $capture && [ ${'$'}sel = 1 ] && [ ${'$'}l1 = 1 ]; then
                now=${'$'}(date +%s)
                if [ ${'$'}((now - clip)) -ge 2 ]; then
                  clip=${'$'}now
                  if [ -n "${'$'}recpid" ] && kill -0 ${'$'}recpid 2>/dev/null; then
                    kill -INT ${'$'}recpid; recpid=""
                    cmd vibrator_manager synced oneshot 40 >/dev/null 2>&1; sleep 0.15; cmd vibrator_manager synced oneshot 40 >/dev/null 2>&1
                  else
                    mkdir -p $CAPTURES
                    screenrecord --bit-rate 8000000 --time-limit 180 "$CAPTURES/Lumen_${'$'}(gamename)${'$'}(date +%Y%m%d_%H%M%S).mp4" >/dev/null 2>&1 &
                    recpid=${'$'}!
                    cmd vibrator_manager synced oneshot 120 >/dev/null 2>&1
                  fi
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

    fun startCombo(context: Context, combo: Combo, capture: Boolean = false, gameMenu: Boolean = false): ShellResult {
        stopCombo()
        if (combo == Combo.Off && !capture && !gameMenu) return ShellResult(true, "off")
        val component = "${context.packageName}/.MainActivity"
        val local = File(context.filesDir, "lumen-combo.sh").apply { writeText(comboScript(combo, component, capture, gameMenu)) }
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

    /** Runs the graphics chip at full speed. Returns the governor to put back afterwards, or null. */
    fun boostGpu(): String? {
        val node = "/sys/class/kgsl/kgsl-3d0/devfreq/governor"
        val before = run("cat $node").takeIf { it.ok }?.out?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (before == "performance") return null
        return if (run("echo performance > $node").ok) before else null
    }

    fun restoreGpu(governor: String) = run("echo $governor > /sys/class/kgsl/kgsl-3d0/devfreq/governor")

    fun boostForGame() = run("am kill-all; sync; echo 3 > /proc/sys/vm/drop_caches; true", 20)

    // ---- Battery care ------------------------------------------------------------------------------

    private const val BATTERY_SCRIPT = "/data/local/tmp/lumen-battery.sh"
    const val BATTERY_STATE = "/data/local/tmp/lumen-battery.state"

    /**
     * A root script that keeps the battery from charging past [limit]%. If the kernel has a charge
     * threshold it's used directly; otherwise charging is paused at the limit and resumed 2% below it.
     * It writes which method it found to [BATTERY_STATE] ("none" if the device has no control).
     */
    fun batteryScript(limit: Int): String = """
        #!/system/bin/sh
        # Lumen battery care: stop charging at $limit%. Started by the Lumen launcher; safe to delete.
        B=/sys/class/power_supply/battery
        if [ -w ${'$'}B/charge_control_end_threshold ]; then
          echo $limit > ${'$'}B/charge_control_end_threshold && echo "threshold" > $BATTERY_STATE && exit 0
        fi
        for n in input_suspend charging_enabled battery_charging_enabled; do
          [ -w ${'$'}B/${'$'}n ] && node=${'$'}n && break
        done
        if [ -z "${'$'}node" ]; then echo "none" > $BATTERY_STATE; exit 0; fi
        echo "${'$'}node" > $BATTERY_STATE
        stop() { if [ ${'$'}node = input_suspend ]; then echo 1 > ${'$'}B/${'$'}node; else echo 0 > ${'$'}B/${'$'}node; fi; }
        go() { if [ ${'$'}node = input_suspend ]; then echo 0 > ${'$'}B/${'$'}node; else echo 1 > ${'$'}B/${'$'}node; fi; }
        while true; do
          c=${'$'}(cat ${'$'}B/capacity)
          if [ "${'$'}c" -ge $limit ]; then stop; elif [ "${'$'}c" -le ${limit - 2} ]; then go; fi
          sleep 60
        done
    """.trimIndent() + "\n"

    /** Starts battery care at [limit]% (or turns it off and restores normal charging when limit is 0). */
    fun startBatteryCare(context: Context, limit: Int): String {
        run("pkill -f 'lumen-batter[y].sh'; B=/sys/class/power_supply/battery; " +
            "[ -w \$B/charge_control_end_threshold ] && echo 100 > \$B/charge_control_end_threshold; " +
            "[ -w \$B/input_suspend ] && echo 0 > \$B/input_suspend; " +
            "[ -w \$B/charging_enabled ] && echo 1 > \$B/charging_enabled; " +
            "[ -w \$B/battery_charging_enabled ] && echo 1 > \$B/battery_charging_enabled; rm -f $BATTERY_STATE; true")
        if (limit <= 0) return "off"
        val local = File(context.filesDir, "lumen-battery.sh").apply { writeText(batteryScript(limit)) }
        run("cp '${local.absolutePath}' $BATTERY_SCRIPT && chmod 755 $BATTERY_SCRIPT && (nohup sh $BATTERY_SCRIPT >/dev/null 2>&1 &)")
        Thread.sleep(800)
        return run("cat $BATTERY_STATE").out.trim().ifEmpty { "unknown" }
    }

    fun batteryCareRunning(): Boolean = run("pgrep -f 'lumen-batter[y].sh' >/dev/null || [ \"\$(cat $BATTERY_STATE 2>/dev/null)\" = threshold ]").ok

    // ---- Updates ---------------------------------------------------------------------------------------

    /** Installs an APK silently. Lumen restarts on its own afterwards because it is the home app. */
    fun install(apk: File): ShellResult {
        val tmp = "/data/local/tmp/lumen-update.apk"
        // Files on shared storage are read through /data/media, which root can always reach.
        val src = io.github.emotionalleaves.lumen.games.EmulatorSetup.rootPath(apk.absolutePath)
        return run("cp '$src' $tmp && chmod 644 $tmp && pm install -r $tmp; r=\$?; rm -f $tmp; exit \$r", 180)
    }
}
