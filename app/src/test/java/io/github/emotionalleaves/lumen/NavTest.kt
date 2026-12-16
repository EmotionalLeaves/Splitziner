package io.github.emotionalleaves.lumen

import io.github.emotionalleaves.lumen.data.AppEntry
import io.github.emotionalleaves.lumen.data.Classifier
import io.github.emotionalleaves.lumen.data.Combo
import io.github.emotionalleaves.lumen.data.Kind
import io.github.emotionalleaves.lumen.data.PerfMode
import io.github.emotionalleaves.lumen.data.Settings
import io.github.emotionalleaves.lumen.data.TintPicker
import io.github.emotionalleaves.lumen.input.Pad
import io.github.emotionalleaves.lumen.input.StickState
import io.github.emotionalleaves.lumen.root.Root
import io.github.emotionalleaves.lumen.ui.Effects
import io.github.emotionalleaves.lumen.ui.HomeItem
import io.github.emotionalleaves.lumen.ui.LibFilter
import io.github.emotionalleaves.lumen.ui.Nav
import io.github.emotionalleaves.lumen.ui.Overlay
import io.github.emotionalleaves.lumen.ui.LibTab
import io.github.emotionalleaves.lumen.ui.GameAction
import io.github.emotionalleaves.lumen.ui.PowerAction
import io.github.emotionalleaves.lumen.ui.QuickCard
import io.github.emotionalleaves.lumen.ui.Screen
import io.github.emotionalleaves.lumen.ui.SettingRow
import io.github.emotionalleaves.lumen.ui.Sfx
import io.github.emotionalleaves.lumen.ui.Tab
import io.github.emotionalleaves.lumen.ui.Zone
import io.github.emotionalleaves.lumen.update.UpdateInfo
import io.github.emotionalleaves.lumen.update.Updater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FakeFx : Effects {
    val launched = mutableListOf<String>()
    val powered = mutableListOf<PowerAction>()
    val perfNow = mutableListOf<PerfMode>()
    var settings: Settings? = null
    var homeSettings = 0
    override fun sound(s: Sfx) {}
    override fun launch(app: AppEntry) { launched += app.pkg }
    override fun power(a: PowerAction) { powered += a }
    override fun applyPerfNow(mode: PerfMode) { perfNow += mode }
    override fun openAppInfo(app: AppEntry) {}
    override fun openAndroidSettings() {}
    override fun openWifi() {}
    override fun openHomeSettings() { homeSettings++ }
    override fun openAllFilesAccess() {}
    val gamesLaunched = mutableListOf<String>()
    val removed = mutableListOf<String>()
    var preferred: Pair<String, String>? = null
    override fun launchGame(game: io.github.emotionalleaves.lumen.games.Game) { gamesLaunched += game.title }
    override fun requestArt(game: io.github.emotionalleaves.lumen.games.Game, snap: Boolean) {}
    override fun setPreferredPlayer(game: io.github.emotionalleaves.lumen.games.Game, playerId: String) { preferred = game.platform to playerId }
    override fun openHandheldSettings() {}
    override fun rescanGames() {}
    override fun loadCleanup() {}
    override fun clearCaches() {}
    override fun removeApp(item: io.github.emotionalleaves.lumen.data.CleanupItem) { removed += item.pkg }
    override fun turnOnApp(item: io.github.emotionalleaves.lumen.data.CleanupItem) {}
    override fun askForRoot() {}
    var volumeSet: Float? = null
    var wifiConnect: Pair<String, String?>? = null
    var resumed = 0
    override fun setVolume(f: Float) { volumeSet = f }
    override fun setBrightness(f: Float) {}
    override fun setAndroidTheme(on: Boolean) {}
    override fun loadWifi() {}
    override fun setWifi(on: Boolean) {}
    override fun connectWifi(n: io.github.emotionalleaves.lumen.data.WifiNetwork, password: String?) { wifiConnect = n.ssid to password }
    override fun loadBluetooth() {}
    override fun setBluetooth(on: Boolean) {}
    override fun openBluetoothPairing() {}
    override fun resumeLast() { resumed++ }
    override fun pickRomFolder() {}
    override fun closeLast() {}
    var gameMenus = 0
    override fun openGameMenu() { gameMenus++ }
    override fun favoritesChanged(keys: Set<String>) {}
    val sorts = mutableListOf<io.github.emotionalleaves.lumen.ui.SortMode>()
    override fun sortChanged(mode: io.github.emotionalleaves.lumen.ui.SortMode) { sorts += mode }
    override fun whatsNew(all: Boolean) = listOf("1.0.0" to "x")
    override fun startMonitor() {}
    override fun loadBios() {}
    override fun loadBackups() {}
    val deleted = mutableListOf<String>()
    override fun loadFileStats() {}
    var reinstalls = 0
    override fun reinstallEmulators() { reinstalls++ }
    override fun openSteam() {}
    override fun usePlayerForSystem(game: io.github.emotionalleaves.lumen.games.Game) {}
    override fun findSaveState(game: io.github.emotionalleaves.lumen.games.Game) {}
    val continued = mutableListOf<String>()
    override fun continueGame(game: io.github.emotionalleaves.lumen.games.Game) { continued += game.title }
    override fun openCloud(pkg: String) {}
    override fun sortLooseGames() {}
    override fun deleteGame(game: io.github.emotionalleaves.lumen.games.Game) { deleted += game.path }
    var savedNotes: Map<String, String>? = null
    val sleepTimers = mutableListOf<Int>()
    override fun sleepTimer(minutes: Int) { sleepTimers += minutes }
    var savedFinished: Set<String>? = null
    override fun finishedChanged(keys: Set<String>) { savedFinished = keys }
    override fun notesChanged(notes: Map<String, String>) { savedNotes = notes }
    var airplane: Boolean? = null
    override fun setAirplane(on: Boolean) { airplane = on }
    var forgotten = mutableListOf<String>()
    override fun forgetRecent(key: String) { forgotten += key }
    var dataSaves = 0
    override fun saveLumenData() { dataSaves++ }
    var savedLists: Map<String, Set<String>>? = null
    override fun listsChanged(lists: Map<String, Set<String>>) { savedLists = lists }
    var savedNames: Map<String, String>? = null
    override fun namesChanged(names: Map<String, String>) { savedNames = names }
    override fun lastLaunchReport() = ""
    var backedUp = 0
    val restored = mutableListOf<String>()
    override fun backupNow() { backedUp++ }
    override fun restoreBackup(path: String) { restored += path }
    override fun deleteBackup(path: String) {}
    var biosSearched = 0
    override fun findBios() { biosSearched++ }
    override fun stopMonitor() {}
    override fun loadCaptures() {}
    val deletedCaptures = mutableListOf<String>()
    override fun deleteCapture(path: String) { deletedCaptures += path }
    val played = mutableListOf<String>()
    override fun playClip(path: String) { played += path }
    override fun capture(path: String) = null
    var setUpFor: String? = "none"
    override fun setUpEmulators(then: io.github.emotionalleaves.lumen.games.Game?) { setUpFor = then?.title }
    override fun installUpdate() {}
    override fun checkUpdates() {}
    override fun settingsChanged(s: Settings) { settings = s }
    override fun pinChanged(app: AppEntry, pinned: Boolean, unpinned: Boolean) {}
    override fun hiddenChanged(keys: Set<String>) {}
    override fun appPerfChanged(app: AppEntry, mode: PerfMode) {}
}

private fun app(pkg: String, label: String, kind: Kind) = AppEntry(pkg, "$pkg.Main", label, kind, null, 0)

class NavTest {
    private lateinit var fx: FakeFx
    private lateinit var nav: Nav
    private val esde = app("org.es_de.frontend", "ES-DE", Kind.Frontend)
    private val dolphin = app("org.dolphinemu.dolphinemu", "Dolphin", Kind.Emulator)
    private val game = app("com.mojang.minecraftpe", "Minecraft", Kind.Game)
    private val yt = app("com.google.android.youtube", "YouTube", Kind.Media)
    private val calc = app("com.android.calculator2", "Calculator", Kind.App)

    @Before fun setup() {
        fx = FakeFx(); nav = Nav(fx)
        nav.apps = listOf(calc, dolphin, esde, game, yt)
    }

    private fun keys(vararg p: Pad) = p.forEach { nav.handle(it) }

    @Test fun gamesRowPutsTheFrontendFirstThenEndsWithLibrary() {
        val items = nav.homeItems()
        assertEquals(esde, (items[0] as HomeItem.AppTile).app)
        assertTrue(items.last() is HomeItem.LibraryTile)
        assertFalse(items.any { it is HomeItem.AppTile && (it.app == yt || it.app == calc) })
    }

    @Test fun recentlyPlayedComesFirst() {
        nav.lastUsed = mapOf(dolphin.key to 100L)
        assertEquals(dolphin, (nav.homeItems()[0] as HomeItem.AppTile).app)
    }

    @Test fun confirmLaunchesTheFocusedTile() {
        keys(Pad.Right, Pad.Confirm)
        assertEquals(1, fx.launched.size)
        assertEquals((nav.homeItems(Tab.Games).first { it is HomeItem.AppTile && it.app.pkg == fx.launched[0] } as HomeItem.AppTile).app.pkg, fx.launched[0])
    }

    @Test fun focusStopsAtTheEnds() {
        keys(Pad.Left, Pad.Left)
        assertEquals(0, nav.homeIndex)
        repeat(30) { nav.handle(Pad.Right) }
        assertEquals(nav.homeItems().lastIndex, nav.homeIndex)
        keys(Pad.Confirm)
        assertEquals(Screen.Library, nav.screen)
    }

    @Test fun shouldersSwitchToMedia() {
        keys(Pad.R1)
        assertEquals(Tab.Media, nav.tab)
        assertEquals(yt, (nav.homeItems()[0] as HomeItem.AppTile).app)
        keys(Pad.R1); assertEquals(Tab.Media, nav.tab)
        keys(Pad.L1); assertEquals(Tab.Games, nav.tab)
    }

    @Test fun downGoesToPlayAndOptions() {
        keys(Pad.Down)
        assertEquals(Zone.Actions, nav.zone)
        keys(Pad.Right, Pad.Confirm)
        assertTrue(nav.overlay is Overlay.AppMenu)
        keys(Pad.Back)
        assertNull(nav.overlay)
        keys(Pad.Up)
        assertEquals(Zone.Row, nav.zone)
    }

    @Test fun backNeverLeavesHome() {
        keys(Pad.Back, Pad.Back)
        assertEquals(Screen.Home, nav.screen)
        assertNull(nav.overlay)
    }

    @Test fun startOpensQuickMenuAndStartClosesIt() {
        keys(Pad.Menu)
        assertEquals(Overlay.Quick, nav.overlay)
        keys(Pad.Menu)
        assertNull(nav.overlay)
    }

    @Test fun updateCardOnlyShowsWhenThereIsOne() {
        assertFalse(QuickCard.Update in nav.quickCards())
        nav.update = UpdateInfo("9.0.0", "", "", "")
        assertEquals(QuickCard.Update, nav.quickCards()[0])
    }

    @Test fun setHomeCardAppearsUntilLumenIsTheHomeApp() {
        nav.isDefaultHome = false
        assertEquals(QuickCard.SetHome, nav.quickCards()[0])
        keys(Pad.Menu, Pad.Confirm)
        assertEquals(1, fx.homeSettings)
        nav.isDefaultHome = true
        assertFalse(QuickCard.SetHome in nav.quickCards())
    }

    @Test fun powerNeedsRootAndAsksBeforeRestarting() {
        keys(Pad.Menu, Pad.Confirm) // Power card is first without an update
        assertEquals(Overlay.Power, nav.overlay)
        keys(Pad.Down, Pad.Confirm)
        assertTrue(fx.powered.isEmpty())
        assertEquals("Power controls need root", nav.toast)

        nav.rootAvailable = true
        keys(Pad.Confirm)
        assertEquals(Overlay.Confirm(PowerAction.Restart), nav.overlay)
        keys(Pad.Confirm) // Cancel is focused by default
        assertEquals(Overlay.Power, nav.overlay)
        assertTrue(fx.powered.isEmpty())
        keys(Pad.Confirm, Pad.Left, Pad.Confirm)
        assertEquals(listOf(PowerAction.Restart), fx.powered)
        assertNull(nav.overlay)
    }

    @Test fun hidingAnAppRemovesItEverywhere() {
        nav.handle(Pad.Options)
        val target = (nav.overlay as Overlay.AppMenu).app
        repeat(4) { nav.handle(Pad.Down) }
        nav.handle(Pad.Confirm)
        assertTrue(target.key in nav.hidden)
        assertFalse(nav.libraryItems().contains(io.github.emotionalleaves.lumen.ui.LibItem.A(target)))
        nav.changeSetting(SettingRow.Unhide, 1, pressed = true)
        assertTrue(nav.hidden.isEmpty())
    }

