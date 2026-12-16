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

    private fun sh(cmd: String) {
        inst.uiAutomation.executeShellCommand(cmd).use { pfd -> android.os.ParcelFileDescriptor.AutoCloseInputStream(pfd).readBytes() }
    }

    /** ROM files with real set names (empty: only the names matter for finding them and their box art). */
    private fun makeRoms() {
        val roms = mapOf(
            "snes" to listOf("Super Mario World (USA).sfc", "Legend of Zelda, The - A Link to the Past (USA).sfc", "Super Metroid (Japan, USA) (En,Ja).sfc"),
            "gba" to listOf("Metroid Fusion (USA).gba", "Advance Wars (USA).gba"),
            "psx" to listOf("Spyro the Dragon (USA).bin"),
            "megadrive" to listOf("Sonic The Hedgehog (USA, Europe).md"),
        )
        // The shell runner splits on spaces, so the work goes in a script file the shell can read.
        val script = buildString {
            roms.forEach { (dir, files) ->
                append("mkdir -p '/sdcard/Download/EmuDeck-ROMs/Emulation/roms/$dir'\n")
                files.forEach { append("touch '/sdcard/Download/EmuDeck-ROMs/Emulation/roms/$dir/$it'\n") }
            }
            append("printf 'FILE \"Spyro the Dragon (USA).bin\" BINARY\\n' > '/sdcard/Download/EmuDeck-ROMs/Emulation/roms/psx/Spyro the Dragon (USA).cue'\n")
            append("appops set ${ctx.packageName} MANAGE_EXTERNAL_STORAGE allow\n")
        }
        val f = File(ctx.getExternalFilesDir(null), "mkroms.sh").apply { writeText(script) }
        sh("sh ${f.absolutePath}")
        log("rom script ran: " + File("/sdcard/Download/EmuDeck-ROMs/Emulation/roms/snes").let { if (it.canRead()) it.list()?.size.toString() else "not readable yet" })
    }

    @Test
    fun walkThroughEveryScreen() {
        makeRoms()
        ctx.getSharedPreferences("lumen", 0).edit().clear().putBoolean("flag_data_checked", true).putBoolean("intro", false).putBoolean("sounds", false).putBoolean("welcomed", true).commit()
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

        // Games were found with no setup at all.
        var tries = 0
        while (act.nav.games.isEmpty() && tries++ < 40) Thread.sleep(250)
        log("games found: ${act.nav.games.size}: ${act.nav.games.joinToString { it.title + "/" + it.platform }}")
        assertEquals(7, act.nav.games.size)
        // Box art arrives from the libretro thumbnail library in the background.
        var withArt = 0
        tries = 0
        while (tries++ < 60) {
            inst.runOnMainSync { withArt = act.nav.games.count { act.nav.art(it) != null } }
            if (withArt >= 5) break
            Thread.sleep(500)
        }
        log("games with box art: $withArt, last art problem: ${act.library.art.lastError}")
        Thread.sleep(1500)
        inst.runOnMainSync {
            log("popularity: loaded=${io.github.emotionalleaves.lumen.games.Popularity.loaded} ready=${act.nav.popularityReady} " +
                act.nav.games.joinToString { "${it.title}=${io.github.emotionalleaves.lumen.games.Popularity.score(it)}/${act.nav.badgeFor(it)}" })
        }
        assertTrue("the popularity table didn't load on the device", io.github.emotionalleaves.lumen.games.Popularity.loaded)
        // The built-in picture list must open on the device too (packaging once renamed it) and resolve a loose name.
        val pictures = java.util.zip.GZIPInputStream(act.assets.open("art-index.dat")).bufferedReader().useLines { l ->
            l.filter { it.startsWith("Nintendo - Super Nintendo Entertainment System\t") }.map { it.split('\t')[1] }.toList()
        }
        val resolved = io.github.emotionalleaves.lumen.games.ArtStore.bestMatch(pictures, listOf("Super Mario World"))
        log("picture list on device: ${pictures.size} SNES names; 'Super Mario World' -> $resolved")
        assertEquals("Super Mario World (USA)", resolved)
        // "Well-known games you don't have" for SNES: built from both bundled lists, leaving out the games we have.
        inst.runOnMainSync { act.findMissing("snes", "SNES") }
        var missing: Overlay.Missing? = null
        for (i in 0 until 40) { inst.runOnMainSync { missing = act.nav.overlay as? Overlay.Missing }; if (missing != null) break; Thread.sleep(250) }
        log("missing SNES games: ${missing?.games}")
        assertTrue("no well-known SNES games listed", (missing?.games?.size ?: 0) >= 10)
        assertTrue("a game we have was listed as missing", missing!!.games.none { it.first.startsWith("Super Mario World") || it.first.startsWith("The Legend of Zelda - A Link") })
        shot("01b-missing-snes")
        inst.runOnMainSync { act.nav.overlay = null }
        Thread.sleep(400)
        // Series shelf: Super Metroid and Metroid Fusion together, from two systems.
        var seriesCount = 0
        inst.runOnMainSync { act.nav.openLibrary(io.github.emotionalleaves.lumen.ui.LibTab.Series("Metroid")); seriesCount = act.nav.libraryItems().size }
        Thread.sleep(800)
        log("series Metroid: $seriesCount games")
        assertEquals(2, seriesCount)
        shot("01b-series-metroid")
        inst.runOnMainSync { act.nav.screen = io.github.emotionalleaves.lumen.ui.Screen.Home }
        Thread.sleep(600)
        shot("01a-home-games")
        // A note on the focused game shows under its name on Home.
        inst.runOnMainSync { (act.nav.focusedHome() as? io.github.emotionalleaves.lumen.ui.HomeItem.GameTile)?.let { act.nav.notes = mapOf(it.game.key to "Beat the third gym, then go to Lilycove") } }
        Thread.sleep(600)
        shot("01a2-home-note")
        inst.runOnMainSync { act.nav.sleepAt = System.currentTimeMillis() + 23 * 60_000L + 30_000L }
        Thread.sleep(500)
        shot("01a2b-home-sleep-timer")
        inst.runOnMainSync { act.nav.sleepAt = null }
        inst.runOnMainSync { act.nav.notes = emptyMap() }
        // A renamed game: its new name everywhere, and the menu row says what it was.
        var renamed = ""
        inst.runOnMainSync {
            (act.nav.focusedHome() as? io.github.emotionalleaves.lumen.ui.HomeItem.GameTile)?.game?.let { g ->
                act.nav.names = mapOf(g.key to "My Sonic Run")
                val r = act.nav.games.first { it.key == g.key }
                renamed = r.title + " / " + r.fileTitle
                act.nav.overlay = io.github.emotionalleaves.lumen.ui.Overlay.GameMenu(r)
                act.nav.menuIndex = act.nav.gameActions(r).indexOf(io.github.emotionalleaves.lumen.ui.GameAction.Rename)
            }
        }
        Thread.sleep(700)
        log("renamed: $renamed")
        assertTrue(renamed.startsWith("My Sonic Run / "))
        shot("01a2c-game-menu-rename")
        inst.runOnMainSync { act.nav.overlay = null; act.nav.names = emptyMap() }
        // Lists: the panel with a tick on the list the game is in, then a list as a Library tab.
        var listTab = false
        inst.runOnMainSync {
            (act.nav.focusedHome() as? io.github.emotionalleaves.lumen.ui.HomeItem.GameTile)?.game?.let { g ->
                act.nav.lists = mapOf("Couch co-op" to setOf(g.key), "Comfort games" to setOf("game:/nowhere"))
                act.nav.overlay = io.github.emotionalleaves.lumen.ui.Overlay.Lists(g); act.nav.menuIndex = 1
            }
        }
        Thread.sleep(700)
        shot("01a2d-lists-panel")
        inst.runOnMainSync {
            act.nav.overlay = null
            listTab = io.github.emotionalleaves.lumen.ui.LibTab.MyList("Couch co-op") in act.nav.libTabs()
            act.nav.openLibrary(io.github.emotionalleaves.lumen.ui.LibTab.MyList("Couch co-op"))
        }
        Thread.sleep(800)
        log("list tab: $listTab")
        assertTrue(listTab)
        shot("01a2e-list-tab")
        inst.runOnMainSync { act.nav.lists = emptyMap(); act.nav.screen = io.github.emotionalleaves.lumen.ui.Screen.Home }
        Thread.sleep(400)
        Thread.sleep(300)
        // Profile with a finished game and a three-day streak: the stat row must fit five tiles.
        inst.runOnMainSync {
            act.nav.finished = setOf(act.nav.games.first().key); act.nav.finishedAt = mapOf(act.nav.games.first().key to System.currentTimeMillis())
            act.nav.playDays = (0L..2L).map { java.time.LocalDate.now().minusDays(it) }.toSet()
            val today = java.time.LocalDate.now(); val k = act.nav.games.first().key
            act.nav.playLog = mapOf("$today|$k" to 2 * 3600_000L, "${today.minusDays(2)}|game:/x" to 3600_000L + 20 * 60_000L, "${today.minusDays(9)}|$k" to 3600_000L)
            // Time on two systems, for the line of time by system.
            val gs = act.nav.games.distinctBy { it.platform }.take(2)
            act.nav.playTime = act.nav.playTime + gs.mapIndexed { i, g -> g.key to (5 - i * 3) * 3600_000L }
            act.nav.screen = io.github.emotionalleaves.lumen.ui.Screen.Profile
        }
        Thread.sleep(800)
        shot("01a3-profile-streak")
        inst.runOnMainSync { act.nav.profileIndex = 1; act.nav.overlay = io.github.emotionalleaves.lumen.ui.Overlay.Milestones(act.nav.milestones()) }
        Thread.sleep(600)
        shot("01a3b-milestones")
        inst.runOnMainSync {
            val month = java.time.YearMonth.now()
            act.nav.playMonths = act.nav.games.take(3).mapIndexed { i, g -> "$month|${g.key}" to (6 - i * 2) * 3600_000L }.toMap()
            act.nav.profileIndex = 2; act.nav.overlay = io.github.emotionalleaves.lumen.ui.Overlay.Year(act.nav.yearRecap())
        }
        Thread.sleep(600)
        shot("01a3c-your-year")
        inst.runOnMainSync { act.nav.overlay = null; act.nav.profileIndex = 0 }
        inst.runOnMainSync { act.nav.finished = emptySet(); act.nav.playDays = emptySet(); act.nav.playLog = emptyMap(); act.nav.screen = io.github.emotionalleaves.lumen.ui.Screen.Home }
        Thread.sleep(500)
        key(KeyEvent.KEYCODE_BUTTON_X)
        assertTrue(act.nav.overlay is Overlay.GameMenu)
        shot("01c-game-options")
        // Walk to the bottom of the game menu: it must scroll so the focused row stays visible.
        repeat(15) { key(KeyEvent.KEYCODE_DPAD_DOWN) }
        Thread.sleep(500)
        var at = -1; var count = 0
        inst.runOnMainSync { (act.nav.overlay as? Overlay.GameMenu)?.let { at = act.nav.menuIndex; count = act.nav.gameActions(it.game).size } }
        log("game menu: focus $at of $count rows")
        assertEquals(count - 1, at)
        shot("01c2-game-options-bottom")
        // Game info with every row shown (note, finished, series…): it must fit or scroll.
        var menuBefore: Overlay? = null
        inst.runOnMainSync {
            menuBefore = act.nav.overlay
            val g = act.nav.games.first { it.title.contains("Metroid") }
            act.nav.notes = mapOf(g.key to "Find the speed booster"); act.nav.finished = setOf(g.key)
            act.nav.overlay = Overlay.GameInfo(g); act.nav.panelLine = 0
        }
        Thread.sleep(700)
        shot("01c3-game-info")
        key(KeyEvent.KEYCODE_DPAD_DOWN, 4)
        Thread.sleep(500)
        shot("01c4-game-info-scrolled")
        inst.runOnMainSync { act.nav.notes = emptyMap(); act.nav.finished = emptySet(); act.nav.overlay = menuBefore }
        Thread.sleep(400)
        key(KeyEvent.KEYCODE_BUTTON_B)
        key(KeyEvent.KEYCODE_BUTTON_A)
        log("launch with no emulator says: ${act.nav.toast}")
        shot("01d-no-emulator")
        inst.runOnMainSync { act.nav.goHome() }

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
        assertTrue(act.nav.overlay is Overlay.AppMenu || act.nav.overlay is Overlay.GameMenu)
        shot("05-app-options")
        key(KeyEvent.KEYCODE_BUTTON_B)

        key(KeyEvent.KEYCODE_BUTTON_START)
        assertEquals(Overlay.Quick, act.nav.overlay)
        shot("06-quick-menu")
        inst.runOnMainSync { act.nav.sleepAt = System.currentTimeMillis() + 42 * 60_000L + 20_000L }
        Thread.sleep(500)
        shot("06b-quick-menu-sleep-timer")
        inst.runOnMainSync { act.nav.sleepAt = null }
        Thread.sleep(300)
        key(KeyEvent.KEYCODE_BUTTON_A)
        shot("07-power")
        inst.runOnMainSync { act.nav.sleepAt = System.currentTimeMillis() + 30 * 60_000L + 20_000L; act.nav.powerIndex = io.github.emotionalleaves.lumen.ui.PowerAction.entries.size }
        Thread.sleep(500)
        shot("07b-power-sleep-timer")
        inst.runOnMainSync { act.nav.sleepAt = null; act.nav.powerIndex = 0 }
        key(KeyEvent.KEYCODE_BUTTON_B)
        key(KeyEvent.KEYCODE_DPAD_RIGHT, 2)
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
        assertEquals(Screen.Cleanup, act.nav.screen)
        Thread.sleep(2500)
        log("cleanup lists ${act.nav.cleanupItems.size} apps: ${act.nav.cleanupItems.take(6).joinToString { it.label }}")
        key(KeyEvent.KEYCODE_DPAD_DOWN)
        shot("11a-cleanup")
        key(KeyEvent.KEYCODE_BUTTON_A)
        shot("11b-cleanup-confirm")
        key(KeyEvent.KEYCODE_BUTTON_B)
        key(KeyEvent.KEYCODE_BUTTON_B)

        key(KeyEvent.KEYCODE_BUTTON_START)
        key(KeyEvent.KEYCODE_DPAD_RIGHT, 6)
        key(KeyEvent.KEYCODE_BUTTON_A)
        assertEquals(Screen.Settings, act.nav.screen)
        shot("11-settings")
        key(KeyEvent.KEYCODE_DPAD_RIGHT)
        shot("11d-settings-games")
        key(KeyEvent.KEYCODE_BUTTON_B)
        key(KeyEvent.KEYCODE_DPAD_DOWN, 6)
        shot("11c-settings-middle")
        key(KeyEvent.KEYCODE_DPAD_DOWN)
        shot("11e-settings-storage")
        var spaceRows = 0
        inst.runOnMainSync { spaceRows = act.nav.gameSpace.size; if (spaceRows > 0) act.nav.overlay = io.github.emotionalleaves.lumen.ui.Overlay.Space(act.nav.gameSpace) }
        Thread.sleep(600)
        log("space by system: $spaceRows systems")
        if (spaceRows > 0) shot("11f-space-by-system")
        inst.runOnMainSync { act.nav.overlay = null }
        Thread.sleep(300)
        key(KeyEvent.KEYCODE_DPAD_DOWN, 7)
        shot("12-settings-end")
        key(KeyEvent.KEYCODE_BUTTON_B)

        key(KeyEvent.KEYCODE_BUTTON_START)
        key(KeyEvent.KEYCODE_DPAD_RIGHT, 13)
        key(KeyEvent.KEYCODE_BUTTON_A)
        assertEquals(Screen.ControllerTest, act.nav.screen)
        key(KeyEvent.KEYCODE_BUTTON_Y)
        key(KeyEvent.KEYCODE_DPAD_LEFT)
        key(KeyEvent.KEYCODE_BUTTON_L1)
        shot("13-controller-test")
        key(KeyEvent.KEYCODE_BACK)
        assertEquals(Screen.Home, act.nav.screen)

        // Lumen's own apps: Quick menu → Lumen apps → Device monitor.
        inst.runOnMainSync { act.nav.goHome() }
        key(KeyEvent.KEYCODE_BUTTON_START)
        key(KeyEvent.KEYCODE_DPAD_RIGHT, 7)
        key(KeyEvent.KEYCODE_BUTTON_A)
        assertEquals(Screen.Library, act.nav.screen)
        shot("18-lumen-apps")
        key(KeyEvent.KEYCODE_BUTTON_A)
        assertEquals(Screen.Monitor, act.nav.screen)
        Thread.sleep(3500)
        log("monitor: ${act.nav.vitals.lastOrNull()}")
        shot("19-device-monitor")
        key(KeyEvent.KEYCODE_BUTTON_B)

        // The game hub under Play, then the top bar's Search and Profile.
        inst.runOnMainSync { act.nav.goHome() }
        key(KeyEvent.KEYCODE_DPAD_DOWN, 2)
        shot("14-game-hub")
        inst.runOnMainSync { act.nav.goHome() }
        key(KeyEvent.KEYCODE_DPAD_UP)
        shot("15-top-bar")
        key(KeyEvent.KEYCODE_BUTTON_A)
        assertEquals(Screen.Search, act.nav.screen)
        key(KeyEvent.KEYCODE_DPAD_DOWN, 2)
        key(KeyEvent.KEYCODE_DPAD_RIGHT, 6)
        key(KeyEvent.KEYCODE_BUTTON_A)
        shot("16-search")
        // A query that matches a game, a setting and an action, to see mixed results.
        inst.runOnMainSync { act.nav.keyboard.reset("s") }
        shot("16b-search-mixed")
        // Walk down the results: the list must follow the focus.
        var resultCount = 0
        inst.runOnMainSync { act.nav.searchInResults = true; act.nav.searchIndex = 0; resultCount = act.nav.searchResults().size }
        repeat(minOf(resultCount - 1, 12)) { inst.sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_DOWN); Thread.sleep(120) }
        Thread.sleep(700)
        log("search: $resultCount results, focus at ${act.nav.searchIndex}")
        shot("16c-search-scrolled")
        // Your own list as a search result.
        var listHit = false
        inst.runOnMainSync {
            act.nav.lists = mapOf("Couch co-op" to act.nav.games.take(2).map { it.key }.toSet())
            act.nav.searchInResults = false; act.nav.keyboard.reset("couch")
            listHit = act.nav.searchResults().firstOrNull() is io.github.emotionalleaves.lumen.ui.SearchHit.MyList
        }
        Thread.sleep(600)
        log("search list hit: $listHit")
        assertTrue(listHit)
        shot("16d-search-list")
        inst.runOnMainSync { act.nav.lists = emptyMap(); act.nav.keyboard.reset("s") }
        inst.runOnMainSync { act.nav.searchInResults = false } // back on the keyboard, where Back leaves Search
        key(KeyEvent.KEYCODE_BACK)
        key(KeyEvent.KEYCODE_DPAD_UP)
        key(KeyEvent.KEYCODE_DPAD_RIGHT, 2)
        key(KeyEvent.KEYCODE_BUTTON_A)
        assertEquals(Screen.Profile, act.nav.screen)
        // A sample week of play, so the week chart has something to show.
        inst.runOnMainSync {
            val today = java.time.LocalDate.now()
            val g = act.nav.games
            act.nav.playLog = buildMap {
                listOf(0 to 95, 1 to 40, 2 to 0, 3 to 120, 4 to 25, 5 to 60, 6 to 15).forEach { (back, min) ->
                    if (min > 0 && g.isNotEmpty()) put("${today.minusDays(back.toLong())}|${g[back % g.size].key}", min * 60_000L)
                }
            }
        }
        shot("17-profile")
        key(KeyEvent.KEYCODE_BACK)

        // The in-game menu, as it appears over a RetroArch game.
        NowPlaying.set(ctx, "Super Metroid", "com.retroarch.aarch64", true)
        val menu = inst.startActivitySync(Intent(ctx, GameMenuActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        Thread.sleep(1200)
        shot("20-in-game-menu")
        // The list is taller than the screen: moving down must scroll the focused row into view.
        repeat(20) { inst.sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_DOWN); Thread.sleep(120) }
        Thread.sleep(600)
        shot("20b-in-game-menu-bottom")
        inst.sendKeyDownUpSync(KeyEvent.KEYCODE_BUTTON_A) // the last row: Button shortcuts
        Thread.sleep(700)
        shot("20b2-in-game-shortcuts")
        key(KeyEvent.KEYCODE_BACK)
        Thread.sleep(600)
        assertTrue(menu.isFinishing || menu.isDestroyed)
        // A nearly flat battery: the menu warns in amber to save soon, and Home's reading turns amber too.
        sh("dumpsys battery unplug"); sh("dumpsys battery set status 3"); sh("dumpsys battery set level 9")
        Thread.sleep(7000) // let Android's own "battery saver?" pop-up slide away first
        sh("cmd statusbar collapse")
        val lowMenu = inst.startActivitySync(Intent(ctx, GameMenuActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        Thread.sleep(1200)
        shot("20c-in-game-menu-low-battery")
        key(KeyEvent.KEYCODE_BACK)
        Thread.sleep(600)
        assertTrue(lowMenu.isFinishing || lowMenu.isDestroyed)
        sh("dumpsys battery reset")
        Thread.sleep(500)
        NowPlaying.clear(ctx)

        // Game files: space per system, measured from the test games.
        inst.runOnMainSync { act.nav.openTool(io.github.emotionalleaves.lumen.ui.Tool.Files) }
        Thread.sleep(1500)
        var cov: Map<String, Pair<Int, Int>> = emptyMap()
        for (i in 0 until 40) { inst.runOnMainSync { cov = act.nav.coverage }; if (cov.isNotEmpty()) break; Thread.sleep(250) }
        log("collection coverage: $cov")
        assertTrue("no collection count for SNES", (cov["snes"]?.first ?: 0) >= 1)
        Thread.sleep(300)
        shot("21-game-files")
        // The remaining screens, for the layout check.
        for ((name, open) in listOf<Pair<String, () -> Unit>>(
            // (Wi-Fi and Bluetooth open Android's own settings without root, which would cover everything after.)
            "24-bios" to { act.nav.openTool(io.github.emotionalleaves.lumen.ui.Tool.Bios) },
            "25-backup" to { act.nav.openTool(io.github.emotionalleaves.lumen.ui.Tool.Backup) },
        )) {
            inst.runOnMainSync { open() }
            Thread.sleep(1500)
            shot(name)
        }
        inst.runOnMainSync { act.nav.openScreen(Screen.Home); act.nav.launchFailed(act.nav.games.firstOrNull { it.platform == "psx" } ?: act.nav.games.first(), "RetroArch", "Some systems also need BIOS files in RetroArch's system folder (PlayStation, Sega CD, PC Engine CD).\n\nWhat it said: Failed to load content") }
        Thread.sleep(800)
        shot("26-launch-failed")
        inst.runOnMainSync { act.nav.overlay = io.github.emotionalleaves.lumen.ui.Overlay.EmuButtons(act.nav.emulatorButtonRows()); act.nav.panelLine = 0 }
        Thread.sleep(700)
        log("emulator buttons: ${act.nav.emulatorButtonRows()}")
        shot("26b-emulator-buttons")
        inst.runOnMainSync { act.nav.overlay = null; act.nav.launchFailed(act.nav.games.firstOrNull { it.platform == "psx" } ?: act.nav.games.first(), "RetroArch", "Some systems also need BIOS files in RetroArch's system folder.") }
        Thread.sleep(500)
        // "Check BIOS files" opens the BIOS check on that game's system.
        inst.runOnMainSync { act.nav.menuIndex = act.nav.launchFailedOptions().indexOf("Check BIOS files") }
        key(KeyEvent.KEYCODE_BUTTON_A)
        Thread.sleep(1500)
        var focused: String? = null
        inst.runOnMainSync { focused = act.nav.bios.getOrNull(act.nav.listIndex - 1)?.req?.platform }
        log("bios from failed start: screen=${act.nav.screen} focused=$focused")
        assertEquals(Screen.Bios, act.nav.screen)
        assertEquals("psx", focused)
        shot("27-bios-from-failed-start")
        inst.runOnMainSync { act.nav.overlay = null; act.nav.openTool(io.github.emotionalleaves.lumen.ui.Tool.Files) }
        Thread.sleep(800)
        assertEquals(Screen.Files, act.nav.screen)
        inst.runOnMainSync { act.nav.openScreen(Screen.Home) }
        Thread.sleep(500)

        // The system Back key must never close the launcher.
        key(KeyEvent.KEYCODE_BACK, 3)
        assertTrue(!act.isFinishing)
        log("walkthrough ok")
    }
}
