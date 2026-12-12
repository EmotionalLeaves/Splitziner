package io.github.emotionalleaves.lumen

import android.content.Intent
import android.graphics.Bitmap
import android.util.Log
import android.view.KeyEvent
import androidx.compose.ui.graphics.asImageBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.emotionalleaves.lumen.data.EsGame
import io.github.emotionalleaves.lumen.data.Kind
import io.github.emotionalleaves.lumen.ui.Overlay
import io.github.emotionalleaves.lumen.ui.Screen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Drives Lumen on an emulator with the same key codes a handheld's controller sends, and saves a
 * screenshot of every screen for review. The emulator has no emulators installed, so after checking
 * the real app list it relabels a few real apps as ES-DE and emulators to show a realistic Home.
 */
@RunWith(AndroidJUnit4::class)
class ScreensTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val ctx = inst.targetContext
    private val shots = File(ctx.getExternalFilesDir(null), "shots").apply { mkdirs() }
    private lateinit var act: MainActivity

    private fun log(msg: String) = Log.i("LUMEN", "SMOKE $msg")
    private fun key(code: Int, times: Int = 1) = repeat(times) { inst.sendKeyDownUpSync(code); Thread.sleep(250) }
    private fun shot(name: String) {
        Thread.sleep(900)
        inst.waitForIdleSync()
        val bmp: Bitmap = inst.uiAutomation.takeScreenshot() ?: return
        File(shots, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        log("shot $name ${bmp.width}x${bmp.height}")
    }

    private fun cover(title: String, color: Int): androidx.compose.ui.graphics.ImageBitmap {
        val b = Bitmap.createBitmap(300, 420, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(b)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        p.shader = android.graphics.LinearGradient(0f, 0f, 300f, 420f, color, 0xFF0A0A14.toInt(), android.graphics.Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, 300f, 420f, p)
        p.shader = null; p.color = 0xFFFFFFFF.toInt(); p.textSize = 34f; p.isFakeBoldText = true
        c.drawText(title, 24f, 380f, p)
        return b.asImageBitmap()
    }

    @Test
    fun walkThroughEveryScreen() {
        ctx.getSharedPreferences("lumen", 0).edit().clear().putBoolean("intro", false).putBoolean("sounds", false).putBoolean("welcomed", true).commit()
        act = inst.startActivitySync(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
        Thread.sleep(4000)
        val real = act.nav.apps
        log("real apps found: ${real.size}: ${real.take(8).joinToString { it.label }}")
        assertTrue("the launcher should find installed apps", real.isNotEmpty())

        // Dress a few real apps up as a typical emulation setup so the screenshots show a full row.
        val names = listOf("ES-DE" to Kind.Frontend, "RetroArch" to Kind.Emulator, "Dolphin" to Kind.Emulator, "NetherSX2" to Kind.Emulator,
            "Azahar" to Kind.Emulator, "PPSSPP" to Kind.Emulator, "Minecraft" to Kind.Game, "YouTube" to Kind.Media, "Spotify" to Kind.Media)
        inst.runOnMainSync {
            val demo = real.mapIndexed { i, a -> names.getOrNull(i)?.let { (n, k) -> a.copy(label = n, kind = k) } ?: a }
            act.nav.apps = demo
            act.nav.isDefaultHome = true // the emulator's own launcher stays the home app during the test
        }
        shot("01-home")

        // ES-DE focused with recently played games: stand-in covers drawn here, since the emulator has no ES-DE.
        inst.runOnMainSync {
            act.nav.apps = act.nav.apps.mapIndexed { i, a -> if (i == 0) a.copy(pkg = "org.es_de.frontend") else a }
            act.nav.esRecent = listOf("Sky Racer" to 0xFF2D6CDF, "Moon Keep" to 0xFF8E3BD6, "Tide Hunter" to 0xFF1FA67A, "Ember Road" to 0xFFD9632B)
                .mapIndexed { i, (n, c) -> EsGame("gc", n, "./$n.iso", System.currentTimeMillis() - (i + 1) * 3_600_000L, 3, cover(n, c.toInt())) }
        }
        shot("01b-home-esde")
        inst.runOnMainSync { act.nav.esRecent = emptyList() }

        key(KeyEvent.KEYCODE_DPAD_RIGHT, 2)
        shot("02-home-moved")
        key(KeyEvent.KEYCODE_DPAD_DOWN)
        shot("03-play-button")
        key(KeyEvent.KEYCODE_DPAD_UP)

        key(KeyEvent.KEYCODE_BUTTON_R1)
        shot("04-media-tab")
        key(KeyEvent.KEYCODE_BUTTON_L1)

        key(KeyEvent.KEYCODE_BUTTON_X)
        assertTrue(act.nav.overlay is Overlay.AppMenu)
        shot("05-app-options")
        key(KeyEvent.KEYCODE_BUTTON_B)

        key(KeyEvent.KEYCODE_BUTTON_START)
        assertEquals(Overlay.Quick, act.nav.overlay)
        shot("06-quick-menu")
        key(KeyEvent.KEYCODE_BUTTON_A)
        shot("07-power")
        key(KeyEvent.KEYCODE_BUTTON_B)
        key(KeyEvent.KEYCODE_DPAD_RIGHT)
        key(KeyEvent.KEYCODE_BUTTON_A)
        shot("08-performance")
        key(KeyEvent.KEYCODE_BUTTON_B, 2)

        key(KeyEvent.KEYCODE_DPAD_RIGHT, 20)
        key(KeyEvent.KEYCODE_BUTTON_A)
        assertEquals(Screen.Library, act.nav.screen)
        key(KeyEvent.KEYCODE_DPAD_RIGHT)
        shot("09-library")
        key(KeyEvent.KEYCODE_BUTTON_R1, 2)
        shot("10-library-emulators")
        key(KeyEvent.KEYCODE_BUTTON_B)
        assertEquals(Screen.Home, act.nav.screen)

        key(KeyEvent.KEYCODE_BUTTON_START)
        key(KeyEvent.KEYCODE_DPAD_RIGHT, 3)
        key(KeyEvent.KEYCODE_BUTTON_A)
        assertEquals(Screen.Settings, act.nav.screen)
        key(KeyEvent.KEYCODE_DPAD_DOWN, 4)
        shot("11-settings")
        key(KeyEvent.KEYCODE_DPAD_DOWN, 8)
        shot("12-settings-end")
        key(KeyEvent.KEYCODE_BUTTON_B)

        key(KeyEvent.KEYCODE_BUTTON_START)
        key(KeyEvent.KEYCODE_DPAD_RIGHT, 6)
        key(KeyEvent.KEYCODE_BUTTON_A)
        assertEquals(Screen.ControllerTest, act.nav.screen)
        key(KeyEvent.KEYCODE_BUTTON_Y)
        key(KeyEvent.KEYCODE_DPAD_LEFT)
        key(KeyEvent.KEYCODE_BUTTON_L1)
        shot("13-controller-test")
        key(KeyEvent.KEYCODE_BACK)
        assertEquals(Screen.Home, act.nav.screen)

        // The system Back key must never close the launcher.
        key(KeyEvent.KEYCODE_BACK, 3)
        assertTrue(!act.isFinishing)
        log("walkthrough ok")
    }
}