    @Test fun pinningAddsAnAppToTheGamesRow() {
        nav.openLibrary(LibFilter.Apps)
        assertEquals(listOf<Any>(io.github.emotionalleaves.lumen.ui.LibItem.A(calc)), nav.libraryItems())
        keys(Pad.Options, Pad.Down, Pad.Confirm)
        assertTrue(nav.homeItems(Tab.Games).any { it is HomeItem.AppTile && it.app == calc })
    }

    @Test fun libraryGridMovesByRows() {
        nav.apps = (1..14).map { app("p$it", "App $it", Kind.App) }
        nav.openLibrary(LibFilter.All)
        nav.libColumns = 6
        keys(Pad.Down); assertEquals(6, nav.libIndex)
        keys(Pad.Down); assertEquals(12, nav.libIndex)
        keys(Pad.Down); assertEquals(12, nav.libIndex)
        keys(Pad.Right, Pad.Right); assertEquals(13, nav.libIndex)
        keys(Pad.Up); assertEquals(7, nav.libIndex)
        keys(Pad.Back); assertEquals(Screen.Home, nav.screen)
    }

    @Test fun rootSettingsAreRefusedWithoutRoot() {
        nav.changeSetting(SettingRow.Combo, 1)
        assertEquals(Combo.Off, nav.settings.combo)
        nav.rootAvailable = true
        nav.changeSetting(SettingRow.Combo, 1)
        assertEquals(Combo.SelectStart, nav.settings.combo)
        assertEquals(Combo.SelectStart, fx.settings?.combo)
        nav.changeSetting(SettingRow.Combo, -1)
        assertEquals(Combo.Off, nav.settings.combo)
    }

    @Test fun homeButtonResetsEverything() {
        keys(Pad.Right, Pad.Right, Pad.Menu)
        nav.goHome()
        assertEquals(0, nav.homeIndex)
        assertNull(nav.overlay)
    }

    private fun g(title: String, platform: String, added: Long = 0) =
        io.github.emotionalleaves.lumen.games.Game("/r/$platform/$title.zip", platform, title, "USA", "$title.zip", added)

    @Test fun gamesFillTheHomeRowAndLaunch() {
        val a = g("Alpha", "snes", 1); val b = g("Beta", "gba", 2)
        nav.games = listOf(a, b)
        nav.platformNames = mapOf("snes" to "SNES", "gba" to "GBA")
        val items = nav.homeItems()
        // Never played: newest added first, then game apps; emulators move to the Library once games exist.
        assertEquals(HomeItem.GameTile(b), items[0])
        assertEquals(HomeItem.GameTile(a), items[1])
        assertFalse(items.any { it is HomeItem.AppTile && it.app == dolphin })
        keys(Pad.Right, Pad.Confirm)
        assertEquals(listOf("Alpha"), fx.gamesLaunched)
        // Played games jump to the front, even ahead of ES-DE.
        assertEquals(HomeItem.GameTile(a), nav.homeItems()[0])
    }

    @Test fun bigSeriesGetTheirOwnTabAndGamesLinkToTheirSeries() {
        val poke = listOf(g("Pokemon Red", "gb"), g("Pokemon Emerald", "gba"), g("Pokemon Unbound", "gba"), g("Pokemon Platinum", "nds"))
        val zelda = listOf(g("Zelda - Minish Cap", "gba"), g("Zelda - Link's Awakening", "gb"))
        nav.games = poke + zelda + g("Tetrisphere", "n64")
        nav.platformNames = mapOf("gb" to "Game Boy", "gba" to "GBA", "nds" to "DS", "n64" to "N64")
        val tabs = nav.libTabs().map { it.label }
        assertEquals(listOf("All games", "Pokémon", "DS", "Game Boy", "GBA", "N64"), tabs.take(6))
        nav.openLibrary(LibTab.Series("Pokémon"))
        assertEquals(4, nav.libraryItems().size)
        // Zelda is too small for a tab but still a search hit, and its games offer "More from this series".
        assertTrue(GameAction.Series in nav.gameActions(zelda[0]))
        assertFalse(GameAction.Series in nav.gameActions(nav.games.last()))
        assertTrue(GameAction.Missing in nav.gameActions(zelda[0]))
        nav.overlay = Overlay.GameMenu(zelda[0]); nav.menuIndex = nav.gameActions(zelda[0]).indexOf(GameAction.Series)
        keys(Pad.Confirm)
        assertEquals(LibTab.Series("Zelda"), nav.libTab)
        nav.coverage = mapOf("gba" to (2 to 50))
        nav.openLibrary(LibTab.Games("gba", "GBA"))
        assertTrue(nav.libSummary(), nav.libSummary().endsWith("2 of the 50 best-known"))
        nav.openLibrary(LibTab.Series("Zelda"))
        assertEquals(2, nav.libraryItems().size)
        assertTrue("the open series stays in the tab row", LibTab.Series("Zelda") in nav.libTabs())
        // Home: the focused game's hub offers its series first (after Continue), and Game info names it.
        assertEquals("All Zelda games", nav.hubCards(io.github.emotionalleaves.lumen.ui.HomeItem.GameTile(zelda[1])).first())
        assertEquals(null, nav.seriesCard(nav.games.last()))
        assertTrue(nav.gameInfo(poke[0]).any { it.first == "Series" && it.second.startsWith("Pokémon  ·  4") })
    }

    @Test fun gameNotesAreWrittenShownAndRemoved() {
        val game = g("Pokemon Emerald", "gba")
        nav.games = listOf(game)
        nav.overlay = Overlay.GameMenu(game); nav.menuIndex = nav.gameActions(game).indexOf(GameAction.Note)
        keys(Pad.Confirm)
        val kb = nav.overlay as io.github.emotionalleaves.lumen.ui.Overlay.Keys
        assertEquals(io.github.emotionalleaves.lumen.ui.KbPurpose.GameNote, kb.purpose)
        nav.keyboard.reset("  Beat gym 3, go to Lilycove  ")
        keys(Pad.Menu) // Start finishes
        assertEquals(mapOf(game.key to "Beat gym 3, go to Lilycove"), nav.notes)
        assertEquals(mapOf(game.key to "Beat gym 3, go to Lilycove"), fx.savedNotes)
        assertTrue(nav.gameInfo(game).contains("Your note" to "Beat gym 3, go to Lilycove"))
        // Editing starts from the old text; clearing it removes the note.
        nav.overlay = Overlay.GameMenu(game); nav.menuIndex = nav.gameActions(game).indexOf(GameAction.Note)
        keys(Pad.Confirm)
        assertEquals("Beat gym 3, go to Lilycove", nav.keyboard.text)
        nav.keyboard.reset("")
        keys(Pad.Menu)
        assertTrue(nav.notes.isEmpty())
    }

    @Test fun gamesCanBeRenamedAndPutBack() {
        val hack = g("unbound v211", "gba"); val other = g("Golden Sun", "gba")
        nav.games = listOf(hack, other)
        nav.overlay = Overlay.GameMenu(hack); nav.menuIndex = nav.gameActions(hack).indexOf(GameAction.Rename)
        keys(Pad.Confirm)
        assertEquals(io.github.emotionalleaves.lumen.ui.KbPurpose.GameName, (nav.overlay as Overlay.Keys).purpose)
        assertEquals("unbound v211", nav.keyboard.text)
        nav.keyboard.reset("  Pokemon Unbound  ")
        keys(Pad.Menu)
        assertEquals(mapOf(hack.key to "Pokemon Unbound"), fx.savedNames)
        val renamed = nav.games.first { it.key == hack.key }
        assertEquals("Pokemon Unbound", renamed.title)
        assertEquals("unbound v211", renamed.fileTitle)
        assertEquals("Golden Sun", nav.games.first { it.key == other.key }.title)
        // A rescan brings the file's name back; the saved name is put on again.
        nav.games = listOf(hack, other)
        assertEquals("Pokemon Unbound", nav.games.first { it.key == hack.key }.title)
        // Clearing the name puts the original back.
        nav.overlay = Overlay.GameMenu(renamed); nav.menuIndex = nav.gameActions(renamed).indexOf(GameAction.Rename)
        keys(Pad.Confirm)
        nav.keyboard.reset("")
        keys(Pad.Menu)
        assertTrue(nav.names.isEmpty())
        assertEquals("unbound v211", nav.games.first { it.key == hack.key }.title)
        assertNull(nav.games.first { it.key == hack.key }.fileTitle)
    }

    @Test fun aRenamedGameIsFoundByEitherName() {
        val hack = g("unbound v211", "gba"); val other = g("Golden Sun", "gba")
        nav.games = listOf(hack, other)
        nav.names = mapOf(hack.key to "Pokemon Unbound")
        fun found(q: String): List<String> { nav.keyboard.reset(q); return nav.searchResults().filterIsInstance<io.github.emotionalleaves.lumen.ui.SearchHit.Lib>().mapNotNull { (it.item as? io.github.emotionalleaves.lumen.ui.LibItem.G)?.game?.title } }
        assertTrue("Pokemon Unbound" in found("unbound"))
        assertTrue("Pokemon Unbound" in found("pokemon unb"))
        assertTrue("Pokemon Unbound" in found("v211"))
        assertFalse("Pokemon Unbound" in found("golden"))
    }

    @Test fun namesLoadedAfterTheScanStillApply() {
        val hack = g("unbound v211", "gba")
        nav.games = listOf(hack)
        nav.names = mapOf(hack.key to "Pokemon Unbound")
        assertEquals("Pokemon Unbound", nav.games.single().title)
        assertTrue(io.github.emotionalleaves.lumen.ui.applyNames(nav.games, emptyMap()).single().let { it.title == "unbound v211" && it.fileTitle == null })
    }

    @Test fun listsAreMadeFilledAndBecomeTabs() {
        val a = g("Mario Kart", "n64"); val b = g("Bomberman", "snes"); val c = g("Golden Sun", "gba")
        nav.games = listOf(a, b, c)
        // No lists yet: the action goes straight to naming one.
        nav.overlay = Overlay.GameMenu(a); nav.menuIndex = nav.gameActions(a).indexOf(GameAction.Lists)
        keys(Pad.Confirm)
        assertEquals(io.github.emotionalleaves.lumen.ui.KbPurpose.ListName, (nav.overlay as Overlay.Keys).purpose)
        nav.keyboard.reset(" Couch co-op ")
        keys(Pad.Menu)
        assertEquals(mapOf("Couch co-op" to setOf(a.key)), fx.savedLists)
        assertTrue(LibTab.MyList("Couch co-op") in nav.libTabs())
        // With a list, the panel shows it then "New list"; Confirm puts the game in.
        nav.overlay = Overlay.GameMenu(b); nav.menuIndex = nav.gameActions(b).indexOf(GameAction.Lists)
        keys(Pad.Confirm)
        assertTrue(nav.overlay is Overlay.Lists)
        assertEquals(0, nav.menuIndex)
        keys(Pad.Confirm)
        assertEquals(setOf(a.key, b.key), nav.lists["Couch co-op"])
        assertEquals(listOf("Couch co-op"), nav.listsOf(b))
        nav.openLibrary(LibTab.MyList("Couch co-op"))
        assertEquals(setOf("Bomberman", "Mario Kart"), nav.libraryItems().map { (it as io.github.emotionalleaves.lumen.ui.LibItem.G).game.title }.toSet())
        // Back from the panel returns to the game menu on the same row.
        nav.overlay = Overlay.Lists(b); keys(Pad.Back)
        assertTrue(nav.overlay is Overlay.GameMenu)
        assertEquals(nav.gameActions(b).indexOf(GameAction.Lists), nav.menuIndex)
    }

    @Test fun searchFindsYourLists() {
        val a = g("Mario Kart", "n64"); val b = g("Bomberman", "snes")
        nav.games = listOf(a, b)
        nav.lists = mapOf("Couch co-op" to setOf(a.key, b.key), "Gone" to setOf("game:/missing"))
        nav.keyboard.reset("couch")
        val hit = nav.searchResults().first()
        assertEquals(io.github.emotionalleaves.lumen.ui.SearchHit.MyList("Couch co-op", 2), hit)
        nav.keyboard.reset("gone")
        assertFalse(nav.searchResults().any { it is io.github.emotionalleaves.lumen.ui.SearchHit.MyList })
        // On Home, a game in a list gets a hub card that opens the list on that game.
        val cards = nav.hubCards(io.github.emotionalleaves.lumen.ui.HomeItem.GameTile(b))
        assertTrue("Couch co-op list" in cards)
    }

