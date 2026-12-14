package io.github.emotionalleaves.lumen.games

import android.content.Context
import android.net.ConnectivityManager
import io.github.emotionalleaves.lumen.root.Root
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Sets emulators up so games just play: installs RetroArch from libretro's official server, writes
 * console-style RetroArch settings, and installs the cores for every system that has games. Root only.
 */
class EmulatorSetup(private val context: Context, private val library: GameLibrary) {
    companion object {
        const val RA = "com.retroarch.aarch64"
        private const val STABLE = "https://buildbot.libretro.com/stable/"

        /** Highest version in the buildbot's listing ("1.21.0" beats "1.9.9"). */
        fun newestVersion(listing: String): String? = Regex("""href="/stable/(\d+)\.(\d+)\.(\d+)/"""").findAll(listing)
            .map { m -> m.groupValues.drop(1).map { it.toInt() } }
            .maxWithOrNull(compareBy<List<Int>>({ it[0] }, { it[1] }, { it[2] }))?.joinToString(".")

        /** RetroArch settings Lumen starts from. Only written once; anything changed later in RetroArch is kept. */
        val DEFAULTS = linkedMapOf(
            "video_fullscreen" to "true",
            "input_autodetect_enable" to "true",
            "input_menu_toggle_gamepad_combo" to "4", // Start + Select opens RetroArch's menu
            "config_save_on_exit" to "true",
            "notification_show_autoconfig" to "false",
            "network_cmd_enable" to "true", // lets Lumen's in-game menu save, load and fast-forward
            "network_cmd_port" to "55355",
        ) + io.github.emotionalleaves.lumen.RetroArchKeys.CONFIG

        /** Settings earlier versions preset that can hang RetroArch on some devices; removed if Lumen put them there. */
        /**
         * Values Lumen sets even if the file already has the key. Auto-loading a save state was preset by
         * earlier versions; a bad automatic state makes the same game open to a black screen every time.
         */
        val FORCED = linkedMapOf(
            "savestate_auto_load" to "false", "savestate_auto_save" to "false",
            // A small picture saved with each state, shown on the Continue card so you can see where you left off.
            "savestate_thumbnail_enable" to "true",
            // RetroArch's own log, so a failed start can be explained (it's off by default).
            "log_verbosity" to "true", "frontend_log_level" to "1", "libretro_log_level" to "1", "log_to_file" to "false",
        )

        /** RetroArch's most compatible settings, used after a crash: OpenGL, no threaded video, OpenSL audio. */
        val SAFE = linkedMapOf("video_driver" to "gl", "video_threaded" to "false", "audio_driver" to "opensl", "video_shader_enable" to "false", "video_hard_sync" to "false")

        val RETIRED = listOf("video_driver = \"vulkan\"", "audio_latency = \"64\"", "menu_driver = \"ozone\"", "system_directory = \"${Bios.SYSTEM_DIR}\"")

        /** /storage/emulated/0/… as root can always reach it (the real folder behind shared storage). */
        fun rootPath(p: String) = if (p.startsWith("/storage/emulated/0/")) "/data/media/0/" + p.removePrefix("/storage/emulated/0/") else p

        /** Arcade cores of 50 MB and up: not fetched as backups. */
        val HUGE_CORES = setOf("mame", "mamearcade", "mame2010", "mame2015", "mame2016", "fbalpha2012")

        /** The 64-bit RetroArch APK if there is one (it's the one that runs on handhelds), newest first. */
        fun pickRetroArchApk(files: List<File>): File? = files
            .filter { it.isFile && it.length() > 10_000_000 && Regex("(?i)^retroarch.*\\.apk$").matches(it.name) }
            .sortedWith(compareBy<File> { f -> if (Regex("(?i)aarch64|arm64").containsMatchIn(f.name)) 0 else if (Regex("(?i)ra32|armeabi|x86").containsMatchIn(f.name)) 2 else 1 }.thenByDescending { it.lastModified() })
            .firstOrNull()

        fun configText(existing: String?, safe: Boolean = false, controls: Map<String, String> = emptyMap()): String {
            val forced = LinkedHashMap(FORCED).apply { if (safe) putAll(SAFE); putAll(controls) }
            return configWith(existing, forced)
        }

        /**
         * RetroArch control settings for the Retroid's controller style, so games and RetroArch's menu work
         * the same in Xbox and Retro mode with nothing to set up:
         * - Port 1's face buttons are left to RetroArch's official Pocket 5 profile for the current mode
         *   (a fixed binding saved for one mode would swap A/B and X/Y in the other);
         * - the menu confirms with the same physical button as Lumen.
         * Nothing changes for other controllers.
         */
        fun controlSettings(style: io.github.emotionalleaves.lumen.input.ControllerStyle, swap: Boolean): Map<String, String> =
            if (style == io.github.emotionalleaves.lumen.input.ControllerStyle.Other) emptyMap()
            else linkedMapOf(
                "input_autodetect_enable" to "true",
                "input_player1_a_btn" to "nul", "input_player1_b_btn" to "nul",
                "input_player1_x_btn" to "nul", "input_player1_y_btn" to "nul",
                "menu_swap_ok_cancel_buttons" to io.github.emotionalleaves.lumen.input.ButtonLabels.retroArchSwapOk(style, swap).toString(),
            )

        /**
         * RetroArch settings tuned for the Retroid: key to (RetroArch's own default, Lumen's value). Each is set once
         * per RetroArch install, and only while it's still at RetroArch's default, so anything you change stays.
         * Defaults from RetroArch's source (config.def.h, configuration.c).
         */
        val TUNED = linkedMapOf(
            // On phones RetroArch draws touch buttons over the game; the Retroid has real ones.
            "input_overlay_enable" to ("true" to "false"),
            "input_overlay_hide_when_gamepad_connected" to ("false" to "true"),
            // Fast-forward at 4x instead of "as fast as possible", which makes games hard to follow.
            "fastforward_ratio" to ("0.000000" to "4.000000"),
            // Fewer pop-ups when a game starts.
            "notification_show_remap_load" to ("true" to "false"),
            "notification_show_config_override_load" to ("true" to "false"),
        )

        /** The tuned settings to write now, given the current file and the keys already tuned before. */
        fun tunedSettings(existing: String, alreadyTuned: Set<String>): Map<String, String> = TUNED.filterKeys { it !in alreadyTuned }
            .filter { (k, v) ->
                val cur = Regex("""(?m)^\s*${Regex.escape(k)}\s*=\s*"([^"]*)"""").find(existing)?.groupValues?.get(1)
                cur == null || cur == v.first || cur.toDoubleOrNull()?.let { n -> v.first.toDoubleOrNull() == n } == true
            }.mapValues { it.value.second }

        /**
         * Run-ahead (one frame) for the light 8- and 16-bit cores: removes a frame of input lag, which the Retroid's
         * Snapdragon 865 runs easily. Written as RetroArch per-core overrides (config/<core>/<core>.cfg), only where
         * no override exists yet. Core names from libretro-core-info.
         */
        val RUN_AHEAD_CORES = listOf("Snes9x", "Genesis Plus GX", "Mesen", "FCEUmm", "Nestopia", "Gambatte", "SameBoy", "PicoDrive", "SMS Plus GX", "Beetle PCE Fast")
        const val RUN_AHEAD_OVERRIDE = "run_ahead_enabled = \"true\"\nrun_ahead_frames = \"1\"\nrun_ahead_secondary_instance = \"true\"\n"

        /**
         * Core options for sharper 3D games, which the Snapdragon 865 runs at full speed:
         * core folder (its library name) to option to (the core's default, Lumen's value). From each core's own
         * libretro_core_options.h. Set once, and only while still at the core's default.
         */
        val CORE_TUNING = linkedMapOf(
            "Mupen64Plus-Next" to mapOf("mupen64plus-43screensize" to ("640x480" to "1280x960")), // N64 at twice its resolution
            "PCSX-ReARMed" to mapOf("pcsx_rearmed_neon_enhancement_enable" to ("disabled" to "enabled")), // PS1 3D at twice its resolution
            "Flycast" to mapOf("reicast_internal_resolution" to ("640x480" to "1280x960")), // Dreamcast at twice its resolution
            "YabaSanshiro" to mapOf("yabasanshiro_resolution_mode" to ("original" to "2x")), // Saturn at twice its resolution
        )

        /** A core options file (`key = "value"` lines) with the tuning applied where still at the default; null if unchanged. */
        fun tuneOptions(opt: String?, tuning: Map<String, Pair<String, String>>, skip: Set<String>): String? {
            val lines = opt?.lines()?.filter { it.isNotBlank() }?.toMutableList() ?: mutableListOf()
            var changed = false
            for ((k, v) in tuning) {
                if (k in skip) continue
                val i = lines.indexOfFirst { it.substringBefore('=').trim() == k }
                val cur = if (i >= 0) lines[i].substringAfter('=').trim().trim('"') else null
                if (cur == null) { lines += "$k = \"${v.second}\""; changed = true }
                else if (cur == v.first) { lines[i] = "$k = \"${v.second}\""; changed = true }
            }
            return if (changed) lines.joinToString("\n") + "\n" else null
        }

        /**
         * LCD screen filters per core (RetroArch shader presets that ship inside RetroArch, found on a real RetroArch
         * under <shader folder>/shaders_glsl/handheld). Written as RetroArch's automatic core presets
         * (<config>/<core>/<core>.glslp), only where no preset exists, and marked so Lumen can take them away again.
         */
        val LCD_FILTERS = linkedMapOf(
            "mGBA" to "handheld/lcd-grid-v2-gba-color.glslp",
            "Gambatte" to "handheld/lcd-grid-v2-gbc-color.glslp",
            "SameBoy" to "handheld/lcd-grid-v2-gbc-color.glslp",
        )
        const val LUMEN_PRESET_MARK = "# Made by Lumen (Settings > Screen > Handheld screen filters)"
        fun lcdPreset(shaderDir: String, rel: String) = "$LUMEN_PRESET_MARK\n#reference \"$shaderDir/shaders_glsl/$rel\"\n"

        /** RetroArch's official Pocket 5 profiles (Retro and Xbox mode), bundled in Lumen's assets/autoconfig. */
        val PAD_PROFILES = listOf("Retroid_Pocket_5.cfg", "Retroid_Pocket_5_Xbox.cfg")

        private fun configWith(existing: String?, FORCED: Map<String, String>): String {
            val lines = existing?.lines()?.filter { it.isNotBlank() && it.trim() !in RETIRED }
                ?.filter { l -> FORCED.keys.none { k -> l.substringBefore('=').trim() == k } }?.toMutableList() ?: mutableListOf()
            val have = lines.mapNotNull { it.substringBefore('=').trim().takeIf { k -> k.isNotEmpty() } }.toSet()
            DEFAULTS.forEach { (k, v) -> if (k !in have) lines += "$k = \"$v\"" }
            FORCED.forEach { (k, v) -> lines += "$k = \"$v\"" }
            return lines.joinToString("\n") + "\n"
        }
    }


    fun onWifi(): Boolean = runCatching { !context.getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered }.getOrDefault(false)

    /** RetroArch's own settings file, the one every frontend (and RetroArch itself) uses. */
    /** The path RetroArch itself uses (what goes in the CONFIGFILE extra). */
    fun raConfigPath(pkg: String = RA) = "/storage/emulated/0/Android/data/$pkg/files/retroarch.cfg"

    /** The same file as root sees it. Android 11+ hides other apps' Android/data under /storage, even from root. */
    fun raConfigRootPath(pkg: String = RA) = rootPath(raConfigPath(pkg))

    /**
     * Adds Lumen's settings to RetroArch's own settings file (root), keeping everything already there.
     * Only once RetroArch has created that file on its first run.
     */
    fun writeConfig(pkg: String = RA, forGame: Map<String, String> = emptyMap()): Boolean {
        if (!Root.available()) return false
        val path = raConfigRootPath(pkg)
        val existing = Root.run("cat '$path'").takeIf { it.ok }?.out ?: return false
        // RetroArch re-sorts the file when it saves, so compare the settings, not their order.
        val style = io.github.emotionalleaves.lumen.input.ButtonLabels.style
        val swap = runCatching { io.github.emotionalleaves.lumen.data.Prefs(context).settings().nintendoLayout }.getOrDefault(false)
        if (style != io.github.emotionalleaves.lumen.input.ControllerStyle.Other) installPadProfiles(pkg, existing)
        val prefs = io.github.emotionalleaves.lumen.data.Prefs(context)
        val tunedBefore = TUNED.keys.filter { prefs.flag("tuned_${pkg}_$it") }.toSet()
        val tuned = tunedSettings(existing, tunedBefore)
        // Safe mode (after a crash) turns RetroArch's screen filters off; once it's over they come back, or the
        // handheld LCD filters (and any filter of yours) would stay off for good.
        val safe = safeMode(pkg)
        val lcdOn = runCatching { prefs.settings().lcdFilters }.getOrDefault(true)
        val filters = if (!safe && lcdOn) mapOf("video_shader_enable" to "true") else emptyMap()
        val want = configText(existing, safe, controlSettings(style, swap) + tuned + forGame + filters)
        installRunAhead(pkg, existing)
        tuneCores(pkg, existing)
        lcdFilters(pkg, existing, runCatching { io.github.emotionalleaves.lumen.data.Prefs(context).settings().lcdFilters }.getOrDefault(true))
        // Every tuned key is looked at once: set now, or left alone for good because you'd already changed it.
        fun markTuned() = TUNED.keys.forEach { prefs.setFlag("tuned_${pkg}_$it") }
        if (want.lines().filter { it.isNotBlank() }.toSet() == existing.lines().filter { it.isNotBlank() }.toSet()) { markTuned(); return true }
        val tmp = File(context.cacheDir, "retroarch.cfg").apply { writeText(want) }
        val ok = Root.run("cat '${tmp.absolutePath}' > '$path'").ok
        tmp.delete()
        if (ok) markTuned()
        return ok
    }

    /**
     * Puts RetroArch's official Pocket 5 controller profiles (Retro and Xbox mode) where RetroArch looks for them,
     * so its buttons are right in either mode even if this RetroArch build shipped without them (root).
     */
    fun installPadProfiles(pkg: String, config: String): Boolean = runCatching {
        val set = Regex("""(?m)^joypad_autoconfig_dir\s*=\s*"([^"]*)"""").find(config)?.groupValues?.get(1)
        val base = rootPath(set?.takeIf { it.isNotBlank() && it != "default" && !it.startsWith(":") } ?: "/data/data/$pkg/autoconfig")
        val tmp = File(context.cacheDir, "pads").apply { mkdirs() }
        PAD_PROFILES.forEach { name -> context.assets.open("autoconfig/$name").use { i -> File(tmp, name).outputStream().use { i.copyTo(it) } } }
        val copies = PAD_PROFILES.joinToString("; ") { "cmp -s '${tmp.absolutePath}/$it' \"\$d/$it\" || cp '${tmp.absolutePath}/$it' \"\$d/$it\"" }
        // The files must belong to RetroArch (owner and SELinux label of its own folder), or it can't read them.
        val ok = Root.run("d='$base/android'; mkdir -p \"\$d\" && $copies; " +
            "o=\$(stat -c %u:%g '/data/data/$pkg' 2>/dev/null) && chown -R \$o '$base' 2>/dev/null; chmod -R a+rX '$base' 2>/dev/null; " +
            "c=\$(stat -c %C '/data/data/$pkg' 2>/dev/null) && case '$base' in /data/data/*) chcon -R \"\$c\" '$base' 2>/dev/null;; esac; " +
            "ls \"\$d\" | grep -c Retroid_Pocket_5", 15)
        tmp.deleteRecursively()
        ok.ok && (ok.out.trim().toIntOrNull() ?: 0) >= 2
    }.getOrDefault(false)

    /**
     * Sets a standalone emulator's face buttons for the Retroid's current controller style before it starts
     * (see [StandaloneControls]); returns what it changed, for the launch steps. Root.
     */
    fun fixStandaloneControls(pkg: String): String? {
        val style = io.github.emotionalleaves.lumen.input.ButtonLabels.style
        if (style == io.github.emotionalleaves.lumen.input.ControllerStyle.Other || !Root.available()) return null
        val (name, paths, fix) = when {
            pkg in StandaloneControls.PPSSPP_PACKAGES -> Triple("PPSSPP", StandaloneControls.ppssppIniPaths(pkg)) { s: String -> StandaloneControls.ppsspp(s, style) }
            StandaloneControls.isDolphin(pkg) -> Triple("Dolphin", StandaloneControls.dolphinIniPaths(pkg)) { s: String -> StandaloneControls.dolphin(s, style) }
            StandaloneControls.isMelonDs(pkg) -> Triple("melonDS", StandaloneControls.melonDsPaths(pkg)) { s: String -> StandaloneControls.melonDs(s, style) }
            StandaloneControls.isCitraFamily(pkg) -> Triple("3DS emulator", StandaloneControls.citraIniPaths(pkg)) { s: String -> StandaloneControls.azahar(s, style) }
            else -> return null
        }
        val changed = paths.mapNotNull { path ->
            val ini = Root.run("cat '$path' 2>/dev/null", 5).takeIf { it.ok && it.out.isNotBlank() }?.out ?: return@mapNotNull null
            val fixed = fix(ini) ?: return@mapNotNull null
            // Emulators save their mapping when they close, so it must not be running while the file changes.
            Root.run("am force-stop $pkg", 5)
            val tmp = File(context.cacheDir, "pad.ini").apply { writeText(fixed) }
            val ok = Root.run("cat '${tmp.absolutePath}' > '$path'", 5).ok
            tmp.delete()
            path.takeIf { ok }
        }
        return if (changed.isEmpty()) null else "$name buttons set for ${style.label} mode"
    }

    /**
     * RetroArch's config folders as root sees them, each with the folder that must exist for it to be in use:
     * its own setting if set; otherwise /RetroArch/config (RetroArch with full storage access, which Lumen gives it)
     * and its app folder.
     */
    private fun raConfigDirs(pkg: String, config: String): List<Pair<String, String>> {
        val set = Regex("""(?m)^rgui_config_directory\s*=\s*"([^"]*)"""").find(config)?.groupValues?.get(1)
        return set?.takeIf { it.isNotBlank() && it != "default" && !it.startsWith(":") }?.let { listOf(rootPath(it) to rootPath(it).substringBeforeLast('/')) }
            ?: listOf("/data/media/0/RetroArch/config" to "/data/media/0/RetroArch", rootPath("/storage/emulated/0/Android/data/$pkg/files/config") to rootPath("/storage/emulated/0/Android/data/$pkg"))
    }

    /**
     * Adds (or, when turned off, removes) Lumen's LCD screen filters for the handheld cores (see [LCD_FILTERS]).
     * Never touches a preset that isn't Lumen's. Root.
     */
    private fun lcdFilters(pkg: String, config: String, on: Boolean) {
        val set = Regex("""(?m)^video_shader_dir\s*=\s*"([^"]*)"""").find(config)?.groupValues?.get(1)
        val shaderDir = set?.takeIf { it.isNotBlank() && it != "default" && !it.startsWith(":") } ?: "/data/user/0/$pkg/shaders"
        for ((dir, base) in raConfigDirs(pkg, config)) {
            if (!Root.run("[ -d '$base' ]", 5).ok) continue
            val script = LCD_FILTERS.entries.joinToString("; ") { (core, rel) ->
                val preset = "$dir/$core/$core.glslp"
                if (on) {
                    val body = lcdPreset(shaderDir, rel).replace("'", "'\\''")
                    // Only if the shader is really there and there's no preset of yours.
                    "[ -f '$shaderDir/shaders_glsl/$rel' ] && ! ls '$dir/$core/$core'.glslp '$dir/$core/$core'.slangp '$dir/$core/$core'.cgp >/dev/null 2>&1 && " +
                        "mkdir -p '$dir/$core' && printf '%s' '$body' > '$preset'"
                } else "grep -q 'Made by Lumen' '$preset' 2>/dev/null && rm -f '$preset'"
            }
            Root.run("$script; o=\$(stat -c %u:%g '$base' 2>/dev/null) && chown -R \$o '$dir' 2>/dev/null; chmod -R a+rX '$dir' 2>/dev/null; true", 15)
        }
    }

    /** Applies [CORE_TUNING] to each core's options file, once per option (root). */
    private fun tuneCores(pkg: String, config: String) {
        val prefs = io.github.emotionalleaves.lumen.data.Prefs(context)
        for ((core, tuning) in CORE_TUNING) {
            val done = tuning.keys.filter { prefs.flag("coreopt_${pkg}_$it") }.toSet()
            if (done.size == tuning.size) continue
            var ok = false
            for ((dir, base) in raConfigDirs(pkg, config)) {
                if (!Root.run("[ -d '$base' ]", 5).ok) continue
                val path = "$dir/$core/$core.opt"
                val cur = Root.run("cat '$path' 2>/dev/null", 5).out.takeIf { it.isNotBlank() }
                val tuned = tuneOptions(cur, tuning, done) ?: run { ok = true; null } ?: continue
                val tmp = File(context.cacheDir, "core.opt").apply { writeText(tuned) }
                ok = Root.run("mkdir -p '$dir/$core' && cat '${tmp.absolutePath}' > '$path'; o=\$(stat -c %u:%g '$base' 2>/dev/null) && chown -R \$o '$dir/$core'; chmod -R a+rX '$dir/$core'; true", 10).ok || ok
                tmp.delete()
            }
            if (ok) tuning.keys.forEach { prefs.setFlag("coreopt_${pkg}_$it") }
        }
    }

    /** Adds the run-ahead overrides (see [RUN_AHEAD_CORES]) once per core, where RetroArch has none yet (root). */
    private fun installRunAhead(pkg: String, config: String) {
        val prefs = io.github.emotionalleaves.lumen.data.Prefs(context)
        val todo = RUN_AHEAD_CORES.filter { !prefs.flag("runahead2_${pkg}_$it") }
        if (todo.isEmpty()) return
        val dirs = raConfigDirs(pkg, config)
        val tmp = File(context.cacheDir, "runahead.cfg").apply { writeText(RUN_AHEAD_OVERRIDE) }
        val script = dirs.joinToString("; ") { (dir, base) ->
            val cmds = todo.joinToString("; ") { core -> "mkdir -p '$dir/$core' && { [ -e '$dir/$core/$core.cfg' ] || cp '${tmp.absolutePath}' '$dir/$core/$core.cfg'; }" }
            // Only where RetroArch's folder exists. Files must belong to RetroArch, or it can't read them.
            "if [ -d '$base' ]; then $cmds; o=\$(stat -c %u:%g '$base' 2>/dev/null) && chown -R \$o '$dir' 2>/dev/null; chmod -R a+rX '$dir' 2>/dev/null; fi"
        }
        val ok = Root.run("$script; true", 15).ok
        tmp.delete()
        if (ok) todo.forEach { prefs.setFlag("runahead2_${pkg}_$it") }
    }

    /**
     * A game's stick settings for PPSSPP (see [StandaloneControls.ppssppStick]); Auto puts PPSSPP's own defaults back
     * only if Lumen changed them before. Root.
     */
    fun applyStandaloneStick(pkg: String, own: io.github.emotionalleaves.lumen.input.StickSetting, platform: String? = null): Boolean {
        if (StandaloneControls.isDolphin(pkg) && Root.available()) return applyDolphinDeadZone(pkg, own, platform)
        if (pkg !in StandaloneControls.PPSSPP_PACKAGES || !Root.available()) return false
        val prefs = io.github.emotionalleaves.lumen.data.Prefs(context)
        val isAuto = own.sensitivity == null && own.deadZone == null
        if (isAuto && !prefs.flag("pspstick_$pkg")) return false
        var wrote = false
        for (path in StandaloneControls.ppssppSettingsPaths(pkg)) {
            val ini = Root.run("cat '$path' 2>/dev/null", 5).takeIf { it.ok && it.out.isNotBlank() }?.out ?: continue
            val fixed = StandaloneControls.ppssppStick(ini, own.sensitivity, own.deadZone) ?: continue
            Root.run("am force-stop $pkg", 5)
            val tmp = File(context.cacheDir, "ppsspp.ini").apply { writeText(fixed) }
            wrote = Root.run("cat '${tmp.absolutePath}' > '$path'", 5).ok || wrote
            tmp.delete()
        }
        if (isAuto) prefs.clearFlag("pspstick_$pkg") else if (wrote) prefs.setFlag("pspstick_$pkg")
        return wrote
    }

    /** Dolphin's dead zone for this game: your value, or Auto where Dolphin is still at its factory 0 (root). */
    private fun applyDolphinDeadZone(pkg: String, own: io.github.emotionalleaves.lumen.input.StickSetting, platform: String?): Boolean {
        val dz = own.deadZone ?: io.github.emotionalleaves.lumen.input.Stick.auto(platform).second
        val lumenValues = io.github.emotionalleaves.lumen.input.Stick.DEAD_ZONE.map { String.format(java.util.Locale.US, "%.1f", it.toDouble()) }.toSet()
        var wrote = false
        for (path in StandaloneControls.dolphinIniPaths(pkg).filter { it.endsWith("GCPadNew.ini") }) {
            val ini = Root.run("cat '$path' 2>/dev/null", 5).takeIf { it.ok && it.out.isNotBlank() }?.out ?: continue
            val fixed = StandaloneControls.dolphinDeadZone(ini, dz, onlyIfFactory = own.deadZone == null, lumenWrote = lumenValues) ?: continue
            Root.run("am force-stop $pkg", 5)
            val tmp = File(context.cacheDir, "gcpad.ini").apply { writeText(fixed) }
            wrote = Root.run("cat '${tmp.absolutePath}' > '$path'", 5).ok || wrote
            tmp.delete()
        }
        return wrote
    }

    /** Where RetroArch looks for BIOS files: its own setting if set, otherwise its default folder. */
    fun raSystemDir(pkg: String = RA): String {
        val cfg = Root.run("cat '${raConfigRootPath(pkg)}' 2>/dev/null").out
        val set = Regex("""(?m)^system_directory\s*=\s*"([^"]*)"""").find(cfg)?.groupValues?.get(1)
        return rootPath(set?.takeIf { it.isNotBlank() && it != "default" && !it.startsWith(":") } ?: "/storage/emulated/0/Android/data/$pkg/files/system")
    }

    /** Copies everything in Lumen's BIOS folder into RetroArch's own BIOS folder (root). */
    fun mirrorBios(pkg: String = RA): Boolean {
        val src = rootPath(Bios.SYSTEM_DIR)
        val dst = raSystemDir(pkg)
        // Copied files must belong to RetroArch, or it can't read them.
        return Root.run("[ -d '$src' ] || exit 0; mkdir -p '$dst' && cp -rn '$src'/. '$dst'/ 2>/dev/null; " +
            "o=\$(stat -c %u:%g '${rootPath("/storage/emulated/0/Android/data/$pkg")}' 2>/dev/null) && chown -R \$o '$dst' 2>/dev/null; true").ok
    }

    /**
     * RetroArch unpacks its own files the first time its menu opens. Started straight into a game before
     * that, it can hang ("isn't responding"). This checks for those files and, if missing, opens RetroArch's
     * menu briefly in the background, waits for it to finish, then closes it again.
     */
    fun retroArchReady(pkg: String = RA): Boolean =
        Root.run("ls -d '${raConfigRootPath(pkg)}' /data/data/$pkg/retroarch.cfg 2>/dev/null | head -1").out.isNotBlank()

    fun warmUpRetroArch(pkg: String = RA, status: (String) -> Unit = {}): Boolean {
        if (!Root.available()) return false
        if (retroArchReady(pkg)) return true
        status("Preparing RetroArch for its first run…")
        Root.run("am start -n $pkg/com.retroarch.browser.mainmenu.MainMenuActivity >/dev/null 2>&1")
        var ok = false
        for (i in 0 until 15) { Thread.sleep(1000); if (retroArchReady(pkg)) { ok = true; break } }
        if (ok) Thread.sleep(2000) // let it finish writing
        Root.forceStop(pkg)
        Root.run("am start -n ${context.packageName}/.MainActivity >/dev/null 2>&1")
        return ok
    }

    /** Downloads and silently installs the newest stable RetroArch. Calls [progress] with 0..100. */
    fun installRetroArch(progress: (Int) -> Unit): Boolean {
        if (!Root.available()) return false
        // A RetroArch APK already on the device (copied over USB or SD card) installs with no internet.
        localRetroArchApk()?.let { apk ->
            progress(100)
            if (Root.install(apk).ok) { Root.grantAllFiles(RA); return true }
        }
        val version = runCatching { newestVersion(URL(STABLE).readText()) }.getOrNull() ?: "1.21.0"
        val urls = listOf("${STABLE}$version/android/RetroArch_aarch64.apk", "https://buildbot.libretro.com/nightly/android/RetroArch_aarch64.apk")
        val apk = File(context.cacheDir, "RetroArch.apk")
        for (u in urls) {
            if (download(u, apk, progress)) {
                val ok = Root.install(apk).ok
                apk.delete()
                if (ok) { Root.grantAllFiles(RA); return true }
            }
        }
        return false
    }

    /** The best RetroArch APK sitting in Download or at the top of any storage (SD cards included). */
    fun localRetroArchApk(): File? = pickRetroArchApk(
        library.storageRoots().flatMap { root -> listOf(File(root, "Download"), File(root, "Downloads"), root) }
            .flatMap { d -> d.listFiles()?.toList() ?: emptyList() },
    )

    private fun download(url: String, to: File, progress: (Int) -> Unit): Boolean = runCatching {
        val c = (URL(url).openConnection() as HttpURLConnection).apply { connectTimeout = 10000; readTimeout = 30000 }
        if (c.responseCode != 200) return false
        val total = c.contentLengthLong
        var done = 0L; var last = -1
        c.inputStream.use { input ->
            to.outputStream().use { out ->
                val buf = ByteArray(256 * 1024)
                while (true) {
                    val n = input.read(buf); if (n < 0) break
                    out.write(buf, 0, n); done += n
                    if (total > 0) { val p = (done * 100 / total).toInt(); if (p != last) { last = p; progress(p) } }
                }
            }
        }
        total <= 0 || done == total
    }.getOrDefault(false)

    /**
     * Installs 64-bit RetroArch next to a 32-bit one (root): from a RetroArch APK on the device, or the newest
     * download. Then runs its first-time setup, storage access, Lumen's settings, every built-in core and BIOS.
     */
    fun ensure64BitRetroArch(status: (String) -> Unit): Boolean {
        if (!Root.available()) return false
        if (RA !in library.installedPackages()) {
            status("Getting 64-bit RetroArch…")
            if (!installRetroArch { status("Getting 64-bit RetroArch… $it%") }) return false
        }
        Root.run(prepareCommand(RA), 30)
        warmUpRetroArch(RA, status)
        writeConfig(RA)
        status("Adding emulator cores…")
        library.forgetCores()
        val have = library.cores(RA).orEmpty()
        library.bundledCores.filter { "${it}_libretro_android.so" !in have }.forEach { library.installCore(RA, it) }
        mirrorBios(RA)
        library.forgetCores()
        return RA in library.installedPackages()
    }

    /** Whether RetroArch [pkg] should use its safe settings (after a crash). Set by MainActivity. */
    var safeMode: (String) -> Boolean = { false }

    /** The newest crash report (tombstone) for [pkg] from the last few minutes, summarized, or null. */
    fun recentCrash(pkg: String): String? {
        if (!Root.available()) return null
        val t = Root.run(
            "for f in \$(ls -t /data/tombstones/tombstone_[0-9][0-9] 2>/dev/null | head -4); do " +
                "[ -n \"\$(find \$f -mmin -3 2>/dev/null)\" ] || continue; " +
                "if grep -q '>>> $pkg <<<' \$f; then grep -m1 -E '^signal' \$f; grep -m1 'Abort message' \$f; grep -m14 -E '^ +#[0-9]+ pc' \$f; break; fi; done", 15,
        ).out
        return CrashReport.summarize(t)
    }

    /**
     * Downloads every RetroArch core for the systems in [systems] (so Lumen can switch cores when one crashes,
     * later even without internet). Huge arcade cores are skipped. Returns how many were added.
     */
    fun downloadAllCores(pkg: String, systems: Set<String>, status: (String) -> Unit = {}): Int {
        if (!Root.available()) return 0
        val have = library.cores(pkg).orEmpty().toMutableSet()
        var added = 0
        val wanted = systems.mapNotNull { library.platforms[it] }.flatMap { p ->
            val best = GameLauncher.BEST_CORES[p.id].orEmpty()
            p.players.filter { it.pkg == pkg }.mapNotNull { it.core }.distinct()
                .sortedBy { c -> best.indexOf(c).let { if (it < 0) best.size else it } }.take(8)
        }.distinct().filter { it !in HUGE_CORES && "${it}_libretro_android.so" !in have }
        for ((i, core) in wanted.withIndex()) {
            status("Getting backup emulator cores… ${i + 1} of ${wanted.size}")
            if (library.installCore(pkg, core)) { added++; have += "${core}_libretro_android.so" }
        }
        library.forgetCores()
        return added
    }

    /** Every installed app that Lumen knows as an emulator for some system. */
    fun installedEmulators(): List<String> {
        val installed = library.installedPackages()
        return library.platforms.all.flatMap { p -> p.players.map { it.pkg } }.distinct().filter { it in installed && it != context.packageName }
    }

    /**
     * Uninstalls every emulator and installs it again from scratch (root): saves are backed up first and put
     * back after. RetroArch comes back as the newest version (downloaded, or a RetroArch APK on the device);
     * other emulators are reinstalled from their own app files, so they need no download. Then everything
     * is set up again. Returns a summary.
     */
    fun reinstallAll(games: List<Game>, preferred: Map<String, String>, romDirs: List<String>, status: (String) -> Unit): String {
        if (!Root.available()) return "Reinstalling emulators needs root"
        val emus = installedEmulators()
        if (emus.isEmpty()) return "No emulators installed. Use Set up emulators instead."
        status("Backing up your saves…")
        val (backup, why) = io.github.emotionalleaves.lumen.data.Backups.backUp(romDirs)
        if (backup == null && !why.contains("No saves", true)) return "Stopped before uninstalling anything: couldn't back up your saves ($why)"
        val done = mutableListOf<String>(); val failed = mutableListOf<String>()
        for ((i, pkg) in emus.withIndex()) {
            val label = library.platforms.all.flatMap { it.players }.firstOrNull { it.pkg == pkg }?.name?.substringBefore(" - ") ?: pkg
            status("Reinstalling $label (${i + 1} of ${emus.size})…")
            val isRa = pkg == RA || pkg == "com.retroarch"
            // RetroArch: get the newest one first, so nothing is uninstalled unless its replacement is in hand.
            val fresh = if (isRa) freshRetroArchApk(pkg) { status("Downloading RetroArch… $it%") } else null
            val ok = if (fresh != null) {
                Root.run("pm uninstall $pkg >/dev/null 2>&1; true", 60)
                Root.install(fresh).ok.also { if (it) fresh.delete() } || reinstallFromOwnApk(pkg)
            } else reinstallFromOwnApk(pkg)
            if (ok) { Root.run(prepareCommand(pkg), 30); done += label } else failed += label
        }
        library.forgetCores()
        // A 64-bit handheld gets 64-bit RetroArch (Lumen's built-in cores are 64-bit).
        if (android.os.Build.SUPPORTED_64_BIT_ABIS.isNotEmpty() && RA !in library.installedPackages()) ensure64BitRetroArch(status)
        // RetroArch's first run, settings, cores and BIOS, before saves go back.
        val installed = library.installedPackages()
        for (pkg in listOf(RA, "com.retroarch").filter { it in installed }) {
            warmUpRetroArch(pkg, status)
            writeConfig(pkg)
            status("Adding emulator cores…")
            val have = library.cores(pkg).orEmpty()
            library.bundledCores.filter { "${it}_libretro_android.so" !in have }.forEach { library.installCore(pkg, it) }
            mirrorBios(pkg)
        }
        if (backup != null) { status("Putting your saves back…"); io.github.emotionalleaves.lumen.data.Backups.restore(backup.path) }
        val rest = setUp(games, preferred, status)
        return buildString {
            append("Reinstalled ${done.size} emulator${if (done.size == 1) "" else "s"}")
            if (failed.isNotEmpty()) append(". Couldn't reinstall: ${failed.joinToString()}")
            if (backup != null) append(". Saves restored")
            append(". ").append(rest)
        }
    }

    /** The prepare script with its package filled in (the same file CI runs). */
    private fun prepareCommand(pkg: String) =
        "set -- '$pkg'\n" + runCatching { context.assets.open("prepare-emulator.sh").bufferedReader().readText() }.getOrDefault("")

    /** A newer RetroArch APK: one on the device, or the newest stable download (aarch64 or universal to match [pkg]). */
    private fun freshRetroArchApk(pkg: String, progress: (Int) -> Unit): File? {
        if (pkg == RA) localRetroArchApk()?.let { return it }
        val version = runCatching { newestVersion(URL(STABLE).readText()) }.getOrNull() ?: return null
        val name = if (pkg == RA) "RetroArch_aarch64.apk" else "RetroArch.apk"
        val apk = File(context.cacheDir, "fresh-$name")
        return if (download("$STABLE$version/android/$name", apk, progress)) apk else { apk.delete(); null }
    }

    /**
     * Uninstalls [pkg] completely and installs it again from a copy of its own APK files (split APKs included).
     * The copy is kept until the install succeeds, and the plain base APK is tried if the full set fails.
     */
    fun reinstallFromOwnApk(pkg: String): Boolean =
        Root.run("set -- '$pkg'\n" + context.assets.open("reinstall-emulator.sh").bufferedReader().readText(), 300).ok

    /**
     * Everything needed for the games found: RetroArch if any system has no emulator yet, Lumen's RetroArch
     * settings, and each system's core. Returns a short summary for the person.
     */
    fun setUp(games: List<Game>, preferred: Map<String, String>, status: (String) -> Unit): String {
        if (!Root.available()) return "Setting up emulators needs root"
        val systems = games.map { it.platform }.distinct()
        var installed = library.installedPackages()
        val uncovered = systems.filter { id ->
            val p = library.platforms[id] ?: return@filter false
            p.players.none { it.pkg in installed }
        }
        val raCan = uncovered.any { id -> library.platforms[id]?.players?.any { it.pkg == RA } == true } ||
            ("com.retroarch.ra32" in installed && android.os.Build.SUPPORTED_64_BIT_ABIS.isNotEmpty())
        if (raCan && RA !in installed) {
            status("Downloading RetroArch… 0%")
            if (!installRetroArch { status("Installing RetroArch… $it%") }) return "Couldn't install RetroArch. Connect to Wi-Fi once, or copy RetroArch_aarch64.apk into Download and try again."
            installed = library.installedPackages()
        }
        if (RA in installed) { Root.grantAllFiles(RA); warmUpRetroArch(RA, status); writeConfig() }
        // BIOS files anywhere on the device go where RetroArch will find them.
        status("Looking for BIOS files…")
        val biosAdded = runCatching { Bios.findAndInstall(Bios.check(Bios.forSystems(systems.toSet())).filter { it.found == null }.map { it.req }, library.storageRoots(), true) }.getOrDefault(0)
        if (RA in installed) mirrorBios(RA)
        var cores = 0
        for (id in systems) {
            val p = library.platforms[id] ?: continue
            val sample = games.first { it.platform == id }
            val player = GameLauncher.choose(p, sample.fileName, installed, preferred[id], { library.cores(it) }) { pkg, core -> pkg != "com.retroarch.ra32" && core in library.bundledCores } ?: continue
            val core = player.core ?: continue
            if (!player.isRetroArch) continue
            val have = library.cores(player.pkg)
            if (have != null && "${core}_libretro_android.so" in have) continue
            status("Getting the ${p.shortName} core…")
            if (library.installCore(player.pkg, core)) cores++
        }
        val left = systems.filter { id -> library.platforms[id]?.let { p -> GameLauncher.options(p, "x", installed).isEmpty() && p.players.none { it.pkg in installed } } == true }
        return buildString {
            append("Emulators are ready")
            if (cores > 0) append(" ($cores cores added)")
            if (biosAdded > 0) append(", $biosAdded BIOS files put in place")
            if (left.isNotEmpty()) append(". Still no emulator for ${left.joinToString { library.platforms[it]?.shortName ?: it }}")
        }
    }
}
