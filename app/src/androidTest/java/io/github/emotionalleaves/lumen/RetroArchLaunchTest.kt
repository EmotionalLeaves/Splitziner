package io.github.emotionalleaves.lumen

import android.content.Intent
import android.graphics.Bitmap
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.emotionalleaves.lumen.games.Game
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The real thing: RetroArch (installed by CI with the gambatte core) starts a Game Boy game through
 * Lumen's own launch code, twice in a row. Passes only if RetroArch's own log says it loaded the game
 * both times, which is exactly what failed with a black screen on the Retroid.
 */
@RunWith(AndroidJUnit4::class)
class RetroArchLaunchTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val ctx = inst.targetContext
    private val shots = File(ctx.getExternalFilesDir(null), "shots").apply { mkdirs() }

    private fun log(msg: String) = Log.i("LUMEN", "RALAUNCH $msg")
    private fun sh(cmd: String): String =
        inst.uiAutomation.executeShellCommand(cmd).use { pfd -> android.os.ParcelFileDescriptor.AutoCloseInputStream(pfd).readBytes().decodeToString() }

    private fun shot(name: String): Bitmap? {
        val bmp = inst.uiAutomation.takeScreenshot() ?: return null
        File(shots, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return bmp
    }

    /** A 32 KB Game Boy ROM that just loops: header says "ROM only", code jumps to an endless loop. */
    private fun tinyRom(): ByteArray {
        val rom = ByteArray(32 * 1024)
        byteArrayOf(0x00, 0xC3.toByte(), 0x50, 0x01).copyInto(rom, 0x100) // nop; jp $0150
        "LUMENTEST".toByteArray().copyInto(rom, 0x134)
        var sum = 0
        for (a in 0x134..0x14C) sum = sum - rom[a] - 1
        rom[0x14D] = sum.toByte()
        byteArrayOf(0x18, 0xFE.toByte()).copyInto(rom, 0x150) // jr -2
        return rom
    }

    private fun waitForContent(seconds: Int): String {
        var out = ""
        repeat(seconds) {
            Thread.sleep(1000)
            out = sh("logcat -d -s RetroArch:* libretro:*")
            if (Regex("(?i)loading content file|\\[Content\\].*(loaded|Loading)").containsMatchIn(out)) return out
        }
        return out
    }

    private fun foreground(): String = sh("dumpsys activity activities").lines().firstOrNull { it.contains("topResumedActivity") || it.contains("mResumedActivity") }?.trim() ?: ""

    @Test
    fun retroArchStartsAGameBoyGameTwice() {
        val pkg = "com.retroarch"
        val installed = runCatching { ctx.packageManager.getPackageInfo(pkg, 0) }.isSuccess
        log("RetroArch installed: $installed")
        assumeTrue("RetroArch isn't installed on this emulator", installed)

        // The game lives where Lumen looks, with a name like a real set.
        val dir = File(ctx.getExternalFilesDir(null), "ra")
        dir.mkdirs()
        val staged = File(dir, "Lumen Test (World).gb").apply { writeBytes(tinyRom()) }
        val path = "/sdcard/ROMs/gb/Lumen Test (World).gb"
        // The test shell splits on spaces and ignores quotes, so the copy goes through a script file.
        val script = File(dir, "put.sh").apply { writeText("mkdir -p /sdcard/ROMs/gb\ncp '${staged.absolutePath}' '$path'\nappops set ${ctx.packageName} MANAGE_EXTERNAL_STORAGE allow\n") }
        sh("sh ${script.absolutePath}")
        val listing = sh("ls -l /sdcard/ROMs/gb/")
        log("rom in place: $listing")
        assertTrue("the test game wasn't copied: $listing", listing.contains("32768"))

        ctx.getSharedPreferences("lumen", 0).edit().clear().putBoolean("intro", false).putBoolean("sounds", false).putBoolean("welcomed", true).commit()
        val act = inst.startActivitySync(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
        Thread.sleep(4000)
        val game = Game(path, "gb", "Lumen Test", "World", "Lumen Test (World).gb", 0L)

        for (round in 1..2) {
            // With root (the Retroid) Lumen force-closes RetroArch before every game, because a running copy
            // ignores a new game. Apps get no root on this emulator, so the test does that same step itself.
            sh("am force-stop $pkg")
            sh("logcat -c")
            inst.runOnMainSync { act.launchGame(game) }
            val log = waitForContent(40)
            val top = foreground()
            log("round $round: top=$top lastLaunch=${act.nav.lastLaunch} toast=${act.nav.toast}")
            log("round $round RetroArch log:\n" + log.lines().takeLast(40).joinToString("\n"))
            Thread.sleep(3000)
            val bmp = shot("30-retroarch-round$round")
            val px = bmp?.let { b -> (0 until 9).map { i -> b.getPixel(b.width * (1 + i % 3) / 4, b.height * (1 + i / 3) / 4) } } ?: emptyList()
            val bright = px.maxOfOrNull { c -> maxOf(c shr 16 and 255, c shr 8 and 255, c and 255) } ?: -1
            log("round $round screen brightness $bright")
            assertTrue("round $round: RetroArch didn't report loading the game.\n${log.takeLast(1500)}",
                Regex("(?i)loading content file|\\[Content\\].*(loaded|Loading)").containsMatchIn(log))
            assertTrue("round $round: RetroArch isn't on screen ($top)", top.contains(pkg))
            assertTrue("round $round: the screen is black", bright > 30)
            // Back to Lumen, as when you leave a game, then start it again.
            // Lumen is a single-instance home screen, so just bring it back (no new window to wait for).
            ctx.startActivity(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
            Thread.sleep(3500)
            log("round $round back in Lumen: " + foreground())
        }
    }

    // ---- Tiny homemade ROMs: just enough header for each core to accept them, then an endless loop. ----

    private fun gbaRom(): ByteArray = ByteArray(4096).also { r ->
        byteArrayOf(0xFE.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xEA.toByte()).copyInto(r, 0) // b .
        "LUMENTEST".toByteArray().copyInto(r, 0xA0)
        r[0xB2] = 0x96.toByte()
        var c = 0; for (a in 0xA0..0xBC) c -= r[a]; r[0xBD] = (c - 0x19).toByte()
    }

    private fun nesRom(): ByteArray = ByteArray(16 + 16384).also { r ->
        byteArrayOf(0x4E, 0x45, 0x53, 0x1A, 1, 0).copyInto(r, 0) // "NES", 1 x 16 KB code, CHR RAM, mapper 0
        byteArrayOf(0x4C, 0x00, 0xC0.toByte()).copyInto(r, 16) // JMP $C000
        for (v in 0..2) byteArrayOf(0x00, 0xC0.toByte()).copyInto(r, 16 + 0x3FFA + v * 2) // NMI, RESET, IRQ -> $C000
    }

    private fun snesRom(): ByteArray = ByteArray(32768).also { r ->
        // Colour 0 = red, screen on at full brightness, then loop: STZ $2121; LDA #$1F; STA $2122; STZ $2122; LDA #$0F; STA $2100; BRA -2
        byteArrayOf(0x9C.toByte(), 0x21, 0x21, 0xA9.toByte(), 0x1F, 0x8D.toByte(), 0x22, 0x21, 0x9C.toByte(), 0x22, 0x21,
            0xA9.toByte(), 0x0F, 0x8D.toByte(), 0x00, 0x21, 0x80.toByte(), 0xFE.toByte()).copyInto(r, 0)
        "LUMEN TEST           ".toByteArray().copyInto(r, 0x7FC0)
        r[0x7FD5] = 0x20; r[0x7FD6] = 0; r[0x7FD7] = 0x05; r[0x7FD8] = 0; r[0x7FD9] = 1; r[0x7FDA] = 0x33
        byteArrayOf(0x00, 0x80.toByte()).copyInto(r, 0x7FFC) // reset vector
        r[0x7FDC] = 0xFF.toByte(); r[0x7FDD] = 0xFF.toByte(); r[0x7FDE] = 0; r[0x7FDF] = 0
        val sum = r.sumOf { it.toInt() and 0xFF } and 0xFFFF
        r[0x7FDE] = sum.toByte(); r[0x7FDF] = (sum shr 8).toByte()
        r[0x7FDC] = sum.inv().toByte(); r[0x7FDD] = (sum.inv() shr 8).toByte()
    }

    private fun genesisRom(): ByteArray = ByteArray(8192).also { r ->
        byteArrayOf(0x00, 0xFF.toByte(), 0xFE.toByte(), 0x00, 0x00, 0x00, 0x02, 0x00).copyInto(r, 0) // SP, PC = $200
        "SEGA MEGA DRIVE LUMEN TEST".toByteArray().copyInto(r, 0x100)
        // Backdrop colour 0 = red, display on, then loop.
        val code = intArrayOf(
            0x23FC, 0xC000, 0x0000, 0x00C0, 0x0004, // move.l #$C0000000,($C00004)  CRAM write, colour 0
            0x33FC, 0x000E, 0x00C0, 0x0000,         // move.w #$000E,($C00000)      red
            0x33FC, 0x8700, 0x00C0, 0x0004,         // move.w #$8700,($C00004)      backdrop = colour 0
            0x33FC, 0x8144, 0x00C0, 0x0004,         // move.w #$8144,($C00004)      display on
            0x60FE,                                  // bra.s *
        )
        code.forEachIndexed { i, w -> r[0x200 + i * 2] = (w shr 8).toByte(); r[0x201 + i * 2] = w.toByte() }
    }

    /** Every system's first-choice core (the one Lumen ships) starts a game through Lumen. */
    @Test
    fun everyCoreLumenShipsStartsAGame() {
        val pkg = "com.retroarch"
        assumeTrue("RetroArch isn't installed on this emulator", runCatching { ctx.packageManager.getPackageInfo(pkg, 0) }.isSuccess)
        val systems = listOf(
            Triple("gba", "Lumen Test (World).gba", gbaRom()),
            Triple("nes", "Lumen Test (World).nes", nesRom()),
            Triple("snes", "Lumen Test (World).sfc", snesRom()),
            Triple("genesis", "Lumen Test (World).md", genesisRom()),
        )
        val dir = File(ctx.getExternalFilesDir(null), "ra").apply { mkdirs() }
        val script = StringBuilder("appops set ${ctx.packageName} MANAGE_EXTERNAL_STORAGE allow\n")
        systems.forEach { (sys, name, rom) ->
            val f = File(dir, name).apply { writeBytes(rom) }
            script.append("mkdir -p /sdcard/ROMs/$sys\ncp '${f.absolutePath}' '/sdcard/ROMs/$sys/$name'\n")
        }
        sh("sh " + File(dir, "put-all.sh").apply { writeText(script.toString()) }.absolutePath)
        ctx.getSharedPreferences("lumen", 0).edit().clear().putBoolean("intro", false).putBoolean("sounds", false).putBoolean("welcomed", true).commit()
        val act = inst.startActivitySync(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
        Thread.sleep(3000)
        val failures = mutableListOf<String>()
        for ((sys, name, _) in systems) {
            sh("am force-stop $pkg") // what Lumen does itself with root
            sh("logcat -c")
            val game = Game("/sdcard/ROMs/$sys/$name", sys, "Lumen Test", "World", name, 0L)
            inst.runOnMainSync { act.launchGame(game) }
            var log = ""
            for (i in 0 until 30) {
                Thread.sleep(1000)
                log = sh("logcat -d -s RetroArch:*")
                if (Regex("(?i)\\[Video\\].*(size|Found display)|Could not read|Failed to load|dlopen failed").containsMatchIn(log)) break
            }
            Thread.sleep(2000)
            log = sh("logcat -d -s RetroArch:*")
            shot("33-retroarch-$sys")
            val core = Regex("Loading dynamic libretro core from: \"([^\"]+)\"").find(log)?.groupValues?.get(1)?.substringAfterLast('/')
            val ok = log.contains("Loading content file") && !Regex("(?i)Could not read|Failed to load|dlopen failed").containsMatchIn(log) &&
                Regex("(?i)\\[Video\\]").containsMatchIn(log)
            log("$sys via $core: ${if (ok) "game running" else "FAILED"}")
            if (!ok) failures += "$sys ($core):\n" + log.lines().filter { it.contains("Content") || it.contains("Core") || it.contains("ERROR") }.takeLast(8).joinToString("\n")
            ctx.startActivity(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
            Thread.sleep(2500)
        }
        assertTrue("These systems didn't start:\n" + failures.joinToString("\n\n"), failures.isEmpty())
    }

    /** The in-game menu's Save state and Load state really reach RetroArch while a game runs. */
    @Test
    fun inGameMenuSavesAndLoadsAState() {
        val pkg = "com.retroarch"
        assumeTrue("RetroArch isn't installed on this emulator", runCatching { ctx.packageManager.getPackageInfo(pkg, 0) }.isSuccess)
        val dir = File(ctx.getExternalFilesDir(null), "ra").apply { mkdirs() }
        val staged = File(dir, "Lumen Test (World).gb").apply { writeBytes(tinyRom()) }
        val path = "/sdcard/ROMs/gb/Lumen Test (World).gb"
        sh("sh " + File(dir, "put-gb.sh").apply { writeText("mkdir -p /sdcard/ROMs/gb\ncp '${staged.absolutePath}' '$path'\n") }.absolutePath)
        ctx.getSharedPreferences("lumen", 0).edit().clear().putBoolean("intro", false).putBoolean("sounds", false).putBoolean("welcomed", true).commit()
        val act = inst.startActivitySync(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
        Thread.sleep(3000)
        sh("am force-stop $pkg")
        sh("logcat -c")
        inst.runOnMainSync { act.launchGame(Game(path, "gb", "Lumen Test", "World", "Lumen Test (World).gb", 0L)) }
        assertTrue("the game didn't start", Regex("(?i)loading content file").containsMatchIn(waitForContent(30)))
        Thread.sleep(3000)

        // The menu opens over the game; its RetroArch actions are RetroArch's own hotkeys, which Lumen presses
        // with root. Apps get no root here, so the test presses exactly the keys Lumen would, from the shell.
        fun act(cmd: String, expect: Regex): String {
            sh("logcat -c")
            ctx.startActivity(Intent(ctx, GameMenuActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            Thread.sleep(2000)
            shot("34-in-game-menu-$cmd")
            inst.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BUTTON_B) // close the menu, back to the game
            Thread.sleep(1200)
            sh("input keyevent ${RetroArchKeys.FOR_COMMAND.getValue(cmd)}")
            var out = ""
            for (i in 0 until 8) { Thread.sleep(1000); out = sh("logcat -d -s RetroArch:*"); if (expect.containsMatchIn(out)) break }
            log("$cmd: " + out.lines().filter { it.contains("tate") }.takeLast(4).joinToString(" | "))
            return out
        }
        val saveRe = Regex("(?i)sav(ed|ing) state|state.*(saved|slot)")
        val saved = act("SAVE_STATE", saveRe)
        assertTrue("Save state didn't reach RetroArch:\n${saved.takeLast(1200)}", saveRe.containsMatchIn(saved))
        val loadRe = Regex("(?i)load(ed|ing) state")
        val loaded = act("LOAD_STATE", loadRe)
        assertTrue("Load state didn't reach RetroArch:\n${loaded.takeLast(1200)}", loadRe.containsMatchIn(loaded))
    }
}