    @Test fun listsCanBeRenamedMergedAndDeleted() {
        val a = g("Mario Kart", "n64"); val b = g("Bomberman", "snes")
        nav.games = listOf(a, b)
        nav.lists = mapOf("Couch" to setOf(a.key), "Party" to setOf(b.key))
        nav.openLibrary(LibTab.MyList("Couch"))
        nav.overlay = Overlay.Lists(a); nav.menuIndex = nav.listNames().indexOf("Couch")
        keys(Pad.Options)
        assertEquals(io.github.emotionalleaves.lumen.ui.KbPurpose.ListRename, (nav.overlay as Overlay.Keys).purpose)
        assertEquals("Couch", nav.keyboard.text)
        nav.keyboard.reset("Couch co-op"); keys(Pad.Menu)
        assertEquals(setOf("Couch co-op", "Party"), nav.lists.keys)
        assertEquals(LibTab.MyList("Couch co-op"), nav.libTab)
        assertTrue(nav.overlay is Overlay.Lists)
        // Typing another list's name merges them.
        nav.menuIndex = nav.listNames().indexOf("Couch co-op"); keys(Pad.Options)
        nav.keyboard.reset("party"); keys(Pad.Menu)
        assertEquals(mapOf("Party" to setOf(a.key, b.key)), nav.lists)
        // A blank name deletes the list; the games stay.
        nav.menuIndex = 0; keys(Pad.Options)
        nav.keyboard.reset(""); keys(Pad.Menu)
        assertTrue(nav.lists.isEmpty())
        assertEquals(2, nav.games.size)
        assertEquals(mapOf("A" to setOf("k")), io.github.emotionalleaves.lumen.ui.renameList(mapOf("A" to setOf("k")), "missing", "B"))
    }

    @Test fun lumenDataRowIsFoundAndSaves() {
        nav.games = listOf(g("Golden Sun", "gba"))
        nav.keyboard.reset("play time notes")
        val hit = nav.searchResults().filterIsInstance<io.github.emotionalleaves.lumen.ui.SearchHit.Setting>().firstOrNull { it.row == io.github.emotionalleaves.lumen.ui.SettingRow.LumenData }
        assertTrue(hit != null)
        assertEquals("Your Lumen data", hit!!.label)
        nav.changeSetting(io.github.emotionalleaves.lumen.ui.SettingRow.LumenData, 0, pressed = true)
        assertEquals(1, fx.dataSaves)
    }

    @Test fun playTimeAddsUpBySystem() {
        val a = g("Golden Sun", "gba"); val b = g("Metroid Fusion", "gba"); val c = g("Chrono Trigger", "snes"); val d = g("Tetris", "gb")
        nav.games = listOf(a, b, c, d)
        nav.playTime = mapOf(a.key to 3_600_000L, b.key to 1_800_000L, c.key to 2_000_000L, d.key to 30_000L, "game:/gone.gba" to 9_000_000L)
        val st = nav.systemTime()
        assertEquals(2, st.size) // Game Boy's 30 seconds don't count, nor a game that's gone
        assertEquals(5_400_000L, st[0].second)
        assertEquals(nav.systemName(a), st[0].first)
        assertEquals(nav.systemName(c), st[1].first)
    }

    @Test fun gameInfoShowsListsOldNameAndDaysPlayed() {
        val a = g("unbound v211", "gba")
        nav.games = listOf(a)
        nav.names = mapOf(a.key to "Pokemon Unbound")
        val r = nav.games.single()
        nav.lists = mapOf("Hacks" to setOf(a.key))
        nav.playTime = mapOf(a.key to 3 * 3600_000L)
        nav.playLog = mapOf("2026-12-01|${a.key}" to 3600_000L, "2026-12-03|${a.key}" to 7200_000L, "2026-12-03|game:/other" to 60_000L)
        val info = nav.gameInfo(r).toMap()
        assertEquals("unbound v211", info["Renamed from"])
        assertEquals("Hacks", info["Your lists"])
        assertEquals("3 h  ·  2 days in the last 2 weeks", info["Play time"])
    }

    @Test fun justAddedShelfHoldsNewGamesOnly() {
        val old = g("Golden Sun", "gba"); val new1 = g("Metroid Fusion", "gba"); val new2 = g("Chrono Trigger", "snes"); val stale = g("Tetris", "gb")
        nav.games = listOf(old, new1, new2, stale)
        val now = System.currentTimeMillis()
        assertFalse(io.github.emotionalleaves.lumen.ui.LibTab.Added in nav.libTabs())
        // Found on the first scan (0), two days ago, an hour ago, and two months ago.
        nav.firstSeen = mapOf(old.key to 0L, new1.key to now - 2 * 86_400_000L, new2.key to now - 3_600_000L, stale.key to now - 60 * 86_400_000L)
        assertTrue(io.github.emotionalleaves.lumen.ui.LibTab.Added in nav.libTabs())
        nav.openLibrary(io.github.emotionalleaves.lumen.ui.LibTab.Added)
        assertEquals(listOf(new2, new1), nav.libraryItems().map { (it as io.github.emotionalleaves.lumen.ui.LibItem.G).game })
    }

    @Test fun aNoteFromTheGameGoesBackToTheGame() {
        val game = g("Pokemon Emerald", "gba")
        nav.games = listOf(game)
        assertFalse(nav.writeNoteFor("game:/nope", thenResume = true))
        assertTrue(nav.writeNoteFor(game.key, thenResume = true))
        assertEquals(io.github.emotionalleaves.lumen.ui.KbPurpose.GameNote, (nav.overlay as Overlay.Keys).purpose)
        nav.keyboard.reset("Lilycove next"); keys(Pad.Menu)
        assertEquals("Lilycove next", nav.notes[game.key])
        assertEquals(1, fx.resumed)
        // Cancelling goes back too; a note written on Lumen's own screens doesn't.
        nav.writeNoteFor(game.key, thenResume = true); keys(Pad.Back)
        assertEquals(2, fx.resumed)
        nav.writeNoteFor(game.key, thenResume = false); nav.keyboard.reset("x"); keys(Pad.Menu)
        assertEquals(2, fx.resumed)
    }

    @Test fun aGameCanBeTakenOffRecent() {
        val a = g("Golden Sun", "gba"); val b = g("Metroid Fusion", "gba")
        nav.games = listOf(a, b)
        assertFalse(GameAction.ForgetRecent in nav.gameActions(a))
        nav.lastUsed = mapOf(a.key to 2L, b.key to 1L)
        nav.overlay = Overlay.GameMenu(a); nav.menuIndex = nav.gameActions(a).indexOf(GameAction.ForgetRecent)
        keys(Pad.Confirm)
        assertEquals(mapOf(b.key to 1L), nav.lastUsed)
        assertEquals(listOf(a.key), fx.forgotten)
        assertNull(nav.overlay)
    }

    @Test fun biggestFirstSortsBySizeOnDisk() {
        val a = g("Small", "gba"); val b = g("Huge", "ps2"); val c = g("Medium", "psx")
        nav.games = listOf(a, b, c)
        nav.gameSizes = mapOf(a.key to 16L, b.key to 4_000_000_000L, c.key to 700_000_000L)
        nav.sortMode = io.github.emotionalleaves.lumen.ui.SortMode.Biggest
        nav.openLibrary(LibTab.Games(null, "All games"))
        assertEquals(listOf("Huge", "Medium", "Small"), nav.libraryItems().map { (it as io.github.emotionalleaves.lumen.ui.LibItem.G).game.title })
        assertEquals("3.7 GB", nav.gameInfo(b).toMap()["Size"])
        assertEquals("1 KB", io.github.emotionalleaves.lumen.ui.bytes(16L))
    }

    @Test fun profileOpensMilestones() {
        val a = g("Golden Sun", "gba")
        nav.games = listOf(a)
        nav.playTime = mapOf(a.key to 2 * 3_600_000L)
        nav.screen = io.github.emotionalleaves.lumen.ui.Screen.Profile
        keys(Pad.Down, Pad.Confirm)
        val o = nav.overlay as io.github.emotionalleaves.lumen.ui.Overlay.Milestones
        assertEquals(listOf("First steps", "One-hour wonder"), o.rows.filter { it.earned }.map { it.title })
        assertTrue(o.rows.first().earned)
        keys(Pad.Back); keys(Pad.Up, Pad.Confirm)
        assertTrue(nav.overlay is Overlay.Keys)
    }

    @Test fun newMilestonesAreAnnouncedOnce() {
        val a = g("Golden Sun", "gba"); val b = g("Metroid Fusion", "gba")
        nav.games = listOf(a, b)
        nav.playTime = mapOf(a.key to 5 * 60_000L)
        nav.checkMilestones() // seeds: First steps was already reached
        assertNull(nav.toast)
        nav.playTime = mapOf(a.key to 65 * 60_000L)
        nav.checkMilestones()
        assertEquals("★ Milestone reached: One-hour wonder", nav.toast)
        nav.toast = null; nav.checkMilestones()
        assertNull(nav.toast)
        // Finishing from the game menu counts at once.
        nav.overlay = Overlay.GameMenu(b); nav.menuIndex = nav.gameActions(b).indexOf(GameAction.Finished)
        keys(Pad.Confirm)
        assertTrue(nav.toast!!.contains("Finisher"))
    }

    @Test fun airplaneCardTogglesWithRoot() {
        nav.rootAvailable = true
        nav.overlay = Overlay.Quick
        nav.quickIndex = nav.quickCards().indexOf(QuickCard.Airplane)
        assertTrue(nav.quickIndex >= 0)
        keys(Pad.Confirm)
        assertEquals(true, fx.airplane)
        assertTrue(nav.airplaneOn)
        keys(Pad.Confirm)
        assertEquals(false, fx.airplane)
    }

    @Test fun anEmptiedListGoesAway() {
        val l = io.github.emotionalleaves.lumen.ui.toggleInList(emptyMap(), "Comfort", "k1")
        assertEquals(mapOf("Comfort" to setOf("k1")), l)
        assertEquals(mapOf("Comfort" to setOf("k1", "k2")), io.github.emotionalleaves.lumen.ui.toggleInList(l, "comfort ", "k2"))
        assertTrue(io.github.emotionalleaves.lumen.ui.toggleInList(l, "Comfort", "k1").isEmpty())
        assertEquals(l, io.github.emotionalleaves.lumen.ui.toggleInList(l, "  ", "k9"))
    }

    @Test fun finishedGamesGetABadgeAndAShelf() {
        val a = g("Golden Sun", "gba"); val b = g("Metroid Fusion", "gba")
        nav.games = listOf(a, b)
        assertFalse(LibTab.Finished in nav.libTabs())
        nav.overlay = Overlay.GameMenu(a); nav.menuIndex = nav.gameActions(a).indexOf(GameAction.Finished)
        keys(Pad.Confirm)
        assertEquals(setOf(a.key), nav.finished)
        assertEquals(setOf(a.key), fx.savedFinished)
        assertEquals("Finished", nav.badgeFor(a))
        assertTrue(LibTab.Finished in nav.libTabs())
        assertEquals(listOf<Any>(io.github.emotionalleaves.lumen.ui.LibItem.G(a)), nav.libraryItems(LibTab.Finished))
        nav.overlay = Overlay.GameMenu(a); nav.menuIndex = nav.gameActions(a).indexOf(GameAction.Finished)
        keys(Pad.Confirm)
        assertTrue(nav.finished.isEmpty())
    }

    @Test fun finishedShelfIsNewestFirstAndInfoHasTheDate() {
        val a = g("Golden Sun", "gba"); val b = g("Metroid Fusion", "gba"); val c = g("Advance Wars", "gba")
        nav.games = listOf(a, b, c)
        nav.finished = setOf(a.key, b.key, c.key)
        nav.finishedAt = mapOf(a.key to 1_790_000_000_000L, b.key to 1_797_000_000_000L) // c was finished before dates were kept
        assertEquals(listOf(b, a, c), nav.libraryItems(LibTab.Finished).map { (it as io.github.emotionalleaves.lumen.ui.LibItem.G).game })
        assertFalse(nav.sortableTab(LibTab.Finished))
        assertTrue(nav.gameInfo(c).contains("Finished" to "Yes"))
        assertTrue(nav.gameInfo(b).first { it.first == "Finished" }.second.contains("2026"))
        nav.overlay = Overlay.GameMenu(c); nav.menuIndex = nav.gameActions(c).indexOf(GameAction.Finished)
        keys(Pad.Confirm) // un-finish
        assertFalse(c.key in nav.finishedAt)
        nav.overlay = Overlay.GameMenu(c); nav.menuIndex = nav.gameActions(c).indexOf(GameAction.Finished)
        keys(Pad.Confirm) // finish again: now dated, and first on the shelf
        assertEquals(c, (nav.libraryItems(LibTab.Finished).first() as io.github.emotionalleaves.lumen.ui.LibItem.G).game)
    }

