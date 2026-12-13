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
            if (round > 1) sh("am force-stop $pkg")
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
}
