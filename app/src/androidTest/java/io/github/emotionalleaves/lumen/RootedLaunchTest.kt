package io.github.emotionalleaves.lumen

import android.content.Intent
import android.graphics.Bitmap
import android.util.Log
import android.view.KeyEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.emotionalleaves.lumen.games.Game
import io.github.emotionalleaves.lumen.root.Root
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Lumen with root, the way it runs on the Retroid: CI gives the emulator a stand-in `su` (tools/ci-root.sh),
 * so every root step around a game really runs: storage prep, closing RetroArch first, rewriting RetroArch's
 * settings, game boost, quiet mode, the 12-second log check, and the in-game menu's keys.
 */
@RunWith(AndroidJUnit4::class)
class RootedLaunchTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val ctx = inst.targetContext
    private val shots = File(ctx.getExternalFilesDir(null), "shots").apply { mkdirs() }
    private val su = "/data/local/tmp/lumen-su/su"

    private fun log(msg: String) = Log.i("LUMEN", "ROOTED $msg")
    private fun sh(cmd: String): String =
        inst.uiAutomation.executeShellCommand(cmd).use { pfd -> android.os.ParcelFileDescriptor.AutoCloseInputStream(pfd).readBytes().decodeToString() }
    private fun foreground() = sh("dumpsys activity activities").lines().firstOrNull { it.contains("topResumedActivity") }?.trim() ?: ""
    private fun shot(name: String) {
        val bmp: Bitmap = inst.uiAutomation.takeScreenshot() ?: return
        File(shots, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun gbaRom(): ByteArray = ByteArray(4096).also { r ->
        byteArrayOf(0xFE.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xEA.toByte()).copyInto(r, 0) // b .
        "LUMENTEST".toByteArray().copyInto(r, 0xA0)
        r[0xB2] = 0x96.toByte()
        var c = 0; for (a in 0xA0..0xBC) c -= r[a]; r[0xBD] = (c - 0x19).toByte()
    }

    @Test
    fun gbaGameWithRootLikeTheRetroid() {
        val pkg = "com.retroarch"
        assumeTrue("RetroArch isn't installed", runCatching { ctx.packageManager.getPackageInfo(pkg, 0) }.isSuccess)
        assumeTrue("no stand-in su on this emulator", File(su).exists())
        Root.su = su
        try {
            assertTrue("Lumen should have root through the stand-in su: ${Root.run("id").out}", Root.available())
            val name = "Pokemon Unbound Test (World).gba"
            val dir = File(ctx.getExternalFilesDir(null), "rooted").apply { mkdirs() }
            val staged = File(dir, name).apply { writeBytes(gbaRom()) }
            val path = "/sdcard/ROMs/gba/$name"
            sh("sh " + File(dir, "put.sh").apply { writeText("mkdir -p /sdcard/ROMs/gba\ncp '${staged.absolutePath}' '$path'\n") }.absolutePath)

            ctx.getSharedPreferences("lumen", 0).edit().clear().putBoolean("flag_data_checked", true).putBoolean("intro", false).putBoolean("sounds", false).putBoolean("welcomed", true).commit()
            val act = inst.startActivitySync(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
            var tries = 0
            while (!act.nav.rootAvailable && tries++ < 40) Thread.sleep(250)
            log("Lumen sees root: ${act.nav.rootAvailable}")
            assertTrue("Lumen didn't detect root", act.nav.rootAvailable)
            Thread.sleep(3000)

            sh("logcat -c")
            val game = Game(path, "gba", "Pokemon Unbound Test", "World", name, 0L)
            inst.runOnMainSync { act.launchGame(game) }
            // Wait for the game (however long Lumen's preparation takes), then past Lumen's 12-second check.
            var waited = 0
            while (waited < 90 && !sh("logcat -d -s RetroArch:*").contains("Loading content file")) { Thread.sleep(1000); waited++ }
            log("RetroArch got the game after ${waited}s; Lumen's steps:\n" + act.launchSteps)
            File(shots, "rooted-steps.txt").writeText("RetroArch got the game after ${waited}s\n\n" + act.launchSteps)
            Thread.sleep(16_000)
            assertTrue("Lumen took ${waited}s to start the game (should be a few seconds):\n${act.launchSteps}", waited <= 15)
            val cfg = Root.run("cat /data/media/0/Android/data/com.retroarch/files/retroarch.cfg", 10).out
            log("RetroArch settings now: ${cfg.length} chars; " + cfg.lines().filter { it.startsWith("video_driver") || it.startsWith("savestate_auto") }.joinToString("; "))
            assertTrue("the old Vulkan setting is still in RetroArch's settings", !cfg.contains("video_driver = \"vulkan\""))
            assertTrue("save states still load automatically", cfg.contains("savestate_auto_load = \"false\""))
            // Lumen's RetroArch tuning: no touch buttons over the game, and run-ahead for the light cores.
            val runAhead = Root.run("cat /data/media/0/RetroArch/config/Gambatte/Gambatte.cfg /data/media/0/Android/data/com.retroarch/files/config/Gambatte/Gambatte.cfg 2>&1; ls -ln /data/media/0/RetroArch/config/Gambatte 2>&1 | head -3", 10).out
            log("retroarch tuning: overlay=" + cfg.lines().firstOrNull { it.startsWith("input_overlay_enable ") } + " ff=" + cfg.lines().firstOrNull { it.startsWith("fastforward_ratio") } + " runahead=" + runAhead.replace("\n", " | "))
            assertTrue("RetroArch's touch buttons are still on", cfg.contains("input_overlay_enable = \"false\""))
            // The game's stick settings (Auto for this system) go into RetroArch when it starts.
            log("stick: " + cfg.lines().filter { it.startsWith("input_analog_sensitivity") || it.startsWith("input_analog_deadzone") }.joinToString("; "))
            assertTrue("stick dead zone not set for the game", cfg.contains("input_analog_deadzone = \"0.080000\""))
            val psx = Root.run("cat /data/media/0/RetroArch/config/PCSX-ReARMed/PCSX-ReARMed.opt 2>&1; ls -ln /data/media/0/RetroArch/config/PCSX-ReARMed 2>&1", 10).out
            log("core options: " + psx.replace("\n", " | "))
            log("shader settings: " + cfg.lines().filter { it.startsWith("video_shader_enable") || it.startsWith("auto_shaders_enable") || it.startsWith("rgui_config_directory") || it.startsWith("video_shader_dir") }.joinToString("; ") +
                " safe=" + act.getSharedPreferences("lumen", 0).all.keys.filter { it.contains("safe") } +
                " ra-log: " + sh("logcat -d -s RetroArch:*").lines().filter { it.contains("GLSL] Stock") || it.contains("reset", true).not() && (it.contains("preset", true) || it.contains("[Shader", true)) }.takeLast(6).joinToString(" | ") { it.takeLast(160) })
            assertTrue("screen filters still off after safe mode", cfg.contains("video_shader_enable = \"true\""))
            val lcd = Root.run("cat /data/media/0/RetroArch/config/mGBA/mGBA.glslp /data/media/0/RetroArch/config/Gambatte/Gambatte.glslp 2>&1", 10).out
            log("lcd filters: " + lcd.replace("\n", " | "))
            assertTrue("no LCD filter preset for mGBA: $lcd", lcd.contains("lcd-grid-v2-gba-color.glslp"))
            // Where this RetroArch keeps its shaders (for per-system screen filters).
            log("shaders: " + Root.run("for d in /data/data/com.retroarch/shaders /data/data/com.retroarch/shaders_glsl /data/data/com.retroarch/files/shaders /data/media/0/RetroArch/shaders /data/media/0/Android/data/com.retroarch/files/shaders; do [ -d \$d ] && echo \"\$d: \$(ls \$d | head -8 | tr '\\n' ' ')\"; done; ls -d /data/data/com.retroarch/*/ 2>&1 | tr '\\n' ' '; grep -E '^video_shader_dir' /data/media/0/Android/data/com.retroarch/files/retroarch.cfg; find /data/data/com.retroarch /data/media/0/RetroArch -maxdepth 4 -name 'lcd*' 2>/dev/null | head -5", 20).out.replace("\n", " | "))
            assertTrue("PS1 enhanced resolution not set: $psx", psx.contains("pcsx_rearmed_neon_enhancement_enable = \"enabled\""))
            assertTrue("no run-ahead override for Gambatte: $runAhead", runAhead.contains("run_ahead_enabled = \"true\""))
            // Retroid controller profiles: does this RetroArch already have them, and can Lumen add them?
            val before = Root.run("ls /data/data/$pkg/autoconfig/android 2>&1 | grep -i -c retroid_pocket_5; ls -d /data/data/$pkg/autoconfig 2>&1", 10).out.replace('\n', ' ')
            val installed = io.github.emotionalleaves.lumen.games.EmulatorSetup(act, io.github.emotionalleaves.lumen.games.GameLibrary(act)).installPadProfiles(pkg, cfg)
            val after = Root.run("ls -lZ /data/data/$pkg/autoconfig/android/Retroid_Pocket_5*.cfg 2>&1", 10).out.replace("\n", " | ")
            log("pad profiles: before=[$before] installed=$installed after=[$after]")
            assertTrue("Lumen couldn't put the Pocket 5 controller profiles in RetroArch's folder: $after", installed)
            // Standalone emulator buttons: a PPSSPP mapping made in Retro mode gets fixed for Xbox mode (root read/write).
            val ini = "/data/media/0/PSP/SYSTEM/controls.ini"
            Root.run("mkdir -p /data/media/0/PSP/SYSTEM && printf '[ControlMapping]\\nCircle = 1-38,10-96\\nCross = 1-39,10-97\\nSquare = 1-37,10-100\\nTriangle = 1-49,10-99\\n' > $ini", 10)
            io.github.emotionalleaves.lumen.input.ButtonLabels.style = io.github.emotionalleaves.lumen.input.ControllerStyle.Xbox
            val fixedNote = io.github.emotionalleaves.lumen.games.EmulatorSetup(act, io.github.emotionalleaves.lumen.games.GameLibrary(act)).fixStandaloneControls("org.ppsspp.ppsspp")
            io.github.emotionalleaves.lumen.input.ButtonLabels.style = io.github.emotionalleaves.lumen.input.ControllerStyle.Other
            val fixedIni = Root.run("cat $ini; rm -rf /data/media/0/PSP", 10).out
            log("ppsspp fix: $fixedNote / " + fixedIni.replace("\n", " | "))
            assertTrue("PPSSPP's Cross wasn't moved for Xbox mode: $fixedIni", fixedIni.contains("Cross = 1-39,10-96"))
            val raLog = sh("logcat -d -s RetroArch:*")
            val top = foreground()
            log("top=$top lastLaunch=${act.nav.lastLaunch} toast=${act.nav.toast} overlay=${act.nav.overlay}")
            log("RetroArch said:\n" + raLog.lines().filter { it.contains("Content") || it.contains("Core]") || it.contains("ERROR") || it.contains("Video") }.takeLast(12).joinToString("\n"))
            log("launch report:\n" + File("/sdcard/Lumen/last-launch.txt").let { if (it.canRead()) it.readText().take(1500) else "(not readable)" })
            shot("40-rooted-gba-20s")
            assertTrue("RetroArch never loaded the game:\n${raLog.takeLast(1500)}", raLog.contains("Loading content file"))
            assertTrue("RetroArch reported an error:\n${raLog.takeLast(1500)}", !Regex("(?i)Could not read content|Failed to load content").containsMatchIn(raLog))
            assertTrue("20 seconds in, the game isn't on screen any more ($top; Lumen says: ${act.nav.lastLaunch})", top.contains(pkg))

            // The in-game menu's Save state, the real way: open the menu, pick Save state.
            sh("logcat -c")
            ctx.startActivity(Intent(ctx, GameMenuActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            Thread.sleep(2000)
            shot("41-rooted-menu")
            inst.sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_DOWN)
            Thread.sleep(200)
            inst.sendKeyDownUpSync(KeyEvent.KEYCODE_BUTTON_A)
            var saved = ""
            for (i in 0 until 10) { Thread.sleep(1000); saved = sh("logcat -d -s RetroArch:*"); if (saved.contains("Saving state", true)) break }
            log("save state: " + saved.lines().filter { it.contains("tate") }.takeLast(3).joinToString(" | "))
            assertTrue("Save state from the in-game menu didn't reach RetroArch", saved.contains("Saving state", true))
            // The picture saved with the state, for the Continue card (logged; not every RetroArch build writes one).
            Thread.sleep(1500)
            inst.runOnMainSync { act.findSaveState(game) }
            Thread.sleep(4000)
            log("save picture: " + (act.nav.saveShots[game.key] ?: "none") + "  state: " + act.nav.saveStates[game.key])

            // Continue from your save: close the game, start it with Continue, and RetroArch loads the state.
            sh("am force-stop $pkg")
            Thread.sleep(1500)
            sh("logcat -c")
            inst.runOnMainSync { act.continueGame(game) }
            var loaded = ""
            for (i in 0 until 40) { Thread.sleep(1000); loaded = sh("logcat -d -s RetroArch:*"); if (Regex("(?i)loading state|loaded state").containsMatchIn(loaded)) break }
            log("continue: " + loaded.lines().filter { it.contains("tate") }.takeLast(3).joinToString(" | "))
            assertTrue("Continue didn't load the save state", Regex("(?i)loading state|loaded state").containsMatchIn(loaded))
            log("save picture (after continue): " + (act.nav.saveShots[game.key] ?: "none") + "  state: " + act.nav.saveStates[game.key] +
                "  files: " + Root.run("find /data/media/0/Android/data/com.retroarch.aarch64/files /data/media/0/Android/data/com.retroarch/files /data/media/0/RetroArch /sdcard/ROMs -name '*.state*' 2>/dev/null; true", 15).out.replace('\n', ' ').take(500))
            // The full rooted in-game menu is taller than the screen: walking to the bottom must keep the focus visible,
            // and "Mark as finished" must be there and work.
            ctx.startActivity(Intent(ctx, GameMenuActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            Thread.sleep(2000)
            repeat(14) { inst.sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_DOWN); Thread.sleep(150) }
            Thread.sleep(600)
            shot("43-rooted-menu-lower")
            inst.sendKeyDownUpSync(KeyEvent.KEYCODE_BUTTON_A) // row 14 (from 0): Resume, 6 RetroArch rows, Performance, 2 stick rows, Volume, Brightness, Screenshot, Write a note, then this
            Thread.sleep(800)
            shot("44-rooted-menu-finished")
            val done = io.github.emotionalleaves.lumen.data.Prefs(ctx).finished()
            log("finished after in-game menu: $done (game ${game.key})")
            assertTrue("Mark as finished from the in-game menu didn't save", game.key in done)
            inst.sendKeyDownUpSync(KeyEvent.KEYCODE_BUTTON_B)
            Thread.sleep(800)
            // Write a note from the game: Lumen's keyboard opens for that game, and Back goes straight back to the game.
            ctx.startActivity(Intent(ctx, GameMenuActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            Thread.sleep(2000)
            repeat(13) { inst.sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_DOWN); Thread.sleep(150) }
            Thread.sleep(400)
            inst.sendKeyDownUpSync(KeyEvent.KEYCODE_BUTTON_A)
            Thread.sleep(2500)
            var noteKb = false
            inst.runOnMainSync { noteKb = (act.nav.overlay as? io.github.emotionalleaves.lumen.ui.Overlay.Keys)?.purpose == io.github.emotionalleaves.lumen.ui.KbPurpose.GameNote }
            shot("44b-rooted-note-keyboard")
            log("note keyboard from the game: $noteKb toast=${act.nav.toast} top=${foreground()}")
            assertTrue("Write a note didn't open Lumen's keyboard", noteKb)
            inst.sendKeyDownUpSync(KeyEvent.KEYCODE_BUTTON_B)
            var backInGame = false
            for (i in 0 until 10) { Thread.sleep(500); if (foreground().contains(pkg)) { backInGame = true; break } }
            log("back in the game after the note: $backInGame (${foreground()})")
            assertTrue("Back from the note didn't return to the game", backInGame)
            // Screenshot from the in-game menu (row 12): the file is named after the game.
            ctx.startActivity(Intent(ctx, GameMenuActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            Thread.sleep(2000)
            repeat(12) { inst.sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_DOWN); Thread.sleep(150) }
            inst.sendKeyDownUpSync(KeyEvent.KEYCODE_BUTTON_A)
            var shots = ""
            for (i in 0 until 10) { Thread.sleep(1000); shots = Root.run("ls /data/media/0/Pictures/Lumen 2>/dev/null; true").out; if (shots.contains("Pokemon-Unbound-Test")) break }
            log("captures: ${shots.replace('\n', ' ')}")
            assertTrue("the in-game Screenshot wasn't named after the game", Regex("Lumen_Pokemon-Unbound-Test_\\d{8}_\\d{6}\\.png").containsMatchIn(shots))
            // Back on Home, that screenshot becomes the game's background ("where you left off").
            ctx.startActivity(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
            Thread.sleep(2500)
            inst.runOnMainSync {
                act.nav.goHome()
                act.nav.homeIndex = act.nav.homeItems().indexOfFirst { it is io.github.emotionalleaves.lumen.ui.HomeItem.GameTile && it.game.key == game.key }.coerceAtLeast(0)
            }
            var thumb = false
            for (i in 0 until 10) {
                Thread.sleep(800)
                inst.runOnMainSync {
                    // Ask for the picture the way Home does (the game may not be on Home's row in this test).
                    act.nav.capturesOf(game).firstOrNull()?.let { act.nav.fxCapture(it) }
                    thumb = act.nav.captureThumbs.keys.any { it.contains("Pokemon-Unbound-Test") }
                }
                if (thumb) break
            }
            shot("45-home-capture")
            // (This test's game isn't in the scanned library, so it can't be on Home's row; what matters is that
            // starting it, here with Continue, marked it as just played for Home's order.)
            var playedAt = 0L
            inst.runOnMainSync { playedAt = act.nav.lastUsed[game.key] ?: 0L }
            log("home capture background loaded: $thumb, captures of game: ${act.nav.capturesOf(game).size}, marked played ${(System.currentTimeMillis() - playedAt) / 1000}s ago")
            assertTrue("starting the game didn't mark it as just played", System.currentTimeMillis() - playedAt < 10 * 60_000)
            // "Save and close" (row 15) over the running game: a fresh save state, then RetroArch is gone.
            ctx.startActivity(ctx.packageManager.getLaunchIntentForPackage(pkg)!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED))
            Thread.sleep(3000)
            val statesBefore = Root.run("for f in /data/media/0/RetroArch/states/*/*.state* /data/media/0/Android/data/$pkg/files/states/*/*.state*; do [ -f \"${'$'}f\" ] && stat -c '%Y %n' \"${'$'}f\"; done; true").out
            NowPlaying.set(ctx, game.title, pkg, true, game.key, game.platform)
            ctx.startActivity(Intent(ctx, GameMenuActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            Thread.sleep(2000)
            repeat(15) { inst.sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_DOWN); Thread.sleep(150) }
            shot("46-rooted-save-and-close")
            inst.sendKeyDownUpSync(KeyEvent.KEYCODE_BUTTON_A)
            var gone = false
            for (i in 0 until 15) { Thread.sleep(1000); gone = Root.run("pidof $pkg; true").out.isBlank(); if (gone) break }
            val statesAfter = Root.run("for f in /data/media/0/RetroArch/states/*/*.state* /data/media/0/Android/data/$pkg/files/states/*/*.state*; do [ -f \"${'$'}f\" ] && stat -c '%Y %n' \"${'$'}f\"; done; true").out
            log("save and close: closed=$gone; states before: ${statesBefore.replace("\n", " | ")}; after: ${statesAfter.replace("\n", " | ")}")
            assertTrue("Save and close didn't close the game", gone)
            assertTrue("Save and close didn't write a new save state", statesAfter != statesBefore)
            // The Quick menu's "Save and close": start the game again, then save and close it from Lumen.
            inst.runOnMainSync { act.continueGame(game) }
            var running = false
            for (i in 0 until 30) { Thread.sleep(1000); running = Root.run("pidof $pkg; true").out.isNotBlank(); if (running) break }
            Thread.sleep(6000) // let the game (and its state) load
            var quickHasIt = false
            inst.runOnMainSync { quickHasIt = io.github.emotionalleaves.lumen.ui.QuickCard.SaveAndClose in act.nav.quickCards() }
            val before2 = Root.run("for f in /data/media/0/RetroArch/states/*/*.state; do [ -f \"${'$'}f\" ] && stat -c '%Y %n' \"${'$'}f\"; done; true").out
            inst.runOnMainSync { act.saveAndCloseLast() }
            var gone2 = false
            for (i in 0 until 20) { Thread.sleep(1000); gone2 = Root.run("pidof $pkg; true").out.isBlank(); if (gone2) break }
            val after2 = Root.run("for f in /data/media/0/RetroArch/states/*/*.state; do [ -f \"${'$'}f\" ] && stat -c '%Y %n' \"${'$'}f\"; done; true").out
            log("quick save and close: card shown=$quickHasIt running=$running closed=$gone2 before=${before2.trim()} after=${after2.trim()}")
            assertTrue("the Quick menu didn't offer Save and close", quickHasIt)
            assertTrue("Quick menu Save and close didn't close the game", gone2)
            assertTrue("Quick menu Save and close didn't write a new save state", after2 != before2)
            // Sleep timer: a waiting root shell appears, and cancelling removes it (not left to fire: it'd end the test).
            Root.sleepTimer(30)
            Thread.sleep(800)
            val pid = Root.run("cat /data/local/tmp/lumen-sleep.pid 2>/dev/null; true").out.trim()
            val aliveOut = Root.run("grep -q '^State:.*[RS]' /proc/$pid/status 2>/dev/null && echo yes; ps -A -o ARGS 2>/dev/null | grep -c '[s]leep 1800'; true").out
            val alive = aliveOut.contains("yes")
            Root.sleepTimer(0)
            Thread.sleep(500)
            val afterOut = Root.run("grep -q '^State:.*[RS]' /proc/$pid/status 2>/dev/null && echo yes; ps -A -o ARGS 2>/dev/null | grep -c '[s]leep 1800'; true").out
            val stillThere = afterOut.contains("yes") || (afterOut.lines().lastOrNull { it.isNotBlank() }?.trim()?.toIntOrNull() ?: 0) > 0
            log("sleep timer: pid=$pid waiting=$alive (${aliveOut.trim().replace("\n", " ")}) after cancel=$stillThere (${afterOut.trim().replace("\n", " ")})")
            assertTrue("the sleep timer didn't start", alive)
            org.junit.Assert.assertFalse("cancelling the sleep timer didn't stop it", stillThere)
            assertTrue("Home didn't load the game's screenshot for its background", thumb)
        } finally {
            Root.su = "su"
        }
    }

    /** Lumen keeps a copy of its data on shared storage; wiping Lumen (as a reinstall does) brings it back. */
    @Test
    fun lumenDataComesBackAfterAReinstall() {
        assumeTrue("no stand-in su on this emulator", File(su).exists())
        Root.su = su
        val file = "/sdcard/Lumen/lumen-data.json"
        val key = "game:/sdcard/ROMs/gba/Keep Me.gba"
        try {
            sh("rm -f $file")
            val sp = ctx.getSharedPreferences("lumen", 0)
            sp.edit().clear().putBoolean("flag_data_checked", true).putBoolean("intro", false).putBoolean("sounds", false).putBoolean("welcomed", true)
                .putStringSet("favorites", setOf(key)).putString("lists", "{\"Couch co-op\":\"$key\"}").commit()
            val act = inst.startActivitySync(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
            Thread.sleep(2500)
            // Leaving Lumen writes the copy.
            sh("am start -a android.settings.SETTINGS")
            var written = ""
            var w = 0
            while (!written.contains("Couch co-op") && w++ < 20) { Thread.sleep(500); written = sh("cat $file") }
            log("data file: ${written.length} chars, has the list: ${written.contains("Couch co-op")}")
            assertTrue("Lumen didn't write its data file", written.contains("Couch co-op"))
            // A reinstall: Lumen's own data is gone.
            inst.runOnMainSync { act.finish() }
            Thread.sleep(1500)
            sp.edit().clear().putBoolean("intro", false).putBoolean("sounds", false).putBoolean("welcomed", true).commit()
            val again = inst.startActivitySync(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
            var waited = 0
            while (again.nav.lists.isEmpty() && waited++ < 60) Thread.sleep(250)
            log("restored: lists=${again.nav.lists.keys} favorites=${again.nav.favorites} toast=${again.nav.toast}")
            shot("45-rooted-welcome-back")
            assertEquals(setOf("Couch co-op"), again.nav.lists.keys)
            assertEquals(setOf(key), again.nav.favorites)
        } finally {
            sh("rm -f $file")
            Root.su = "su"
        }
    }

    /** A core that won't load (mGBA replaced with junk): Lumen must try safe settings, then switch cores by itself. */
    @Test
    fun brokenCoreMakesLumenFindAnother() {
        val pkg = "com.retroarch"
        assumeTrue("RetroArch isn't installed", runCatching { ctx.packageManager.getPackageInfo(pkg, 0) }.isSuccess)
        assumeTrue("no stand-in su on this emulator", File(su).exists())
        Root.su = su
        val core = "/data/data/$pkg/cores/mgba_libretro_android.so"
        try {
            assertTrue(Root.available())
            Root.run("cp $core /data/local/tmp/mgba.bak && echo junk > $core")
            val name = "Broken Core Test (World).gba"
            val dir = File(ctx.getExternalFilesDir(null), "rooted").apply { mkdirs() }
            val staged = File(dir, name).apply { writeBytes(gbaRom()) }
            val path = "/sdcard/ROMs/gba/$name"
            sh("sh " + File(dir, "put2.sh").apply { writeText("mkdir -p /sdcard/ROMs/gba\ncp '${staged.absolutePath}' '$path'\n") }.absolutePath)
            ctx.getSharedPreferences("lumen", 0).edit().clear().putBoolean("flag_data_checked", true).putBoolean("intro", false).putBoolean("sounds", false).putBoolean("welcomed", true)
                .putBoolean("flag_backupcores_${java.time.LocalDate.now()}", true).commit()
            val act = inst.startActivitySync(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
            var tries = 0
            while (!act.nav.rootAvailable && tries++ < 40) Thread.sleep(250)
            Thread.sleep(3000)
            val game = Game(path, "gba", "Broken Core Test", "World", name, 0L)
            inst.runOnMainSync { act.launchGame(game) }
            // Lumen works through: mGBA, mGBA with safe settings, then the next core, which it downloads.
            var waited = 0
            var chosen: String? = null
            while (waited < 180) {
                Thread.sleep(2000); waited += 2
                chosen = ctx.getSharedPreferences("lumen", 0).all.entries.firstOrNull { it.key.contains("player") && it.value.toString().contains("gba.") }?.value?.toString()
                    ?: ctx.getSharedPreferences("lumen", 0).all.entries.firstOrNull { it.value.toString().contains("gba.") && !it.value.toString().contains("mgba") }?.value?.toString()
                if ((ctx.getSharedPreferences("lumen", 0).getString("lastReport", "") ?: "").startsWith("Found a working setup")) break
            }
            val report = ctx.getSharedPreferences("lumen", 0).getString("lastReport", "") ?: ""
            log("after ${waited}s: toast=${act.nav.toast} chosen=$chosen top=${foreground()}\nreport:\n${report.take(1500)}")
            File(shots, "rooted-cycling.txt").writeText("after ${waited}s, toast=${act.nav.toast}\n\n$report")
            shot("42-rooted-cycled")
            assertTrue("Lumen didn't find a working core by itself:\n${report.take(1200)}", report.startsWith("Found a working setup"))
            assertTrue("the game isn't running after switching cores (${foreground()})", foreground().contains(pkg))
            assertTrue("it should have tried safe settings first:\n$report", report.contains("safe settings"))
        } finally {
            Root.run("cp /data/local/tmp/mgba.bak $core; u=\$(stat -c %u /data/data/$pkg); chown \$u:\$u $core; chmod 644 $core")
            Root.su = "su"
        }
    }
}