    @Test fun finishingAGameSuggestsTheNextOneInItsSeries() {
        val ruby = g("Pokemon Ruby", "gba"); val emerald = g("Pokemon Emerald", "gba"); val red = g("Pokemon Red", "gb"); val other = g("Golden Sun", "gba")
        nav.games = listOf(ruby, emerald, red, other)
        nav.lastUsed = mapOf(red.key to 1L)
        nav.overlay = Overlay.GameMenu(ruby); nav.menuIndex = nav.gameActions(ruby).indexOf(GameAction.Finished)
        keys(Pad.Confirm)
        // Red has been started, so Emerald is the one to play next; it moves up to just after what you've played.
        assertEquals(listOf(emerald), nav.playNextGames())
        assertEquals("Play next", nav.badgeFor(emerald))
        val home = nav.homeItems().filterIsInstance<io.github.emotionalleaves.lumen.ui.HomeItem.GameTile>().map { it.game }
        assertEquals(listOf(red, emerald), home.take(2))
        assertTrue(nav.toast!!.contains("Up next on Home: Pokemon Emerald"))
        nav.keyboard.reset("")
        assertEquals(listOf(red, emerald), nav.searchResults().filterIsInstance<io.github.emotionalleaves.lumen.ui.SearchHit.Lib>().map { (it.item as io.github.emotionalleaves.lumen.ui.LibItem.G).game })
    }

    @Test fun shoulderButtonsChangeSettingsSection() {
        nav.openScreen(io.github.emotionalleaves.lumen.ui.Screen.Settings)
        nav.settingsInRows = true; nav.settingsIndex = 3
        keys(Pad.R1)
        assertEquals(1, nav.settingsCat); assertEquals(0, nav.settingsIndex); assertTrue(nav.settingsInRows)
        keys(Pad.L1, Pad.L1)
        assertEquals(0, nav.settingsCat)
    }

    @Test fun capturesFilterByGame() {
        nav.captures = listOf("/c/Lumen_Pokemon-Emerald_20261214_190000.png", "/c/Lumen_Golden-Sun_20261214_180000.png", "/c/Lumen_Pokemon-Emerald_20261213_120000.mp4", "/c/Lumen_20261201_100000.png")
        nav.openScreen(io.github.emotionalleaves.lumen.ui.Screen.Captures)
        assertEquals(listOf("Pokemon Emerald", "Golden Sun"), nav.captureGames())
        keys(Pad.R1)
        assertEquals("Pokemon Emerald", nav.captureGame); assertEquals(2, nav.shownCaptures().size)
        keys(Pad.R1, Pad.R1)
        assertNull(nav.captureGame); assertEquals(4, nav.shownCaptures().size)
        keys(Pad.L1)
        assertEquals("Golden Sun", nav.captureGame)
        // From a game's menu: its own screenshots and clips.
        val emerald = g("Pokémon Emerald", "gba"); val other = g("Metroid Fusion", "gba")
        nav.games = listOf(emerald, other)
        assertEquals(2, nav.capturesOf(emerald).size)
        assertFalse(GameAction.Captures in nav.gameActions(other))
        nav.openScreen(io.github.emotionalleaves.lumen.ui.Screen.Home)
        nav.overlay = Overlay.GameMenu(emerald); nav.menuIndex = nav.gameActions(emerald).indexOf(GameAction.Captures)
        keys(Pad.Confirm)
        assertEquals(io.github.emotionalleaves.lumen.ui.Screen.Captures, nav.screen)
        assertEquals("Pokemon Emerald", nav.captureGame)
    }

    @Test fun readingPanelsScrollWithThePadAndCloseWithOtherButtons() {
        nav.overlay = Overlay.WhatsNew(listOf("3.0" to "a", "3.1" to "b")); nav.panelLine = 0
        nav.panelLines = 2
        keys(Pad.Down, Pad.Down, Pad.Down)
        assertEquals(2, nav.panelLine)
        keys(Pad.Up)
        assertEquals(1, nav.panelLine)
        assertTrue(nav.overlay is Overlay.WhatsNew)
        keys(Pad.Back)
        assertNull(nav.overlay)
        nav.overlay = Overlay.Missing("SNES", emptyList()); nav.panelLine = 0
        assertEquals(0, nav.panelLine)
        keys(Pad.Confirm)
        assertNull(nav.overlay)
    }

    @Test fun saveAndCloseCardOnlyForRetroArchWithRoot() {
        nav.nowPlaying = "Golden Sun"; nav.rootAvailable = true; nav.nowPlayingRetroArch = true
        assertTrue(io.github.emotionalleaves.lumen.ui.QuickCard.SaveAndClose in nav.quickCards())
        nav.nowPlayingRetroArch = false
        assertFalse(io.github.emotionalleaves.lumen.ui.QuickCard.SaveAndClose in nav.quickCards())
        nav.nowPlayingRetroArch = true; nav.rootAvailable = false
        assertFalse(io.github.emotionalleaves.lumen.ui.QuickCard.SaveAndClose in nav.quickCards())
    }

    @Test fun sleepTimerStepsThroughLengthsAndOff() {
        nav.rootAvailable = true
        nav.overlay = Overlay.Power; nav.powerIndex = io.github.emotionalleaves.lumen.ui.PowerAction.entries.size
        val got = mutableListOf<Int?>()
        repeat(5) { keys(Pad.Confirm); got += nav.sleepAt?.let { ((it - System.currentTimeMillis() + 30_000) / 60_000L).toInt() } }
        assertEquals(listOf(15, 30, 60, 90, null), got)
        assertEquals(listOf(15, 30, 60, 90, 0), fx.sleepTimers)
    }

    @Test fun sleepTimerLeftAndRightShortenAndLengthen() {
        val now = 1_000_000L
        assertEquals(15, io.github.emotionalleaves.lumen.ui.sleepTimerStep(null, now, 1, wrap = false))
        assertEquals(0, io.github.emotionalleaves.lumen.ui.sleepTimerStep(null, now, -1, wrap = false))
        assertEquals(60, io.github.emotionalleaves.lumen.ui.sleepTimerStep(now + 20 * 60_000L, now, 1, wrap = false)) // 20 min left counts as the 30 step
        nav.rootAvailable = true
        nav.overlay = Overlay.Power; nav.powerIndex = io.github.emotionalleaves.lumen.ui.PowerAction.entries.size
        keys(Pad.Right, Pad.Right)
        assertEquals(listOf(15, 30), fx.sleepTimers)
        keys(Pad.Left, Pad.Left, Pad.Left)
        assertEquals(listOf(15, 30, 15, 0), fx.sleepTimers) // the third Left changes nothing (already off)
        assertNull(nav.sleepAt)
        assertFalse(io.github.emotionalleaves.lumen.ui.QuickCard.SleepTimer in nav.quickCards())
        keys(Pad.Right) // 15 min again
        assertTrue(io.github.emotionalleaves.lumen.ui.QuickCard.SleepTimer in nav.quickCards())
    }

    @Test fun failedStartOffersBiosCheckWhenBiosIsTheLikelyCause() {
        val game = g("Crash Bandicoot", "psx")
        nav.games = listOf(game)
        nav.launchFailed(game, "RetroArch", "Some systems also need BIOS files in RetroArch's system folder.")
        assertTrue("Check BIOS files" in nav.launchFailedOptions())
        nav.menuIndex = nav.launchFailedOptions().indexOf("Check BIOS files")
        keys(Pad.Confirm)
        assertEquals(io.github.emotionalleaves.lumen.ui.Screen.Bios, nav.screen)
        // The list arrives after the screen opens: the game's system gets the focus then.
        nav.bios = listOf(io.github.emotionalleaves.lumen.games.BiosStatus(io.github.emotionalleaves.lumen.games.BiosReq("gba", "GBA BIOS", listOf("gba_bios.bin"), false), null),
            io.github.emotionalleaves.lumen.games.BiosStatus(io.github.emotionalleaves.lumen.games.BiosReq("psx", "PlayStation BIOS", listOf("scph5501.bin")), null))
        nav.focusBiosRow()
        assertEquals(2, nav.listIndex)
        nav.launchFailed(game, "DuckStation", "It may need its first-run setup.")
        assertFalse("Check BIOS files" in nav.launchFailedOptions())
    }

    @Test fun libraryTabsKeepTheirPlace() {
        nav.games = (1..12).map { g("Game $it", "snes") } + listOf(g("Alpha", "gba"), g("Beta", "gba"))
        nav.platformNames = mapOf("snes" to "SNES", "gba" to "GBA")
        nav.openLibrary(LibTab.Games("snes", "SNES"))
        nav.libIndex = 7
        keys(Pad.L1) // to GBA
        assertEquals(LibTab.Games("gba", "GBA"), nav.libTab); assertEquals(0, nav.libIndex)
        keys(Pad.R1) // back to SNES
        assertEquals(7, nav.libIndex)
        // Leave for Home and come back through the Library tile: same tab, same game.
        nav.libIndex = 9
        keys(Pad.Back)
        assertEquals(io.github.emotionalleaves.lumen.ui.Screen.Home, nav.screen)
        nav.homeIndex = nav.homeItems().indexOf(io.github.emotionalleaves.lumen.ui.HomeItem.LibraryTile)
        keys(Pad.Confirm)
        assertEquals(LibTab.Games("snes", "SNES"), nav.libTab); assertEquals(9, nav.libIndex)
    }

    @Test fun searchAndSettingsPickUpWhereYouWereForAWhile() {
        nav.openScreen(io.github.emotionalleaves.lumen.ui.Screen.Search)
        nav.keyboard.reset("zelda")
        keys(Pad.Back)
        nav.openScreen(io.github.emotionalleaves.lumen.ui.Screen.Search)
        assertEquals("zelda", nav.keyboard.text)
        nav.openScreen(io.github.emotionalleaves.lumen.ui.Screen.Settings)
        nav.settingsCat = 3
        keys(Pad.Back)
        nav.openScreen(io.github.emotionalleaves.lumen.ui.Screen.Settings)
        assertEquals(3, nav.settingsCat)
    }

    @Test fun aLoneGameOffersTheMissingListInsteadOfMoreGames() {
        val sonic = g("Sonic", "genesis"); val a = g("Alpha", "snes"); val b = g("Beta", "snes")
        nav.games = listOf(sonic, a, b)
        nav.platformNames = mapOf("genesis" to "Genesis", "snes" to "SNES")
        assertTrue("Missing Genesis games" in nav.hubCards(io.github.emotionalleaves.lumen.ui.HomeItem.GameTile(sonic)))
        assertTrue("More SNES games" in nav.hubCards(io.github.emotionalleaves.lumen.ui.HomeItem.GameTile(a)))
    }

    @Test fun bigLibraryStaysQuick() {
        // A full romset's worth of games: the per-frame work must stay small (cached), the per-change work bounded.
        val systems = listOf("snes", "gba", "nes", "genesis", "psx", "n64", "gb", "nds")
        val names = listOf("Super Mario", "Pokemon", "Zelda", "Sonic", "Final Fantasy", "Mega Man", "Castlevania", "Metroid", "Kirby", "Tetris")
        nav.games = (0 until 6000).map { i -> g("${names[i % names.size]} ${i / 10}", systems[i % systems.size], added = i.toLong()) }
        nav.lastUsed = nav.games.take(40).mapIndexed { i, gm -> gm.key to (1000L + i) }.toMap()
        fun ms(block: () -> Unit): Long { val t = System.nanoTime(); block(); return (System.nanoTime() - t) / 1_000_000 }
        val first = ms { nav.libTabs(); nav.homeItems(); nav.libraryItems(LibTab.Games(null, "All games")) }
        val again = ms { repeat(60) { nav.libTabs(); nav.homeItems(); nav.libraryItems(LibTab.Games(null, "All games")); nav.badgeFor(nav.games[5]) } }
        nav.keyboard.reset("mario 1"); nav.searchResults()
        nav.keyboard.reset("mario 12")
        val search = ms { nav.searchResults() } // one more letter, as when typing
        val full = nav.searchResults().filterIsInstance<io.github.emotionalleaves.lumen.ui.SearchHit.Lib>().size
        nav.keyboard.reset("x"); nav.searchResults(); nav.keyboard.reset("mario 12") // a fresh query gives the same results
        assertEquals(full, nav.searchResults().filterIsInstance<io.github.emotionalleaves.lumen.ui.SearchHit.Lib>().size)
        val tabs = ms { repeat(60) { nav.libTabs() } }; val home = ms { repeat(60) { nav.homeItems() } }
        val lib = ms { repeat(60) { nav.libraryItems(LibTab.Games(null, "All games")) } }; val badge = ms { repeat(60) { nav.badgeFor(nav.games[5]) } }
        nav.openLibrary(LibTab.Games(null, "All games"))
        val jump = ms { repeat(5) { nav.jumpLetter(1) } }
        assertTrue("letter jumps too slow: $jump ms", jump < 500)
        println("big library: letter jumps $jump ms; first $first ms, 60 frames $again ms, search $search ms; tabs $tabs home $home lib $lib badge $badge")
        assertTrue("first build too slow: $first ms", first < 4000)
        assertTrue("per-frame work too slow: $again ms for 60 frames", again < 100)
        assertTrue("search too slow: $search ms", search < 2500)
    }

    @Test fun groupingAFullRomsetIsQuick() {
        val regions = listOf("USA", "Europe", "Japan", "USA, Europe", "World")
        val games = (0 until 20000).map { i ->
            val title = "Game ${i / 5}"; val r = regions[i % 5]
            io.github.emotionalleaves.lumen.games.Game("/r/snes/$title ($r).sfc", "snes", title, r, "$title ($r).sfc", 0L)
        }
        val t = System.nanoTime()
        val out = io.github.emotionalleaves.lumen.games.GameScanner.groupVersions(games, emptyMap())
        val ms = (System.nanoTime() - t) / 1_000_000
        println("groupVersions: 20000 files -> ${out.size} games in $ms ms")
        assertEquals(4000, out.size)
        assertTrue("grouping too slow: $ms ms", ms < 3000)
    }

    @Test fun emulatorButtonStatus() {
        assertTrue(io.github.emotionalleaves.lumen.ui.lumenSetsButtons("com.retroarch.aarch64"))
        assertTrue(io.github.emotionalleaves.lumen.ui.lumenSetsButtons("org.ppsspp.ppsspp"))
        assertTrue(io.github.emotionalleaves.lumen.ui.lumenSetsButtons("org.dolphinemu.dolphinemu"))
        assertTrue(io.github.emotionalleaves.lumen.ui.lumenSetsButtons("io.github.lime3ds.android"))
        assertTrue(io.github.emotionalleaves.lumen.ui.lumenSetsButtons("me.magnum.melonds"))
        org.junit.Assert.assertFalse(io.github.emotionalleaves.lumen.ui.lumenSetsButtons("dev.eden.eden_emulator"))
    }

    @Test fun noteTipOnlyAfterALongSessionAndAFewTimes() {
        assertTrue(io.github.emotionalleaves.lumen.ui.noteTip(25 * 60_000L, hasNote = false, shown = 0))
        assertFalse(io.github.emotionalleaves.lumen.ui.noteTip(5 * 60_000L, hasNote = false, shown = 0))
        assertFalse(io.github.emotionalleaves.lumen.ui.noteTip(25 * 60_000L, hasNote = true, shown = 0))
        assertFalse(io.github.emotionalleaves.lumen.ui.noteTip(25 * 60_000L, hasNote = false, shown = 3))
    }

    @Test fun libraryHasATabPerSystem() {
        nav.games = listOf(g("Alpha", "snes"), g("Beta", "gba"), g("Gamma", "snes"))
        nav.platformNames = mapOf("snes" to "SNES", "gba" to "GBA")
        val tabs = nav.libTabs().map { it.label }
        assertEquals(listOf("All games", "GBA", "SNES", "Apps", "Emulators", "Media", "Lumen apps"), tabs)
        nav.openLibrary(nav.libTabs().first())
        assertEquals(3, nav.libraryItems().size)
        keys(Pad.R1, Pad.R1)
        assertEquals(2, nav.libraryItems().size)
        keys(Pad.Options)
        assertTrue(nav.overlay is Overlay.GameMenu)
    }

    @Test fun deletingAGameNeedsConfirming() {
        val a = g("Alpha", "snes"); val b = g("Beta", "snes")
        nav.games = listOf(a, b)
        nav.fileAccess = true
        nav.openLibrary(nav.libTabs().first())
        fun openDelete() {
            keys(Pad.Options)
            assertTrue(nav.overlay is io.github.emotionalleaves.lumen.ui.Overlay.GameMenu)
            repeat(nav.gameActions(a).indexOf(io.github.emotionalleaves.lumen.ui.GameAction.Delete)) { keys(Pad.Down) }
            keys(Pad.Confirm)
            assertTrue(nav.overlay is io.github.emotionalleaves.lumen.ui.Overlay.DeleteGame)
        }
        openDelete()
        keys(Pad.Confirm) // Cancel is the default
        assertTrue(fx.deleted.isEmpty())
        assertEquals(2, nav.games.size)
        openDelete()
        keys(Pad.Left, Pad.Confirm)
        assertEquals(listOf(a.path), fx.deleted)
        assertEquals(listOf(b), nav.games)
        nav.fileAccess = false
        assertFalse(io.github.emotionalleaves.lumen.ui.GameAction.Delete in nav.gameActions(b))
    }

    @Test fun forgivingSearchMatching() {
        val m = io.github.emotionalleaves.lumen.ui.SearchMatch
        assertTrue(m.score("zelda link", "Legend of Zelda, The - A Link to the Past") > 0) // any order, no punctuation
        assertTrue(m.score("smw", "Super Mario World") > 0)                                 // initials
        assertTrue(m.score("pokemon", "Pokémon Unbound") > 0)                               // no accents needed
        assertTrue(m.score("unb", "Pokémon Unbound") > 0)                                   // part of a word
        assertEquals(0, m.score("metroid", "Super Mario World"))
        assertTrue(m.score("mario", "Mario Kart") > m.score("mario", "Super Mario World"))   // starts with it ranks higher
    }

    @Test fun searchFindsGamesSystemsSettingsAndActions() {
        nav.games = listOf(g("Super Mario World", "snes"), g("Metroid Fusion", "gba"))
        nav.platformNames = mapOf("snes" to "SNES", "gba" to "GBA")
        fun results(q: String): List<io.github.emotionalleaves.lumen.ui.SearchHit> { nav.keyboard.reset(q); return nav.searchResults() }
        assertTrue(results("smw").first().let { it is io.github.emotionalleaves.lumen.ui.SearchHit.Lib })
        assertTrue(results("gba").any { it is io.github.emotionalleaves.lumen.ui.SearchHit.System && it.platform == "gba" })
        assertTrue(results("battery").any { it is io.github.emotionalleaves.lumen.ui.SearchHit.Setting && it.row == SettingRow.ChargeLimit })
        assertTrue(results("music").any { it is io.github.emotionalleaves.lumen.ui.SearchHit.Setting && it.row == SettingRow.HomeMusic })
        assertTrue(results("restart").any { it is io.github.emotionalleaves.lumen.ui.SearchHit.Action && it.card == QuickCard.Power })
        assertTrue(results("bios").any { it is io.github.emotionalleaves.lumen.ui.SearchHit.Lib && (it.item as? io.github.emotionalleaves.lumen.ui.LibItem.T)?.tool == io.github.emotionalleaves.lumen.ui.Tool.Bios })
    }

    @Test fun yOpensSearchAndASettingResultOpensThatSetting() {
        nav.handle(Pad.Search)
        assertEquals(Screen.Search, nav.screen)
        nav.keyboard.reset("home music")
        val i = nav.searchResults().indexOfFirst { it is io.github.emotionalleaves.lumen.ui.SearchHit.Setting && it.row == SettingRow.HomeMusic }
        assertTrue(i >= 0)
        nav.searchInResults = true; nav.searchIndex = i
        keys(Pad.Confirm)
        assertEquals(Screen.Settings, nav.screen)
        assertEquals(SettingRow.HomeMusic, (nav.settingItems()[nav.settingsIndex] as io.github.emotionalleaves.lumen.ui.SettingItem.Row).row)
    }

    @Test fun useForEveryGameAppearsOnlyForAGameWithItsOwnEmulator() {
        val a = g("Alpha", "snes")
        val own = mutableSetOf<String>()
        nav.gameHasOwnPlayer = { it.key in own }
        assertFalse(io.github.emotionalleaves.lumen.ui.GameAction.EmulatorForAll in nav.gameActions(a))
        own += a.key
        assertTrue(io.github.emotionalleaves.lumen.ui.GameAction.EmulatorForAll in nav.gameActions(a))
    }

    @Test fun continueAppearsWhenThereIsASaveState() {
        val a = g("Alpha", "gba")
        nav.games = listOf(a)
        nav.rootAvailable = true
        assertFalse(io.github.emotionalleaves.lumen.ui.GameAction.Continue in nav.gameActions(a))
        nav.saveStates = mapOf(a.key to 1L)
        assertEquals(io.github.emotionalleaves.lumen.ui.GameAction.Continue, nav.gameActions(a)[1])
        assertEquals("Continue", nav.hubCards(HomeItem.GameTile(a)).first())
    }

    @Test fun l2AndR2JumpByLetter() {
        assertEquals('L', nav.letterOf("The Legend of Zelda"))
        assertEquals('#', nav.letterOf("007 GoldenEye"))
        assertEquals('P', nav.letterOf("Pokémon Unbound"))
        nav.games = listOf(g("Advance Wars", "gba"), g("Asterix", "gba"), g("Banjo", "gba"), g("Mario", "gba"), g("Metroid", "gba"), g("Zelda", "gba"))
        nav.openLibrary(nav.libTabs().first())
        nav.sortMode = io.github.emotionalleaves.lumen.ui.SortMode.Name
        fun title() = (nav.libraryItems()[nav.libIndex] as io.github.emotionalleaves.lumen.ui.LibItem.G).game.title
        assertEquals("Advance Wars", title())
        nav.handle(Pad.R2); assertEquals("Banjo", title())
        nav.handle(Pad.R2); assertEquals("Mario", title())
        nav.handle(Pad.R2); assertEquals("Zelda", title())
        nav.handle(Pad.R2); assertEquals("Zelda", title())      // nothing after Z
        nav.handle(Pad.L2); assertEquals("Mario", title())
        keys(Pad.Right)                                         // inside the M group (Metroid)
        nav.handle(Pad.L2); assertEquals("Mario", title())      // back to the start of M first
        nav.handle(Pad.L2); assertEquals("Banjo", title())
    }

    @Test fun favoritesShowOnHome() {
        val games = (1..12).map { g("Game $it", "snes", added = it.toLong()) }
        nav.games = games
        nav.favorites = setOf(games[0].key)   // the oldest game, never played
        assertTrue(nav.homeItems().any { it == HomeItem.GameTile(games[0]) })
    }

    @Test fun newBadgeForRecentlyAddedUnplayedGames() {
        val now = System.currentTimeMillis()
        val fresh = g("Fresh", "snes"); val old = g("Old", "snes"); val firstScan = g("First scan", "snes"); val played = g("Played", "snes")
        nav.firstSeen = mapOf(fresh.key to now - 3600_000, old.key to now - 5L * 24 * 3600_000, firstScan.key to 0L, played.key to now - 60_000)
        nav.lastUsed = mapOf(played.key to now)
        assertEquals("New", nav.badgeFor(fresh))
        assertNull(nav.badgeFor(old))        // more than 3 days ago
        assertNull(nav.badgeFor(firstScan))  // was there on Lumen's first scan
        assertNull(nav.badgeFor(played))     // already played
    }

    @Test fun emulatorChoiceCycles() {
        val game = g("Alpha", "snes")
        nav.games = listOf(game)
        var chosen = "a"
        nav.playerOptions = { listOf("a" to "Snes9x", "b" to "RetroArch") }
        nav.chosenPlayer = { listOf("a" to "Snes9x", "b" to "RetroArch").first { it.first == chosen } }
        keys(Pad.Options, Pad.Down, Pad.Right)
        assertEquals("snes" to "b", fx.preferred)
    }

    @Test fun cleanupAsksBeforeRemoving() {
        nav.openCleanup()
        nav.cleanupItems = listOf(io.github.emotionalleaves.lumen.data.CleanupItem("com.junk", "Junk", null, 10L, null, false, false))
        keys(Pad.Down, Pad.Confirm)
        assertTrue(nav.overlay is Overlay.CleanConfirm)
        keys(Pad.Confirm) // Cancel is the default
        assertTrue(fx.removed.isEmpty())
        keys(Pad.Confirm, Pad.Left, Pad.Confirm)
        assertEquals(listOf("com.junk"), fx.removed)
        keys(Pad.Up, Pad.Confirm)
        assertEquals("Still working on the last one…", nav.toast)
    }

    @Test fun upReachesSearchSettingsAndProfile() {
        keys(Pad.Up)
        assertEquals(Zone.Top, nav.zone)
        keys(Pad.Confirm)
        assertEquals(Screen.Search, nav.screen)
        keys(Pad.Back)
        assertEquals(Screen.Home, nav.screen)
        keys(Pad.Up, Pad.Right, Pad.Confirm)
        assertEquals(Screen.Settings, nav.screen)
        keys(Pad.Back, Pad.Up, Pad.Right, Pad.Right, Pad.Confirm)
        assertEquals(Screen.Profile, nav.screen)
    }

    @Test fun settingsHasSectionsAndSliders() {
        nav.openScreen(Screen.Settings)
        assertFalse(nav.settingsInRows)
        keys(Pad.Down, Pad.Down, Pad.Down) // Sound
        assertEquals(io.github.emotionalleaves.lumen.ui.SettingsCat.Sound, io.github.emotionalleaves.lumen.ui.SettingsCat.entries[nav.settingsCat])
        keys(Pad.Right)
        assertTrue(nav.settingsInRows)
        nav.volume = 0.5f
        keys(Pad.Right)
        assertEquals(0.6f, fx.volumeSet!!, 0.001f)
        keys(Pad.Down, Pad.Back)
        assertFalse(nav.settingsInRows)
        keys(Pad.Back)
        assertEquals(Screen.Home, nav.screen)
    }

    @Test fun surprisePrefersRestedGamesAndNeverRepeats() {
        val now = 100L * 24 * 3600 * 1000
        val fresh = g("Played yesterday", "snes"); val a = g("Forgotten A", "snes"); val b = g("Forgotten B", "gba")
        val used = mapOf(fresh.key to now - 24 * 3600_000L, a.key to now - 30L * 24 * 3600_000)
        repeat(50) { seed ->
            val pick = io.github.emotionalleaves.lumen.ui.surprisePick(listOf(fresh, a, b), used, now, a.key, kotlin.random.Random(seed))
            assertEquals(b, pick) // fresh was played lately, a was the last surprise
        }
        // Everything played lately: still picks something rather than nothing.
        assertEquals(fresh, io.github.emotionalleaves.lumen.ui.surprisePick(listOf(fresh), used, now, fresh.key, kotlin.random.Random(1)))
        assertNull(io.github.emotionalleaves.lumen.ui.surprisePick(emptyList(), used, now, null, kotlin.random.Random(1)))
        // Finished games are skipped while there's anything else to play.
        repeat(20) { seed -> assertEquals(fresh, io.github.emotionalleaves.lumen.ui.surprisePick(listOf(fresh, a, b), emptyMap(), now, null, kotlin.random.Random(seed), finished = setOf(a.key, b.key))) }
        assertEquals(a, io.github.emotionalleaves.lumen.ui.surprisePick(listOf(a), emptyMap(), now, null, kotlin.random.Random(1), finished = setOf(a.key)))
    }

    @Test fun surpriseFromSearchFocusesARandomGameInTheLibrary() {
        nav.games = listOf(g("Metroid Fusion", "gba"), g("Super Mario World", "snes"), g("Mario Kart", "gba"))
        nav.platformNames = mapOf("snes" to "SNES", "gba" to "GBA")
        nav.openScreen(Screen.Search)
        val hits = nav.searchResults()
        assertEquals(io.github.emotionalleaves.lumen.ui.SearchHit.Surprise, hits.last()) // offered on an empty search
        nav.keyboard.reset("random")
        assertEquals(io.github.emotionalleaves.lumen.ui.SearchHit.Surprise, nav.searchResults().first())
        nav.searchInResults = true; nav.searchIndex = 0
        keys(Pad.Confirm)
        assertEquals(Screen.Library, nav.screen)
        val focused = (nav.libraryItems()[nav.libIndex] as io.github.emotionalleaves.lumen.ui.LibItem.G).game
        assertTrue(focused in nav.games)
        assertTrue(nav.toast!!.contains(focused.title))
    }

    @Test fun librarySummarySaysCountPositionAndSort() {
        nav.games = listOf(g("Metroid Fusion", "gba"), g("Mario Kart", "gba"), g("Golden Sun", "gba"))
        nav.platformNames = mapOf("gba" to "GBA")
        nav.openLibrary(io.github.emotionalleaves.lumen.ui.LibTab.Games(null, "All games"))
        assertEquals("3 games  ·  1 of 3  ·  by name", nav.libSummary())
        keys(Pad.Right)
        assertEquals("3 games  ·  2 of 3  ·  by name", nav.libSummary())
        nav.openLibrary(io.github.emotionalleaves.lumen.ui.LibTab.Tools)
        assertTrue(nav.libSummary().contains("Lumen apps"))
        assertFalse(nav.libSummary().contains("by "))
    }

    @Test fun recentTabListsPlayedGamesNewestFirst() {
        val a = g("Alpha", "snes"); val b = g("Bravo", "gba"); val c = g("Charlie", "gba")
        nav.games = listOf(a, b, c)
        assertFalse(io.github.emotionalleaves.lumen.ui.LibTab.Recent in nav.libTabs()) // nothing played yet
        nav.lastUsed = mapOf(a.key to 100L, c.key to 300L)
        val tabs = nav.libTabs()
        assertEquals(io.github.emotionalleaves.lumen.ui.LibTab.Recent, tabs[1]) // right after All games
        assertEquals(listOf(c, a), nav.libraryItems(io.github.emotionalleaves.lumen.ui.LibTab.Recent).map { (it as io.github.emotionalleaves.lumen.ui.LibItem.G).game })
        nav.lastUsed = mapOf(a.key to 500L, c.key to 300L)
        assertEquals(listOf(a, c), nav.libraryItems(io.github.emotionalleaves.lumen.ui.LibTab.Recent).map { (it as io.github.emotionalleaves.lumen.ui.LibItem.G).game })
    }

    @Test fun gameInfoShowsFileFolderAndHistory() {
        val game = io.github.emotionalleaves.lumen.games.Game("/storage/emulated/0/ROMs/gba/Golden Sun.gba", "gba", "Golden Sun", null, "Golden Sun.gba", 0L)
        nav.games = listOf(game); nav.platformNames = mapOf("gba" to "GBA")
        val now = 10L * 24 * 3600_000
        nav.lastUsed = mapOf(game.key to now - 3600_000)
        nav.playTime = mapOf(game.key to 90 * 60_000L)
        val info = nav.gameInfo(game, now).toMap()
        assertEquals("GBA", info["System"])
        assertEquals("Golden Sun.gba", info["File"])
        assertEquals("/storage/emulated/0/ROMs/gba", info["Folder"])
        assertEquals("1 h 30 min", info["Play time"])
        assertEquals("1 h ago", info["Last played"])
        // Reached from the game's Options menu, and B goes back to that menu.
        nav.openLibrary(io.github.emotionalleaves.lumen.ui.LibTab.Games(null, "All games"))
        keys(Pad.Options)
        nav.menuIndex = nav.gameActions(game).indexOf(io.github.emotionalleaves.lumen.ui.GameAction.Info)
        keys(Pad.Confirm)
        assertTrue(nav.overlay is Overlay.GameInfo)
        keys(Pad.Back)
        assertTrue(nav.overlay is Overlay.GameMenu)
    }

    @Test fun fileSizesReadNaturally() {
        assertEquals("512 bytes", io.github.emotionalleaves.lumen.ui.sizeText(512))
        assertEquals("740 KB", io.github.emotionalleaves.lumen.ui.sizeText(740 * 1024L))
        assertEquals("12.4 MB", io.github.emotionalleaves.lumen.ui.sizeText((12.4 * 1024 * 1024).toLong()))
        assertEquals("1.6 GB", io.github.emotionalleaves.lumen.ui.sizeText((1.6 * 1024 * 1024 * 1024).toLong()))
    }

    @Test fun launchTipTeachesTheGameMenuThenStops() {
        fun tip(root: Boolean, menu: Boolean, ra: Boolean, shown: Int) = io.github.emotionalleaves.lumen.ui.launchTip(root, menu, ra, shown)
        assertTrue(tip(true, true, true, 0)!!.contains("both sticks"))
        assertTrue(tip(false, true, true, 0)!!.contains("Start + Select")) // no root: RetroArch's own menu
        assertNull(tip(false, false, false, 0))                            // nothing useful to say
        assertNull(tip(true, true, true, io.github.emotionalleaves.lumen.ui.LAUNCH_TIPS)) // learned by now
    }

    @Test fun multiDiscGamesAreOneGameWithADiscPicker() {
        val S = io.github.emotionalleaves.lumen.games.GameScanner
        fun rom(name: String, dir: String = "/r/psx") = io.github.emotionalleaves.lumen.games.Game("$dir/$name", "psx", S.cleanTitle(name.substringBeforeLast('.')).first, null, name, 0L)
        val grouped = S.groupDiscs(listOf(
            rom("Crash Bandicoot (USA).cue"),
            rom("Final Fantasy VII (USA) (Disc 2).cue"), rom("Final Fantasy VII (USA) (Disc 1).cue"), rom("Final Fantasy VII (USA) (Disc 3).cue"),
            rom("Metal Gear Solid (USA) (Disc 1).chd"), rom("Metal Gear Solid (USA) (Disc 2).chd"),
            rom("Lone (Disc 1).cue"),
            rom("Final Fantasy VII (USA) (Disc 1).cue", "/r/other"), // another folder: its own game
        ))
        assertEquals(listOf("Crash Bandicoot", "Final Fantasy VII", "Metal Gear Solid", "Lone", "Final Fantasy VII"), grouped.map { it.title })
        val ff = grouped[1]
        assertEquals("Final Fantasy VII (USA) (Disc 1).cue", ff.fileName)
        assertEquals(listOf(1, 2, 3), ff.discs.map { S.discNumber(it)!! })
        assertTrue(grouped[3].discs.isEmpty() && grouped[4].discs.isEmpty())

        nav.games = listOf(ff)
        assertTrue(io.github.emotionalleaves.lumen.ui.GameAction.Disc in nav.gameActions(ff))
        assertEquals(ff.path, nav.discPath(ff))
        nav.openLibrary(io.github.emotionalleaves.lumen.ui.LibTab.Games(null, "All games"))
        keys(Pad.Options)
        nav.menuIndex = nav.gameActions(ff).indexOf(io.github.emotionalleaves.lumen.ui.GameAction.Disc)
        keys(Pad.Right)
        assertTrue(nav.discPath(ff).endsWith("(Disc 2).cue"))
        keys(Pad.Left, Pad.Left)
        assertTrue(nav.discPath(ff).endsWith("(Disc 3).cue")) // wraps around
        assertFalse(io.github.emotionalleaves.lumen.ui.GameAction.Disc in nav.gameActions(grouped[0]))
    }

    @Test fun tabsOpenedFromHomeMatchTheTabListForUnnamedSystems() {
        val game = g("Wipeout", "psx")
        nav.games = listOf(game, g("Tekken", "psx")); nav.platformNames = emptyMap()
        nav.surprise()
        assertTrue(nav.libTab in nav.libTabs())
        val at = nav.libTabs().indexOf(nav.libTab)
        keys(Pad.R1)
        assertEquals(nav.libTabs()[at + 1], nav.libTab) // L1/R1 carry on from the right place
    }

    @Test fun searchStaysQuickWithABigLibrary() {
        val words = listOf("Super", "Mario", "Zelda", "Legend", "Kart", "Final", "Fantasy", "Sonic", "Metroid", "Pokemon", "Dragon", "Quest", "Star", "Fox", "Castle", "Vania")
        val r = kotlin.random.Random(3)
        nav.games = (0 until 6000).map { i -> g((0 until 3).joinToString(" ") { words[r.nextInt(words.size)] } + " $i", listOf("snes", "gba", "nes", "psx", "genesis")[i % 5]) }
        nav.platformNames = mapOf("snes" to "SNES")
        nav.openScreen(Screen.Search)
        for (q in listOf("", "m", "ma", "mar")) { nav.keyboard.reset(q); nav.searchResults() } // warm up
        val t = System.nanoTime()
        for (q in listOf("", "z", "ze", "zel", "zeld", "zelda")) { nav.keyboard.reset(q); nav.searchResults() }
        val ms = (System.nanoTime() - t) / 1_000_000
        println("PERF search 6 queries: $ms ms")
        assertTrue("Searching 6000 games got slow: $ms ms for 6 letters", ms < 1500)
        val t2 = System.nanoTime()
        repeat(20) { nav.libraryItems(); nav.libSummary(); nav.visibleGames() }
        println("PERF library x20: ${(System.nanoTime() - t2) / 1_000_000} ms")
    }

    @Test fun newGamesAreAnnouncedByName() {
        fun text(vararg names: String) = io.github.emotionalleaves.lumen.ui.newGamesText(names.map { g(it, "gba") })
        assertNull(text())
        assertEquals("New: Golden Sun", text("Golden Sun"))
        assertEquals("New: Golden Sun and Advance Wars", text("Golden Sun", "Advance Wars"))
        assertEquals("3 new games, like Golden Sun", text("Golden Sun", "Advance Wars", "F-Zero"))
    }

    @Test fun notPlayedYetSortPutsTheBacklogFirst() {
        val old = g("Old played", "gba"); val recent = g("Recently played", "gba")
        val newUnplayed = g("New unplayed", "gba").copy(added = 200L); val oldUnplayed = g("Old unplayed", "gba").copy(added = 100L)
        nav.games = listOf(old, recent, newUnplayed, oldUnplayed)
        nav.lastUsed = mapOf(old.key to 10L, recent.key to 500L)
        nav.sortMode = io.github.emotionalleaves.lumen.ui.SortMode.Unplayed
        assertEquals(listOf(newUnplayed, oldUnplayed, old, recent), nav.sortGames(nav.games))
    }

    @Test fun sortChoiceIsSavedForNextTime() {
        nav.games = listOf(g("Alpha", "gba"), g("Bravo", "gba"))
        nav.openLibrary(io.github.emotionalleaves.lumen.ui.LibTab.Games(null, "All games"))
        keys(Pad.Alt)
        assertEquals(listOf(nav.sortMode), fx.sorts)
        assertTrue(nav.sortMode != io.github.emotionalleaves.lumen.ui.SortMode.Name)
    }

    @Test fun libraryTileReturnsToTheLastTab() {
        nav.games = listOf(g("Alpha", "gba"), g("Bravo", "snes")); nav.platformNames = mapOf("gba" to "GBA", "snes" to "SNES")
        nav.openLibrary(io.github.emotionalleaves.lumen.ui.LibTab.Games(null, "All games"))
        keys(Pad.R1)
        val tab = nav.libTab
        assertEquals("GBA", tab.label)
        keys(Pad.Back)
        assertEquals(Screen.Home, nav.screen)
        val i = nav.homeItems().indexOf(HomeItem.LibraryTile)
        assertTrue(i >= 0)
        nav.homeIndex = i
        keys(Pad.Confirm)
        assertEquals(Screen.Library, nav.screen)
        assertEquals(tab, nav.libTab)
    }

    @Test fun steamGamesNotDownloadedArentSurprisesOrNew() {
        val owned = io.github.emotionalleaves.lumen.games.Game(io.github.emotionalleaves.lumen.games.PcGames.runUri("steam", "1"), "steam", "Big Game", "not installed", "1", 0L)
        val installed = owned.copy(path = io.github.emotionalleaves.lumen.games.PcGames.runUri("steam", "2"), title = "Ready Game", region = null, fileName = "2")
        assertTrue(io.github.emotionalleaves.lumen.ui.notDownloaded(owned))
        assertFalse(io.github.emotionalleaves.lumen.ui.notDownloaded(installed))
        repeat(20) { seed -> assertEquals(installed, io.github.emotionalleaves.lumen.ui.surprisePick(listOf(owned, installed), emptyMap(), 0L, null, kotlin.random.Random(seed))) }
        nav.firstSeen = mapOf(owned.key to System.currentTimeMillis(), installed.key to System.currentTimeMillis())
        assertNull(nav.badgeFor(owned))
        assertEquals("New", nav.badgeFor(installed))
    }

    @Test fun idleScreenDimsAndTheFirstPressOnlyWakesIt() {
        nav.games = listOf(g("Alpha", "gba"))
        val t0 = nav.lastInput
        nav.checkIdle(t0 + 60_000)
        assertFalse(nav.dimmed)
        nav.checkIdle(t0 + io.github.emotionalleaves.lumen.ui.IDLE_DIM_MS)
        assertTrue(nav.dimmed)
        val screen = nav.screen
        keys(Pad.Confirm)
        assertFalse(nav.dimmed)
        assertEquals(screen, nav.screen) // the wake-up press did nothing else
        nav.overlay = Overlay.Quick
        nav.checkIdle(nav.lastInput + io.github.emotionalleaves.lumen.ui.IDLE_DIM_MS * 2)
        assertFalse(nav.dimmed) // not over an open menu
    }

    @Test fun homeSuggestsWellKnownGamesYouHaventPlayed() {
        val f = listOf("src/main/assets/popularity.dat", "app/src/main/assets/popularity.dat").map { java.io.File(it) }.first { it.isFile }
        f.inputStream().use { io.github.emotionalleaves.lumen.games.Popularity.load(it) }
        nav.popularityReady = true
        val hack = g("Pokemon Unbound", "gba"); val famous = g("Super Mario World", "snes"); val played = g("Golden Sun", "gba")
        nav.games = listOf(hack, famous, played) + (1..8).map { g("Played $it", "nes") }
        nav.lastUsed = (listOf(played) + nav.games.filter { it.title.startsWith("Played") }).associate { it.key to 1000L }
        val home = nav.homeItems().filterIsInstance<HomeItem.GameTile>().map { it.game }
        assertTrue("Super Mario World should be suggested", famous in home) // even with a long recent list
        assertEquals("Top pick", nav.badgeFor(famous))
        assertNull(nav.badgeFor(hack))   // unknown games aren't called top picks
        assertNull(nav.badgeFor(played))
    }

    @Test fun duplicateGamesBecomeOneWithAVersionPicker() {
        val S = io.github.emotionalleaves.lumen.games.GameScanner
        fun rom(name: String, dir: String) = io.github.emotionalleaves.lumen.games.Game("$dir/$name", "gba", S.cleanTitle(name.substringBeforeLast('.')).first, null, name, 0L)
        val eu = rom("Pokemon - Emerald Version (Europe).gba", "/sd/ROMs/gba")
        val us = rom("Pokemon - Emerald Version (USA, Europe).gba", "/sd/ROMs/gba")
        val copy = rom("Pokemon - Emerald Version (USA, Europe).gba", "/sd/Download")
        val beta = rom("Pokemon - Emerald Version (USA) (Beta).gba", "/sd/ROMs/gba")
        val other = rom("Golden Sun (USA).gba", "/sd/ROMs/gba")
        val out = S.groupVersions(listOf(eu, us, copy, beta, other), emptyMap())
        assertEquals(2, out.size)
        val emerald = out.first { it.title.startsWith("Pokemon") }
        assertEquals(us.path, emerald.path)            // USA first, never the beta
        assertEquals(4, emerald.versions.size)
        // The one you played last stays the one shown (it keeps your play history).
        assertEquals(eu.path, S.groupVersions(listOf(eu, us, copy, beta), mapOf(eu.key to 5L))[0].path)

        nav.games = out
        assertTrue(io.github.emotionalleaves.lumen.ui.GameAction.Version in nav.gameActions(emerald))
        assertFalse(io.github.emotionalleaves.lumen.ui.GameAction.Version in nav.gameActions(out.first { it.title.startsWith("Golden") }))
        assertEquals(us.path, nav.launchPath(emerald))
        nav.openLibrary(io.github.emotionalleaves.lumen.ui.LibTab.Games(null, "All games"))
        nav.libIndex = nav.libraryItems().indexOfFirst { (it as? io.github.emotionalleaves.lumen.ui.LibItem.G)?.game == emerald }
        keys(Pad.Options)
        nav.menuIndex = nav.gameActions(emerald).indexOf(io.github.emotionalleaves.lumen.ui.GameAction.Version)
        keys(Pad.Right)
        assertEquals(emerald.versions[1], nav.launchPath(emerald))
        // Two copies with the same name say which folder they're in.
        val names = emerald.versions.indices.map { nav.versionName(emerald, it) }
        assertTrue(names.toString(), names.any { it.contains("(in Download)") })
        assertEquals("USA, Europe, GBA", S.versionLabel("Pokemon - Emerald Version (USA, Europe).gba"))
    }

    @Test fun findsGamesInDeeperFoldersAndMoreFolderNames() {
        val root = kotlin.io.path.createTempDirectory("roms").toFile()
        val deep = java.io.File(root, "psx/RPG/Final Fantasy VII").apply { mkdirs() }
        java.io.File(deep, "Final Fantasy VII (USA) (Disc 1).chd").writeText("x")
        java.io.File(root, "psx/Crash Bandicoot (USA).chd").writeText("x")
        val platforms = io.github.emotionalleaves.lumen.games.Platforms(java.io.File("src/main/assets/platforms.json").readText())
        val scanner = io.github.emotionalleaves.lumen.games.GameScanner(platforms)
        val games = scanner.scan(scanner.folders(listOf(root)))
        assertEquals(listOf("Crash Bandicoot", "Final Fantasy VII"), games.map { it.title })
        assertEquals("genesis", platforms.forFolder("Sega - Mega Drive - Genesis")?.id)
        assertEquals("gamegear", platforms.forFolder("gg")?.id)
        assertEquals("psx", platforms.forFolder("Sony - PlayStation")?.id)
    }

    @Test fun libraryCheckExplainsMissingAndMergedGames() {
        val root = kotlin.io.path.createTempDirectory("roms").toFile()
        java.io.File(root, "gba").mkdirs(); java.io.File(root, "gba/Golden Sun (USA).gba").writeText("x")
        java.io.File(root, "gba/Mother 3 (Japan).rar").writeText("x")       // not a type the GBA emulators open
        java.io.File(root, "segamd").mkdirs()                               // a folder name Lumen doesn't know
        java.io.File(root, "segamd/Sonic (USA).zip").writeText("x"); java.io.File(root, "segamd/Streets of Rage (USA).zip").writeText("x")
        val platforms = io.github.emotionalleaves.lumen.games.Platforms(java.io.File("src/main/assets/platforms.json").readText())
        val scanner = io.github.emotionalleaves.lumen.games.GameScanner(platforms)
        scanner.scan(scanner.folders(listOf(root)))
        scanner.discover(listOf(root))
        assertEquals(mapOf(".rar" to 1), scanner.skipped["gba"])
        assertEquals(listOf(java.io.File(root, "segamd").absolutePath to 2), scanner.unknownFolders)
        val line = io.github.emotionalleaves.lumen.ui.systemCheck(io.github.emotionalleaves.lumen.games.SystemFiles("gba", "GBA", 4, 0, 2), mapOf(".rar" to 1))
        assertEquals("4 games  ·  2 duplicates merged  ·  1 file skipped: .rar ×1 (not a type its emulators open)", line)
    }

    @Test fun searchTypesAndFindsGames() {
        nav.games = listOf(g("Metroid Fusion", "gba"), g("Mario Kart", "gba"))
        nav.openScreen(Screen.Search)
        // Row 1 starts at "q": move to "m" on the bottom letter row (z x c v b n m).
        keys(Pad.Down, Pad.Down, Pad.Right, Pad.Right, Pad.Right, Pad.Right, Pad.Right, Pad.Right, Pad.Confirm)
        assertEquals("m", nav.keyboard.text)
        assertEquals(2, nav.searchResults().count { it is io.github.emotionalleaves.lumen.ui.SearchHit.Lib && it.item is io.github.emotionalleaves.lumen.ui.LibItem.G })
        keys(Pad.Menu) // jump to the results
        assertTrue(nav.searchInResults)
        keys(Pad.Confirm)
        assertEquals(listOf("Mario Kart"), fx.gamesLaunched) // both start with "m"; the shorter name ranks first
    }

    @Test fun hubSitsUnderPlay() {
        val game = g("Alpha", "snes")
        nav.games = listOf(game, g("Beta", "snes")) // two, so the card is "More SNES games" (one alone gets "Missing")
        keys(Pad.Down, Pad.Down)
        assertEquals(Zone.Hub, nav.zone)
        keys(Pad.Confirm)
        assertEquals(Screen.Library, nav.screen)
        assertEquals(io.github.emotionalleaves.lumen.ui.LibTab.Games("snes", "SNES".takeIf { false } ?: "SNES".let { nav.systemName(game) }), nav.libTab)
    }

    @Test fun selectSortsTheLibrary() {
        nav.games = listOf(g("Alpha", "snes", added = 1), g("Beta", "snes", added = 5))
        nav.openLibrary(nav.libTabs().first())
        assertEquals("Alpha", (nav.libraryItems()[0] as io.github.emotionalleaves.lumen.ui.LibItem.G).game.title)
        keys(Pad.Alt, Pad.Alt) // Recently played, then Recently added
        assertEquals(io.github.emotionalleaves.lumen.ui.SortMode.Added, nav.sortMode)
        assertEquals("Beta", (nav.libraryItems()[0] as io.github.emotionalleaves.lumen.ui.LibItem.G).game.title)
    }

    @Test fun wifiAsksForAPassword() {
        nav.rootAvailable = true
        nav.openScreen(Screen.Wifi)
        nav.wifiNetworks = listOf(io.github.emotionalleaves.lumen.data.WifiNetwork("Home", 80, "wpa2"))
        keys(Pad.Down, Pad.Confirm)
        assertTrue(nav.overlay is Overlay.Keys)
        keys(Pad.Confirm, Pad.Menu) // types "q", then finishes
        assertEquals("Home" to "q", fx.wifiConnect)
    }

    @Test fun returnToGameShowsAfterPlaying() {
        nav.nowPlaying = "Alpha"
        assertEquals(QuickCard.Resume, nav.quickCards()[0])
        assertEquals(QuickCard.GameSettings, nav.quickCards()[1])
        keys(Pad.Menu, Pad.Confirm)
        assertEquals(1, fx.resumed)
        keys(Pad.Menu, Pad.Right, Pad.Confirm)
        assertEquals(1, fx.gameMenus)
    }

    @Test fun noEmulatorOffersSetup() {
        val game = g("Alpha", "snes")
        nav.offerEmulator(game)
        assertTrue(nav.overlay is Overlay.GetEmulator)
        keys(Pad.Confirm)
        assertEquals("Alpha", fx.setUpFor)
    }

    @Test fun failedLaunchOffersFixes() {
        val game = g("Alpha", "snes")
        nav.launchFailed(game, "RetroArch", "hint")
        assertTrue(nav.overlay is Overlay.LaunchFailed)
        keys(Pad.Down, Pad.Down, Pad.Confirm)
        assertEquals("Alpha", fx.setUpFor)
    }

    @Test fun favoritesGetATab() {
        val a = g("Alpha", "snes"); val b = g("Beta", "gba")
        nav.games = listOf(a, b)
        nav.openLibrary(nav.libTabs().first())
        keys(Pad.Options, Pad.Down, Pad.Down, Pad.Confirm) // Play, Emulator, Favorite
        assertEquals(setOf(a.key), nav.favorites)
        assertEquals(io.github.emotionalleaves.lumen.ui.LibTab.Favorites, nav.libTabs()[1])
        assertEquals(listOf<Any>(io.github.emotionalleaves.lumen.ui.LibItem.G(a)), nav.libraryItems(io.github.emotionalleaves.lumen.ui.LibTab.Favorites))
    }

    @Test fun lumenAppsOpenFromTheLibrary() {
        nav.openLibrary(io.github.emotionalleaves.lumen.ui.LibTab.Tools)
        assertEquals(io.github.emotionalleaves.lumen.ui.Tool.entries.size, nav.libraryItems().size)
        keys(Pad.Confirm)
        assertEquals(Screen.Monitor, nav.screen)
        keys(Pad.Back)
        assertEquals(Screen.Library, nav.screen)
        assertEquals(io.github.emotionalleaves.lumen.ui.LibTab.Tools, nav.libTab)
    }

    @Test fun backupsRestoreOnlyAfterConfirming() {
        nav.rootAvailable = true
        nav.openScreen(Screen.Backup)
        keys(Pad.Confirm)
        assertEquals(1, fx.backedUp)
        nav.backupBusy = false
        nav.backups = listOf(io.github.emotionalleaves.lumen.data.Backup("/b/1.tar.gz", 1L, 10L))
        keys(Pad.Down, Pad.Down, Pad.Confirm)
        assertTrue(nav.overlay is Overlay.RestoreConfirm)
        keys(Pad.Confirm) // Cancel is the default
        assertTrue(fx.restored.isEmpty())
        keys(Pad.Confirm, Pad.Left, Pad.Confirm)
        assertEquals(listOf("/b/1.tar.gz"), fx.restored)
    }

    @Test fun quickMenuAdjustsVolume() {
        nav.volume = 0.5f
        keys(Pad.Menu, Pad.Right) // Power, then Volume
        assertEquals(QuickCard.Volume, nav.quickCards()[nav.quickIndex])
        keys(Pad.Up)
        assertEquals(0.6f, fx.volumeSet!!, 0.001f)
        keys(Pad.Confirm) // mute
        assertEquals(0f, fx.volumeSet!!, 0.001f)
        keys(Pad.Confirm) // unmute
        assertEquals(0.6f, fx.volumeSet!!, 0.001f)
    }

    @Test fun clipsPlayInsteadOfOpening() {
        nav.openScreen(Screen.Captures)
        nav.captures = listOf("/c/clip.mp4")
        keys(Pad.Confirm)
        assertEquals(listOf("/c/clip.mp4"), fx.played)
        assertFalse(nav.captureOpen)
    }

    @Test fun capturesGalleryViewsAndDeletes() {
        nav.openScreen(Screen.Captures)
        nav.captures = listOf("/c/1.png", "/c/2.png", "/c/3.png")
        keys(Pad.Right, Pad.Confirm)
        assertTrue(nav.captureOpen)
        keys(Pad.Options)
        assertEquals(listOf("/c/2.png"), fx.deletedCaptures)
        assertEquals(listOf("/c/1.png", "/c/3.png"), nav.captures)
        keys(Pad.Back, Pad.Back)
        assertEquals(Screen.Home, nav.screen)
    }

    @Test fun anyPressSkipsTheIntro() {
        nav.showIntro = true
        keys(Pad.Confirm)
        assertFalse(nav.showIntro)
        assertTrue(fx.launched.isEmpty())
    }
}

class LogicTest {
    @Test fun esdeGamelist() {
        val xml = """<?xml version="1.0"?>
<gameList>
  <game>
    <path>./Metroid Prime (USA).rvz</path>
    <name>Metroid Prime</name>
    <playcount>4</playcount>
    <lastplayed>20261210T201502</lastplayed>
  </game>
  <game><path>./Never.iso</path><name>Zelda &amp; Friends</name></game>
</gameList>"""
        val games = io.github.emotionalleaves.lumen.data.EsDe.parseGamelist("gc", xml)
        assertEquals(2, games.size)
        assertEquals("Metroid Prime", games[0].name)
        assertEquals(4, games[0].playCount)
        assertTrue(games[0].lastPlayed > 0)
        assertEquals("Zelda & Friends", games[1].name)
        assertEquals(0L, games[1].lastPlayed)
        assertEquals("GameCube", io.github.emotionalleaves.lumen.data.EsDe.systemName("gc"))
    }

    @Test fun classifier() {
        assertEquals(Kind.Frontend, Classifier.classify("org.es_de.frontend", "ES-DE", false, -1))
        assertEquals(Kind.Frontend, Classifier.classify("org.es_de.frontend.galaxy", "ES-DE", false, -1))
        assertEquals(Kind.Emulator, Classifier.classify("com.retroarch.aarch64", "RetroArch", false, -1))
        assertEquals(Kind.Emulator, Classifier.classify("xyz.aethersx2.android", "NetherSX2", false, -1))
        assertEquals(Kind.Game, Classifier.classify("com.foo", "Foo", true, 0))
        assertEquals(Kind.Media, Classifier.classify("com.netflix.mediaclient", "Netflix", false, -1))
        assertEquals(Kind.App, Classifier.classify("com.android.chrome", "Chrome", false, -1))
    }

    @Test fun whatsNewPicksTheRightVersions() {
        val log = "# Changelog\n\n## v3.2.0\n- New thing\n  - detail\n\n## v3.1.0\n- Older thing\n\n## v3.0.0\n- First\n"
        val items = Updater.whatsNew(log, since = "3.0.0", current = "3.2.0")
        assertEquals(listOf("3.2.0" to "New thing", "3.2.0" to "detail", "3.1.0" to "Older thing"), items)
        assertTrue(Updater.whatsNew(log, "3.2.0", "3.2.0").isEmpty())
    }

    @Test fun monitorParsesKernelReadings() {
        val out = """300000
1804800
2841600
@@
cpu-0-0-usr 41200
cpu-1-3-usr 48900
gpuss-0-usr 39100
battery 31000
xo-therm 35
@@
42
@@
587000000
@@
-850000
4012000
@@
3200
@@
MemTotal:        7864320 kB
MemFree:          302104 kB
MemAvailable:    3932160 kB"""
        val v = io.github.emotionalleaves.lumen.data.Monitor.parse(out)
        assertEquals(listOf(300, 1804, 2841), v.cpuMhz)
        assertEquals(48.9f, v.cpuTemp!!, 0.01f)
        assertEquals(39.1f, v.gpuTemp!!, 0.01f)
        assertEquals(31f, v.batteryTemp!!, 0.01f)
        assertEquals(42, v.gpuLoad); assertEquals(587, v.gpuMhz)
        assertEquals(3.41f, v.watts!!, 0.02f)
        assertEquals(3200, v.fanRpm)
        assertEquals(3840, v.memUsedMb); assertEquals(7680, v.memTotalMb)
    }

    @Test fun versions() {
        assertTrue(Updater.isNewer("3.0.1", "3.0.0"))
        assertTrue(Updater.isNewer("3.10.0", "3.9.9"))
        assertFalse(Updater.isNewer("3.0.0", "3.0.0"))
        assertFalse(Updater.isNewer("2.63.0", "3.0.0"))
        assertEquals("Faster tiles", Updater.summary("## What's new\n- Faster tiles\n**Install:** blah"))
    }

    @Test fun stickFiresOncePerPushAndRemembersHolding() {
        val s = StickState()
        assertEquals(listOf(Pad.Right), s.update(0.9f, 0f))
        assertEquals(emptyList<Pad>(), s.update(0.95f, 0f))
        assertEquals(Pad.Right, s.held())
        assertEquals(emptyList<Pad>(), s.update(0.1f, 0f))
        assertNull(s.held())
        assertEquals(listOf(Pad.Up), s.update(0f, -1f))
    }

    @Test fun foregroundParsing() {
        val dump = "    topResumedActivity=ActivityRecord{6f3e2a1 u0 org.dolphinemu.dolphinemu/.ui.main.MainActivity t42}\n"
        assertEquals("org.dolphinemu.dolphinemu", Root.parseForeground(dump))
        assertEquals("com.retroarch.aarch64", Root.parseForeground("mResumedActivity: ActivityRecord{a1 u10 com.retroarch.aarch64/com.retroarch.browser.retroactivity.RetroActivityFuture t3}"))
        assertNull(Root.parseForeground("nothing here"))
    }

    @Test fun governorChoice() {
        val avail = listOf("schedutil", "performance", "powersave")
        assertEquals("performance", Root.governorFor(PerfMode.Performance, avail))
        assertEquals("powersave", Root.governorFor(PerfMode.Battery, avail))
        assertEquals("schedutil", Root.governorFor(PerfMode.Balanced, avail))
        assertNull(Root.governorFor(PerfMode.Default, avail))
        assertNull(Root.governorFor(PerfMode.Performance, listOf("schedutil")))
    }

    @Test fun batteryCareScript() {
        val s = Root.batteryScript(95)
        assertTrue(s.contains("echo 95 > \$B/charge_control_end_threshold"))
        assertTrue(s.contains("-ge 95 ]")); assertTrue(s.contains("-le 93 ]"))
        assertTrue(s.contains("input_suspend charging_enabled battery_charging_enabled"))
    }

    /** Every root script Lumen writes must at least be valid shell. */
    @Test fun rootScriptsAreValidShell() {
        listOf(
            Root.batteryScript(95), Root.batteryScript(80),
            Root.comboScript(Combo.SelectStart, "a/.B", capture = true), Root.comboScript(Combo.HomeButton, "a/.B", capture = false),
            Root.comboScript(Combo.Off, "a/.B", capture = true, gameMenu = true),
            io.github.emotionalleaves.lumen.data.Backups.backupCommand("/x/out.tar.gz", listOf("/storage/emulated/0/ROMs/snes")),
            io.github.emotionalleaves.lumen.data.Backups.restoreCommand("/x/out.tar.gz"),
            "set -- x\n" + java.io.File("src/main/assets/reinstall-emulator.sh").readText(),
        ).forEach { script ->
            val f = java.io.File.createTempFile("lumen", ".sh").apply { writeText(script) }
            val p = ProcessBuilder("sh", "-n", f.absolutePath).redirectErrorStream(true).start()
            val out = p.inputStream.bufferedReader().readText()
            assertEquals("shell syntax: $out", 0, p.waitFor())
        }
    }

    @Test fun chargeLimitDefaultsTo95AndCycles() {
        val nav = Nav(FakeFx())
        assertEquals(95, nav.settings.chargeLimit)
        nav.rootAvailable = true
        nav.changeSetting(io.github.emotionalleaves.lumen.ui.SettingRow.ChargeLimit, 1)
        assertEquals(0, nav.settings.chargeLimit) // wraps round to Off
        nav.changeSetting(io.github.emotionalleaves.lumen.ui.SettingRow.ChargeLimit, -1)
        assertEquals(95, nav.settings.chargeLimit)
    }

    @Test fun comboScriptWatchesTheRightButtons() {
        val s = Root.comboScript(Combo.SelectStart, "pkg/.MainActivity")
        assertTrue(s.contains("BTN_SELECT")); assertTrue(s.contains("[ \$sel = 1 ] && [ \$sta = 1 ]"))
        assertTrue(s.contains("am start -n pkg/.MainActivity"))
        assertTrue(Root.comboScript(Combo.HomeButton, "x").contains("[ \$mode = 1 ]"))
        val cap = Root.comboScript(Combo.Off, "x", capture = true)
        assertTrue(cap.contains("BTN_TR")); assertTrue(cap.contains("screencap -p"))
        assertTrue(cap.contains("BTN_TL")); assertTrue(cap.contains("screenrecord --bit-rate")); assertTrue(cap.contains("kill -INT"))
        val menu = Root.comboScript(Combo.Off, "pkg/.MainActivity", gameMenu = true)
        assertTrue(menu.contains("BTN_THUMBL")); assertTrue(menu.contains("am start -n pkg/.GameMenuActivity"))
        assertTrue(cap.contains("if true && [ \$sel = 1 ] && [ \$r1 = 1 ]"))
        assertTrue(Root.comboScript(Combo.Off, "x", capture = false).contains("if false && [ \$sel = 1 ]"))
    }

    @Test fun tintPrefersTheSaturatedColor() {
        val red = 0xFFE02020.toInt(); val white = 0xFFFFFFFF.toInt(); val clear = 0x00000000
        val px = IntArray(256) { when { it < 40 -> red; it < 200 -> white; else -> clear } }
        val t = TintPicker.pick(px)!!
        val r = (t shr 16) and 0xFF; val g = (t shr 8) and 0xFF
        assertTrue("red should dominate", r > g * 2)
        assertNull(TintPicker.pick(IntArray(16) { white }))
    }
}
