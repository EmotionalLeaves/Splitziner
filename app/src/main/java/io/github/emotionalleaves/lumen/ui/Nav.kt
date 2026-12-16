package io.github.emotionalleaves.lumen.ui

import kotlin.math.roundToInt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.emotionalleaves.lumen.data.AppEntry
import io.github.emotionalleaves.lumen.data.CleanupItem
import io.github.emotionalleaves.lumen.data.Storage
import io.github.emotionalleaves.lumen.data.Combo
import io.github.emotionalleaves.lumen.data.EsGame
import io.github.emotionalleaves.lumen.data.Kind
import io.github.emotionalleaves.lumen.data.PerfMode
import io.github.emotionalleaves.lumen.data.Settings
import io.github.emotionalleaves.lumen.games.Game
import io.github.emotionalleaves.lumen.input.Pad
import io.github.emotionalleaves.lumen.update.UpdateInfo

enum class Tab(val label: String) { Games("Games"), Media("Media") }
/** Lumen's own built-in apps. */
enum class Tool(val label: String, val blurb: String) {
    Monitor("Device monitor", "Live CPU, GPU, temperature, memory, battery draw and fan"),
    Bios("BIOS check", "What your systems still need, found and put in place"),
    Backup("Save backup", "Every emulator's saves in one backup, and restore"),
    Files("Game files", "Sort loose ROMs, space per system, delete games"),
    Steam("Steam & PC games", "Your Steam, Epic and GOG games, downloaded and run on this device by GameNative"),
    GeForceNow("GeForce NOW", "NVIDIA's cloud gaming: PC games streamed over the internet"),
    Boosteroid("Boosteroid", "Boosteroid cloud gaming: PC games streamed over the internet"),
}

enum class Screen { Monitor, Bios, Backup, Files, Captures, Home, Library, Settings, ControllerTest, Cleanup, Search, Profile, Wifi, Bluetooth }
enum class Zone { Top, Row, Actions, Hub }
enum class TopItem(val label: String) { Search("Search"), Settings("Settings"), Profile("Profile") }
enum class SortMode(val label: String) { Name("Name"), Recent("Recently played"), Added("Recently added"), MostPlayed("Most played"), Unplayed("Not played yet"), Popular("Most popular"), Biggest("Biggest first") }

/** Settings sections, in the order shown down the left side. */
enum class SettingsCat(val label: String, val rows: List<SettingRow>) {
    Games("Games and emulators", listOf(SettingRow.Games, SettingRow.SetupEmus, SettingRow.Reinstall, SettingRow.LastLaunch, SettingRow.AddFolder, SettingRow.BoxArt, SettingRow.ArtNow, SettingRow.EsDe)),
    Home("Home screen", listOf(SettingRow.SetHome, SettingRow.Intro, SettingRow.Unhide)),
    Controllers("Controllers", listOf(SettingRow.Layout, SettingRow.EmuButtons, SettingRow.Haptics, SettingRow.GameMenu, SettingRow.Capture, SettingRow.Combo, SettingRow.Test)),
    Sound("Sound", listOf(SettingRow.Volume, SettingRow.Sounds, SettingRow.HomeMusic)),
    Screen("Screen", listOf(SettingRow.Brightness, SettingRow.LcdFilters, SettingRow.Snappy, SettingRow.AndroidTheme, SettingRow.Bars)),
    Network("Network", listOf(SettingRow.Wifi, SettingRow.Bluetooth)),
    Power("Power and performance", listOf(SettingRow.Battery, SettingRow.ChargeLimit, SettingRow.GameBoost, SettingRow.Quiet, SettingRow.HomePerf)),
    Storage("Storage", listOf(SettingRow.StorageInfo, SettingRow.GameSpace, SettingRow.LumenData, SettingRow.Cleanup)),
    System("System", listOf(SettingRow.WhatsNew, SettingRow.Updates, SettingRow.RootAccess, SettingRow.Handheld, SettingRow.AndroidSettings, SettingRow.About)),
}

/** A row in Settings: a fixed setting, or the emulator used for one system. */
sealed interface SettingItem {
    data class Row(val row: SettingRow) : SettingItem
    data class Emu(val platform: String) : SettingItem
}

enum class KbPurpose { WifiPassword, ProfileName, GameNote, GameName, ListName, ListRename }

/** Whether Lumen sets this emulator's face buttons to match the Retroid's Retro or Xbox style (see StandaloneControls). */
fun lumenSetsButtons(pkg: String): Boolean = pkg.startsWith("com.retroarch") ||
    pkg in io.github.emotionalleaves.lumen.games.StandaloneControls.PPSSPP_PACKAGES ||
    io.github.emotionalleaves.lumen.games.StandaloneControls.isDolphin(pkg) ||
    io.github.emotionalleaves.lumen.games.StandaloneControls.isCitraFamily(pkg) ||
    io.github.emotionalleaves.lumen.games.StandaloneControls.isMelonDs(pkg)

/** After a session this long, a game without a note gets a one-line tip about notes (only the first few times). */
const val NOTE_TIP_AFTER_MS = 10 * 60_000L
const val NOTE_TIPS_MAX = 3
fun noteTip(sessionMs: Long, hasNote: Boolean, shown: Int) = sessionMs >= NOTE_TIP_AFTER_MS && !hasNote && shown < NOTE_TIPS_MAX

/** How long Search and Settings remember where you were after you leave them. */
const val RETURN_WINDOW_MS = 5 * 60_000L

/** Sleep timer lengths in minutes, in the order the Power menu steps through them. */
val SLEEP_TIMER_CHOICES = listOf(15, 30, 60, 90)

/**
 * The next sleep timer length (0 = off) one step [dir] from the current one: the timer's place is the
 * smallest choice that covers the minutes left. With [wrap], stepping past 90 goes back to off.
 */
fun sleepTimerStep(sleepAt: Long?, now: Long, dir: Int, wrap: Boolean): Int {
    val left = sleepAt?.takeIf { it > now }?.let { ((it - now + 59_999) / 60_000L).toInt() } ?: 0
    val all = listOf(0) + SLEEP_TIMER_CHOICES
    val at = if (left == 0) 0 else all.indexOfFirst { it >= left }.takeIf { it >= 0 } ?: all.lastIndex
    val next = at + dir
    return when { next in all.indices -> all[next]; wrap -> all[0]; else -> all[at] }
}

/** Longest game note: a line or two, enough for "where I left off" without becoming a diary. */
const val NOTE_MAX = 120
/** Longest name you can give a game: enough for "Pokémon Unbound (v2.1.1 hack)", short enough for a tile. */
const val NAME_MAX = 60
/** Longest list name: it has to fit as a Library tab ("Couch co-op", "Comfort games"). */
const val LIST_NAME_MAX = 24
enum class Sfx { Move, Select, Back, Open }
enum class PowerAction(val label: String, val question: String) {
    Sleep("Sleep", "Put the device to sleep?"),
    Restart("Restart", "Restart the device now?"),
    PowerOff("Power off", "Turn the device off now?"),
}

enum class LibFilter(val label: String, val kinds: Set<Kind>) {
    All("All", Kind.entries.toSet()),
    Games("Games", setOf(Kind.Frontend, Kind.Game, Kind.Cloud)),
    Cloud("Cloud gaming", setOf(Kind.Cloud)),
    Emulators("Emulators", setOf(Kind.Emulator)),
    Media("Media", setOf(Kind.Media)),
    Apps("Apps", setOf(Kind.App)),
}

sealed interface HomeItem {
    data class AppTile(val app: AppEntry) : HomeItem
    data class GameTile(val game: Game) : HomeItem
    data object LibraryTile : HomeItem
}

/** A tab along the top of the library: all games, one system's games, or a kind of app. */
sealed interface LibTab {
    val label: String
    data class Games(val platform: String?, override val label: String) : LibTab
    data object Favorites : LibTab { override val label = "Favorites" }
    /** Games you've marked as finished: your trophy shelf. */
    data object Finished : LibTab { override val label = "Finished" }
    /** Every game of one series ("Pokémon", "Mario"…) across all systems. */
    data class Series(val name: String) : LibTab { override val label get() = name }
    /** One of your own lists ("Couch co-op", "Comfort games"): any games, from any systems. */
    data class MyList(val name: String) : LibTab { override val label get() = name }
    /** Games you've played, most recent first: the quickest way back to something. */
    data object Recent : LibTab { override val label = "Recent" }
    /** Games added in the last month (not the ones found on Lumen's first scan), newest first. */
    data object Added : LibTab { override val label = "Just added" }
    data object Tools : LibTab { override val label = "Lumen apps" }
    data class Apps(val filter: LibFilter, override val label: String = filter.label) : LibTab
}

/** One search result: something from the Library, a setting, a system, or a quick action. */
sealed interface SearchHit {
    data class Lib(val item: LibItem) : SearchHit
    data class Setting(val row: SettingRow, val cat: SettingsCat, val label: String, val detail: String) : SearchHit
    data class System(val platform: String, val name: String, val count: Int) : SearchHit
    data class Series(val name: String, val count: Int) : SearchHit
    /** One of your own lists. */
    data class MyList(val name: String, val count: Int) : SearchHit
    data class Action(val card: QuickCard) : SearchHit
    /** "Surprise me": jump to a random game you haven't played lately. */
    data object Surprise : SearchHit
}

/**
 * Picks a game for "Surprise me". Games not played in the last [SURPRISE_REST_MS] are preferred (never-played
 * ones count), so the pick is something you've forgotten about rather than what you played last night; the
 * previous surprise is skipped so pressing it again always shows something different.
 */
fun surprisePick(games: List<Game>, lastUsed: Map<String, Long>, now: Long, previous: String?, rnd: kotlin.random.Random, finished: Set<String> = emptySet()): Game? {
    // Only games that start right away: not PC games GameNative still has to download.
    // Games you've finished are left out unless they're all you have.
    val ready = games.filter { !notDownloaded(it) }.let { r -> r.filter { it.key !in finished }.ifEmpty { r } }
    val pool = ready.filter { it.key != previous }.ifEmpty { ready }
    val rested = pool.filter { (lastUsed[it.key] ?: 0L) < now - SURPRISE_REST_MS }
    return rested.ifEmpty { pool }.randomOrNull(rnd)
}

/** The tip under a starting game is shown for this many launches: enough to learn it, then it gets out of the way. */
const val LAUNCH_TIPS = 5

/** The launch-screen tip for a game that's starting, or null when there's nothing worth saying. */
fun launchTip(rootAvailable: Boolean, gameMenu: Boolean, isRetroArch: Boolean, shown: Int): String? = when {
    shown >= LAUNCH_TIPS -> null
    rootAvailable && gameMenu -> "Tip: press both sticks in while playing for the game menu: save, load, fast-forward and more"
    isRetroArch -> "Tip: press Start + Select together for the emulator menu"
    else -> null
}

/**
 * Gives renamed games the name you chose (by game key), and puts back the file's own name for games you've
 * un-renamed. Hacks and odd dumps often have file names like "unbound_v211"; this is how you fix them for good.
 */
fun applyNames(games: List<Game>, names: Map<String, String>): List<Game> {
    if (names.isEmpty() && games.none { it.fileTitle != null }) return games
    return games.map { g ->
        val base = g.fileTitle ?: g.title
        val name = names[g.key]
        if (name != null) g.copy(title = name, fileTitle = base) else if (g.fileTitle != null) g.copy(title = base, fileTitle = null) else g
    }
}

/**
 * Puts a game in a list or takes it out. A list left with no games is gone; a new name makes a new list.
 * Names are matched ignoring case, so "couch co-op" adds to "Couch co-op" instead of making a twin.
 */
fun toggleInList(lists: Map<String, Set<String>>, name: String, key: String): Map<String, Set<String>> {
    val n = lists.keys.firstOrNull { it.equals(name.trim(), ignoreCase = true) } ?: name.trim()
    if (n.isEmpty()) return lists
    val now = lists[n].orEmpty().let { if (key in it) it - key else it + key }
    return if (now.isEmpty()) lists - n else lists + (n to now)
}

/**
 * Renames a list. A blank name deletes it (the games stay in your Library); the name of another list
 * merges the two, so nothing is ever lost to a typo.
 */
fun renameList(lists: Map<String, Set<String>>, old: String, new: String): Map<String, Set<String>> {
    val games = lists[old] ?: return lists
    val n = new.trim()
    if (n.isEmpty()) return lists - old
    val target = lists.keys.firstOrNull { it != old && it.equals(n, ignoreCase = true) }
    return if (target != null) (lists - old) + (target to (lists[target].orEmpty() + games)) else (lists - old) + (n to games)
}

/** What to say when a scan turns up games that weren't there before ("New: Golden Sun"), or null for none. */
fun newGamesText(fresh: List<Game>): String? = when (fresh.size) {
    0 -> null
    1 -> "New: ${fresh[0].title}"
    2 -> "New: ${fresh[0].title} and ${fresh[1].title}"
    else -> "${fresh.size} new games, like ${fresh[0].title}"
}

/** The Buttons setting's value: the controller style, and which printed button confirms. */
fun buttonsValue(style: io.github.emotionalleaves.lumen.input.ControllerStyle, swap: Boolean): String {
    val confirm = io.github.emotionalleaves.lumen.input.ButtonLabels.run { printed(confirmKey(swap), style) }
    val where = when (style) {
        io.github.emotionalleaves.lumen.input.ControllerStyle.Other -> ""
        else -> if ((style == io.github.emotionalleaves.lumen.input.ControllerStyle.Xbox) != swap) " (bottom)" else " (right)"
    }
    val mode = if (style == io.github.emotionalleaves.lumen.input.ControllerStyle.Other) "" else "${style.label} mode  ·  "
    return "$mode$confirm confirms$where" + if (swap) "  ·  swapped" else ""
}

/** Three minutes: long enough not to dim while you read, short enough to protect the AMOLED screen. */
const val IDLE_DIM_MS = 3L * 60 * 1000

/** A file size the way people say it: "740 KB", "12.4 MB", "1.6 GB". */
fun sizeText(bytes: Long): String {
    val units = listOf("bytes", "KB", "MB", "GB", "TB")
    var v = bytes.toDouble(); var u = 0
    while (v >= 1024 && u < units.lastIndex) { v /= 1024; u++ }
    return if (u == 0) "$bytes bytes" else if (v >= 100 || u == 1) "${v.roundToInt()} ${units[u]}" else "${"%.1f".format(java.util.Locale.US, v)} ${units[u]}"
}

/** A Steam/Epic/GOG game you own but GameNative hasn't downloaded (its region field carries that note). */
fun notDownloaded(g: Game) = io.github.emotionalleaves.lumen.games.PcGames.isPc(g) && g.region != null

/** Two weeks: long enough that a surprise feels like a rediscovery, short enough that small libraries still qualify. */
const val SURPRISE_REST_MS = 14L * 24 * 3600 * 1000

sealed interface LibItem {
    data class G(val game: Game) : LibItem
    data class A(val app: AppEntry) : LibItem
    data class T(val tool: Tool) : LibItem
}

enum class GameAction { Play, Continue, Version, Disc, Series, Emulator, EmulatorForAll, Favorite, Lists, Info, Missing, Note, Rename, Finished, Captures, ForgetRecent, Hide, Delete }

enum class QuickCard(val label: String) {
    Resume("Return to game"), GameSettings("Game settings"), SaveAndClose("Save and close"), CloseGame("Close game"), SleepTimer("Sleep timer"), Update("Install update"), SetHome("Make Lumen your home screen"), FindGames("Find my games"), Handheld("Handheld settings"), Cleanup("Clean up"), Captures("Captures"),
    Volume("Volume"), Brightness("Brightness"), LumenApps("Lumen apps"), Power("Power"), Performance("Performance"), Wifi("Wi-Fi"), Airplane("Airplane mode"),
    LumenSettings("Settings"), AndroidSettings("Android settings"), ControllerTest("Controller test"),
}

enum class SettingRow { GameSpace, LumenData, EmuButtons, HomeMusic, Reinstall, AutoBackup, GameMenu, ChargeLimit, WhatsNew, Capture, Quiet, Haptics, Snappy, GameBoost, SetupEmus, LastLaunch, AddFolder, Volume, Brightness, AndroidTheme, Wifi, Bluetooth, Battery, StorageInfo, AndroidSettings, Games, BoxArt, ArtNow, LcdFilters, RootAccess, Cleanup, Layout, Sounds, Intro, Bars, Combo, HomePerf, EsDe, SetHome, Handheld, Unhide, Updates, Test, About }

enum class AppAction { Open, TogglePin, Perf, Info, Hide }

sealed interface Overlay {
    data object Quick : Overlay
    data object Power : Overlay
    data object Perf : Overlay
    data class AppMenu(val app: AppEntry) : Overlay
    data class GameMenu(val game: Game) : Overlay
    data class CleanConfirm(val item: CleanupItem) : Overlay
    data class GetEmulator(val game: Game) : Overlay
    data class DeleteGame(val game: Game) : Overlay
    data class GameInfo(val game: Game) : Overlay
    /** Well-known games of a system that aren't in the library: (title, popularity). */
    data class Missing(val system: String, val games: List<Pair<String, Int>>) : Overlay
    /** Each installed emulator and whether Lumen sets its buttons for the Retro and Xbox layouts. */
    data class EmuButtons(val rows: List<Pair<String, Boolean>>) : Overlay
    /** "Your year in Lumen". */
    data class Year(val recap: io.github.emotionalleaves.lumen.data.YearRecap.Recap) : Overlay
    /** Every milestone, earned ones first. */
    data class Milestones(val rows: List<io.github.emotionalleaves.lumen.data.Milestones.Milestone>) : Overlay
    /** Space used by each system's games, biggest first. */
    data class Space(val rows: List<io.github.emotionalleaves.lumen.games.GameSpace.Row>) : Overlay
    /** Your lists, with a tick on the ones this game is in, and "New list". */
    data class Lists(val game: Game) : Overlay
    data object ReinstallConfirm : Overlay
    data class RestoreConfirm(val backup: io.github.emotionalleaves.lumen.data.Backup) : Overlay
    data class WhatsNew(val items: List<Pair<String, String>>) : Overlay
    data class Report(val text: String) : Overlay
    data class LaunchFailed(val game: Game, val player: String, val hint: String) : Overlay
    data class Keys(val purpose: KbPurpose, val wifi: io.github.emotionalleaves.lumen.data.WifiNetwork? = null, val game: Game? = null, val list: String? = null) : Overlay
    data class Confirm(val action: PowerAction) : Overlay
}

/** What the launcher asks the outside world to do. The activity implements it. */
interface Effects {
    fun sound(s: Sfx)
    fun launch(app: AppEntry)
    fun power(a: PowerAction)
    fun applyPerfNow(mode: PerfMode)
    fun openAppInfo(app: AppEntry)
    fun openAndroidSettings()
    fun openWifi()
    fun openHomeSettings()
    fun openAllFilesAccess()
    fun installUpdate()
    fun checkUpdates()
    fun settingsChanged(s: Settings)
    fun pinChanged(app: AppEntry, pinned: Boolean, unpinned: Boolean)
    fun hiddenChanged(keys: Set<String>)
    fun appPerfChanged(app: AppEntry, mode: PerfMode)
    fun launchGame(game: Game)
    /** Box art (or a screenshot when [snap]) if it is ready; starts loading it if not. Never blocks. */
    /** Starts loading art for a game if it isn't loaded; the result arrives in [Nav.artMap]. Never blocks. */
    fun requestArt(game: Game, snap: Boolean)
    fun setPreferredPlayer(game: Game, playerId: String)
    fun openHandheldSettings()
    fun rescanGames()
    fun loadCleanup()
    fun clearCaches()
    fun removeApp(item: CleanupItem)
    fun turnOnApp(item: CleanupItem)
    fun askForRoot()
    fun setVolume(f: Float)
    fun setBrightness(f: Float)
    fun setAndroidTheme(on: Boolean)
    fun loadWifi()
    fun setWifi(on: Boolean)
    fun connectWifi(n: io.github.emotionalleaves.lumen.data.WifiNetwork, password: String?)
    fun loadBluetooth()
    fun setBluetooth(on: Boolean)
    fun openBluetoothPairing()
    fun resumeLast()
    fun pickRomFolder()
    /** Installs and configures emulators for every system with games; plays [then] afterwards if given. */
    fun setUpEmulators(then: Game?)
    fun favoritesChanged(keys: Set<String>)
    /** Puts the device to sleep after this many minutes; 0 cancels (root). */
    fun sleepTimer(minutes: Int) {}
    /** Saves the running RetroArch game's state, then closes it (root). */
    fun saveAndCloseLast() {}
    /** Saves your notes on games ("stuck at the third gym"). */
    fun notesChanged(notes: Map<String, String>) {}
    /** Saves the names you've given games. */
    fun namesChanged(names: Map<String, String>) {}
    /** Saves your lists of games. */
    fun listsChanged(lists: Map<String, Set<String>>) {}
    /** Writes the copy of Lumen's data on shared storage now. */
    fun saveLumenData() {}
    /** Takes a game or app off the recently played list. */
    fun forgetRecent(key: String) {}
    /** Turns airplane mode on or off (root). */
    fun setAirplane(on: Boolean) {}
    /** Android's own airplane-mode screen (without root). */
    fun openAirplaneSettings() {}
    fun finishedChanged(keys: Set<String>) {}
    fun finishedAtChanged(at: Map<String, Long>) {}
    /** Works out the well-known games of a system you don't have, then opens [Overlay.Missing]. */
    fun findMissing(platform: String, name: String) {}
    fun discChoiceChanged(choice: Map<String, Int>) {}
    fun versionChoiceChanged(choice: Map<String, Int>) {}
    fun downloadAllArt() {}
    fun sortChanged(mode: SortMode) {}
    fun whatsNew(all: Boolean): List<Pair<String, String>>
    fun lastLaunchReport(): String
    fun usePlayerForSystem(game: Game)
    fun findSaveState(game: Game)
    fun continueGame(game: Game)
    fun openSteam()
    fun openCloud(pkg: String)
    fun reinstallEmulators()
    fun loadFileStats()
    fun sortLooseGames()
    fun deleteGame(game: Game)
    fun loadBackups()
    fun backupNow()
    fun restoreBackup(path: String)
    fun deleteBackup(path: String)
    fun loadBios()
    fun findBios()
    fun startMonitor()
    fun stopMonitor()
    fun closeLast()
    fun openGameMenu()
    fun loadCaptures()
    fun deleteCapture(path: String)
    fun playClip(path: String)
    fun capture(path: String): androidx.compose.ui.graphics.ImageBitmap?
}

/**
 * The whole navigation model: which screen is up, what is focused, and what each button does there.
 * It holds no Android objects, so every rule here is covered by plain unit tests.
 */
/** How long a newly found game keeps its "New" badge. */
const val NEW_FOR_MS = 3L * 24 * 3600 * 1000
/** How long a game stays on the "Just added" shelf: long enough to get round to it. */
const val ADDED_FOR_MS = 30L * 24 * 3600 * 1000

class Nav(private val fx: Effects) {
    var apps by mutableStateOf<List<AppEntry>>(emptyList())
    var lastUsed by mutableStateOf<Map<String, Long>>(emptyMap())
    var pinned by mutableStateOf<Set<String>>(emptySet())
    var unpinned by mutableStateOf<Set<String>>(emptySet())
    var hidden by mutableStateOf<Set<String>>(emptySet())
    var perfModes by mutableStateOf<Map<String, PerfMode>>(emptyMap())
    var settings by mutableStateOf(Settings())
    var rootAvailable by mutableStateOf(false)
    var governor by mutableStateOf<String?>(null)
    var update by mutableStateOf<UpdateInfo?>(null)
    var toast by mutableStateOf<String?>(null)
    var showIntro by mutableStateOf(false)
    /** Recently played ES-DE games (newest first), when Lumen can read ES-DE's folder. */
    var esRecent by mutableStateOf<List<EsGame>>(emptyList())
    var esAccess by mutableStateOf(false)
    var isDefaultHome by mutableStateOf(true)

    // Games found in ROM folders, and what is known about running them.
    private var gameList by mutableStateOf<List<Game>>(emptyList())
    /** Every game, with your own names applied (see [names]). */
    var games: List<Game>
        get() = gameList
        set(v) { gameList = applyNames(v, names) }
    /** Names you've given games, by game key. */
    var names: Map<String, String> = emptyMap()
        set(v) { field = v; gameList = applyNames(gameList, v) }
    var platformNames by mutableStateOf<Map<String, String>>(emptyMap())
    var gamesScanning by mutableStateOf(false)
    var fileAccess by mutableStateOf(true)
    var romFolders by mutableStateOf<List<String>>(emptyList())
    var searchedPlaces by mutableStateOf<List<String>>(emptyList())
    var handheldSettings by mutableStateOf(false)
    /** Bumped when art finishes loading, so screens redraw with it. */
    var artVersion by mutableStateOf(0)
    // Clean up
    var cleanupItems by mutableStateOf<List<CleanupItem>>(emptyList())
    var cleanupLoading by mutableStateOf(false)
    var cleanupBusy by mutableStateOf(false)
    var storage by mutableStateOf<Storage?>(null)
    var cleanupIndex by mutableStateOf(0)
    var usageAccess by mutableStateOf(false)

    // Settings and system state shown in Lumen's own Settings
    var settingsCat by mutableStateOf(0)
    var settingsInRows by mutableStateOf(false)
    var volume by mutableStateOf(0.5f)
    private var mutedVolume = 0.5f
    var brightness by mutableStateOf(0.5f)
    var androidTheme by mutableStateOf(false)
    var battery by mutableStateOf<io.github.emotionalleaves.lumen.data.BatteryInfo?>(null)
    var wifiOn by mutableStateOf(false)
    /** Airplane mode: every radio off, for longer battery on a device that's mostly played offline. */
    var airplaneOn by mutableStateOf(false)
    var wifiNetworks by mutableStateOf<List<io.github.emotionalleaves.lumen.data.WifiNetwork>>(emptyList())
    var wifiLoading by mutableStateOf(false)
    var btOn by mutableStateOf(false)
    var btDevices by mutableStateOf<List<io.github.emotionalleaves.lumen.data.BtDevice>>(emptyList())
    var listIndex by mutableStateOf(0)

    // Top bar, search, profile, play time
    var topIndex by mutableStateOf(0)
    var hubIndex by mutableStateOf(0)
    val keyboard = Keyboard()
    var searchInResults by mutableStateOf(false)
    var searchIndex by mutableStateOf(0)
    var playTime by mutableStateOf<Map<String, Long>>(emptyMap())
    var playLog by mutableStateOf<Map<String, Long>>(emptyMap())
    /** Days you've played on, for the streak in Profile. */
    var playDays by mutableStateOf<Set<java.time.LocalDate>>(emptySet())
    /** Per system: how many of its best-known games you have, and out of how many (Game files). */
    var coverage by mutableStateOf<Map<String, Pair<Int, Int>>>(emptyMap())
    var nowPlaying by mutableStateOf<String?>(null)
    /** When the sleep timer will put the device to sleep (Power menu), or null. */
    var sleepAt by mutableStateOf<Long?>(null)
    /** Whether the game being played runs in RetroArch (which Lumen can tell to save). */
    var nowPlayingRetroArch by mutableStateOf(false)
    var sortMode by mutableStateOf(SortMode.Name)
    var favorites by mutableStateOf<Set<String>>(emptySet())
    /** Your own note on a game, by game key: where you left off, a code, what to do next. */
    var notes by mutableStateOf<Map<String, String>>(emptyMap())
    /** Space used by each system's games, measured after each scan. */
    var gameSpace by mutableStateOf<List<io.github.emotionalleaves.lumen.games.GameSpace.Row>>(emptyList())
    /** Each game's size on disk, by game key (all its files). */
    var gameSizes by mutableStateOf<Map<String, Long>>(emptyMap())
    /** When the copy of Lumen's data on shared storage was last written (0 = not yet). */
    var dataSavedAt by mutableStateOf(0L)
    /** Your own lists of games, by name. */
    var lists by mutableStateOf<Map<String, Set<String>>>(emptyMap())
    /** Games you've beaten or are done with (you mark them in the game menu). */
    var finished by mutableStateOf<Set<String>>(emptySet())
    var finishedAt by mutableStateOf<Map<String, Long>>(emptyMap())
    /** Device monitor readings, oldest first (about the last minute). */
    /** How battery care controls charging on this device: "threshold", a control file name, "none", or null if not started. */
    var batteryCare by mutableStateOf<String?>(null)
    var fileStats by mutableStateOf<List<io.github.emotionalleaves.lumen.games.SystemFiles>>(emptyList())
    /** Library check: per system, file types skipped (".rar" to 3); and folders that look like games but aren't a known system. */
    var skippedFiles by mutableStateOf<Map<String, Map<String, Int>>>(emptyMap())
    var unknownFolders by mutableStateOf<List<Pair<String, Int>>>(emptyList())
    var looseGames by mutableStateOf(0)
    var filesBusy by mutableStateOf(false)
    var backups by mutableStateOf<List<io.github.emotionalleaves.lumen.data.Backup>>(emptyList())
    var backupBusy by mutableStateOf(false)
    var bios by mutableStateOf<List<io.github.emotionalleaves.lumen.games.BiosStatus>>(emptyList())
    var biosBusy by mutableStateOf(false)
    /** A system whose BIOS row should be focused once the BIOS check has loaded (opened from a failed start). */
    var biosFocus by mutableStateOf<String?>(null)
    var vitals by mutableStateOf<List<io.github.emotionalleaves.lumen.data.Vitals>>(emptyList())
    var setupStatus by mutableStateOf<String?>(null)
    var lastLaunch by mutableStateOf("Nothing launched yet")
    /** Shown full screen for a moment while a game starts. */
    var launching by mutableStateOf<Game?>(null)
    /** One line under the game on the launch card: what's starting it, or that it picks up from your save. */
    var launchNote by mutableStateOf<String?>(null)
    var launchTip by mutableStateOf<String?>(null)
    /** Picture download progress: (games with box art, games checked, games in all), or null before the first run. */
    var artProgress by mutableStateOf<Triple<Int, Int, Int>?>(null)
    /** The Retroid's controller style right now (Xbox or Retro), shown in Settings. */
    var controllerStyle by mutableStateOf(io.github.emotionalleaves.lumen.input.ButtonLabels.style)
    /** How far a reading panel (What's new, launch report, missing games) is scrolled, in steps, and how many it has. */
    var panelLine by mutableStateOf(0)
    var panelLines by mutableStateOf(0)

    var captures by mutableStateOf<List<String>>(emptyList())
    /** Captures shows only this game's pictures and clips (L1 / R1 to change), or everything when null. */
    var captureGame by mutableStateOf<String?>(null)

    /** The games your captures are from, most recent first (captures are newest first). */
    fun captureGames(): List<String> = captures.mapNotNull { io.github.emotionalleaves.lumen.root.Root.captureInfo(it.substringAfterLast('/'))?.first }.distinct()

    /** A game's screenshots and clips (matched by the game name in their file names). */
    fun capturesOf(g: Game): List<String> {
        val name = io.github.emotionalleaves.lumen.root.Root.captureTitle(g.title).replace('-', ' ')
        if (name.isEmpty()) return emptyList()
        return captures.filter { io.github.emotionalleaves.lumen.root.Root.captureInfo(it.substringAfterLast('/'))?.first == name }
    }

    /** The captures on screen: all, or one game's. */
    fun shownCaptures(): List<String> = captureGame?.let { g -> captures.filter { io.github.emotionalleaves.lumen.root.Root.captureInfo(it.substringAfterLast('/'))?.first == g } } ?: captures
    var captureIndex by mutableStateOf(0)
    var captureOpen by mutableStateOf(false)
    val captureThumbs = androidx.compose.runtime.mutableStateMapOf<String, androidx.compose.ui.graphics.ImageBitmap>()

    var playerOptions: (Game) -> List<Pair<String, String>> = { emptyList() }
    var chosenPlayer: (Game) -> Pair<String, String>? = { null }
    var gameHasOwnPlayer: (Game) -> Boolean = { false }
    /** Games that have a save state to continue from (game key -> when it was saved). */
    var saveStates by mutableStateOf<Map<String, Long>>(emptyMap())
    /** The picture saved with each game's state (a readable file path), for the Continue card. */
    var saveShots by mutableStateOf<Map<String, String>>(emptyMap())
    /** When each game was first found (see Prefs.firstSeen). */
    var firstSeen by mutableStateOf<Map<String, Long>>(emptyMap())

    /** "New" for games added in the last 3 days that haven't been played yet. */
    /** Set once the popularity table has loaded (in the background at start), so Home and sorts redraw with it. */
    var popularityReady by mutableStateOf(false)

    /** Home's suggested games (unplayed, well known), tagged "Top pick". */
    private var topPicks: Set<String> = emptySet()

    /**
     * "Play next": for each series you've finished a game of, the best-known one you haven't started yet.
     * Finishing Pokémon Ruby suggests Pokémon Emerald, right on Home.
     */
    private var playNextCache: Pair<List<Any?>, List<Game>>? = null
    fun playNextGames(): List<Game> {
        if (finished.isEmpty()) return emptyList()
        val vg = visibleGames()
        val key = listOf(vg, finished, lastUsed, popularityReady)
        playNextCache?.let { (k, v) -> if (k.indices.all { k[it] === key[it] || k[it] == key[it] }) return v }
        return computePlayNext(vg).also { playNextCache = key to it }
    }

    private fun computePlayNext(vg: List<Game>): List<Game> {
        val done = vg.filter { it.key in finished }.mapNotNull { seriesOf(it) }.toSet()
        return done.mapNotNull { s ->
            vg.filter { seriesOf(it) == s && it.key !in finished && it.key !in lastUsed && !io.github.emotionalleaves.lumen.ui.notDownloaded(it) }
                .maxWithOrNull(compareBy<Game> { io.github.emotionalleaves.lumen.games.Popularity.score(it) ?: -1 }.thenByDescending { it.title.lowercase() })
        }.sortedBy { it.title.lowercase() }
    }

    fun badgeFor(g: Game): String? {
        if (g.key in finished) return "Finished"
        if (finished.isNotEmpty() && g.key !in lastUsed && g in playNextGames()) return "Play next"
        val t = firstSeen[g.key] ?: return if (g.key in topPicks && g.key !in lastUsed) "Top pick" else null
        if (t > 0 && System.currentTimeMillis() - t < NEW_FOR_MS && g.key !in lastUsed && !notDownloaded(g)) return "New"
        return if (g.key in topPicks && g.key !in lastUsed) "Top pick" else null
    }

    var screen by mutableStateOf(Screen.Home)
    var overlay by mutableStateOf<Overlay?>(null)

    var tab by mutableStateOf(Tab.Games)
    var homeIndex by mutableStateOf(0)
    var zone by mutableStateOf(Zone.Row)
    var actionIndex by mutableStateOf(0)

    var libTab by mutableStateOf<LibTab>(LibTab.Apps(LibFilter.All))
    var libIndex by mutableStateOf(0)
    var libColumns by mutableStateOf(6)

    var quickIndex by mutableStateOf(0)
    var powerIndex by mutableStateOf(0)
    var perfIndex by mutableStateOf(0)
    var menuIndex by mutableStateOf(0)
    var confirmIndex by mutableStateOf(1)
    var settingsIndex by mutableStateOf(0)

    val testLog = mutableStateListOf<String>()

    // ---- What is on screen ------------------------------------------------------------------------

    private fun visible() = apps.filter { it.key !in hidden }

    private var vgCache: Triple<Any, Any, List<Game>>? = null
    fun visibleGames(): List<Game> {
        val g = games; val h = hidden
        vgCache?.let { if (it.first === g && it.second === h) return it.third }
        return g.filter { it.key !in h }.also { vgCache = Triple(g, h, it) }
    }

    /** Each game's series by key, worked out once per game list (titles don't change). */
    private var seriesCache: Pair<Any, Map<String, String>>? = null
    fun seriesOf(g: Game): String? {
        val list = games
        val map = seriesCache?.takeIf { it.first === list }?.second
            ?: list.mapNotNull { gm -> io.github.emotionalleaves.lumen.games.Series.of(gm.title)?.let { gm.key to it } }.toMap().also { seriesCache = list to it }
        return map[g.key]
    }

    /** Visible games of one series. */
    fun seriesGames(name: String): List<Game> = visibleGames().filter { seriesOf(it) == name }

    /** Library tabs that sort like a game list (by name, recent, popular…). */
    fun sortableTab(t: LibTab = libTab) = t is LibTab.Games || t == LibTab.Favorites || t is LibTab.Series || t is LibTab.MyList

    /** Loaded art by key ("B:" box, "S:" screenshot). A state map, so only the tile whose art arrived redraws. */
    val artMap = androidx.compose.runtime.mutableStateMapOf<String, androidx.compose.ui.graphics.ImageBitmap>()
    val tintMap = androidx.compose.runtime.mutableStateMapOf<String, Int>()

    fun art(g: Game, snap: Boolean = false): androidx.compose.ui.graphics.ImageBitmap? {
        val k = (if (snap) "S:" else "B:") + g.path
        return artMap[k] ?: run { fx.requestArt(g, snap); null }
    }
    fun tint(g: Game): Int? = tintMap[g.path]

    private val homeCache = HashMap<Tab, Pair<List<Any?>, List<HomeItem>>>()
    fun systemName(g: Game) = systemLabel(g.platform)
    /** One spelling of a system's name everywhere, so tabs opened from Home, Search or Surprise me match the tab list. */
    fun systemLabel(platform: String) = platformNames[platform] ?: platform.uppercase()

    /**
     * The Home row. Games tab: whatever was played most recently first (games and apps mixed, like a
     * console), then a few newly added games so a fresh setup isn't empty, then game apps. Emulators only
     * show up here once ROMs exist if they were opened directly or pinned; otherwise they're in the Library.
     */
    fun homeItems(t: Tab = tab): List<HomeItem> {
        // Worked out once per change instead of on every frame (it sorts every app and game).
        val key = listOf(apps, games, lastUsed, pinned, unpinned, hidden, favorites, popularityReady, firstSeen, finished)
        homeCache[t]?.let { (k, v) -> if (k.size == key.size && k.indices.all { k[it] === key[it] }) return v }
        return computeHome(t).also { homeCache[t] = key to it }
    }

    private fun computeHome(t: Tab): List<HomeItem> {
        val list = visible()
        val haveGames = games.isNotEmpty()
        val chosenApps = when (t) {
            Tab.Games -> list.filter {
                it.key !in unpinned && (it.key in pinned || it.kind == Kind.Frontend || it.kind == Kind.Game || it.kind == Kind.Cloud ||
                    (it.kind == Kind.Emulator && (!haveGames || it.key in lastUsed)))
            }
            Tab.Media -> list.filter { it.kind == Kind.Media && it.key !in unpinned }
        }
        val kindOrder = mapOf(Kind.Frontend to 0, Kind.Cloud to 1, Kind.Game to 1, Kind.Emulator to 2, Kind.Media to 3, Kind.App to 4)
        val appItems = chosenApps.sortedWith(
            compareByDescending<AppEntry> { lastUsed[it.key] ?: 0L }
                .thenBy { kindOrder[it.kind] ?: 9 }
                .thenBy { it.label.lowercase() },
        ).map { HomeItem.AppTile(it) to (lastUsed[it.key] ?: 0L) }
        if (t != Tab.Games || !haveGames) return appItems.map { it.first }.take(MAX_HOME) + HomeItem.LibraryTile

        val vg = visibleGames()
        val played = vg.filter { it.key in lastUsed }.sortedByDescending { lastUsed[it.key] }.take(10)
        // Favorites you haven't played lately come next, so they're always a few presses away.
        val favs = vg.filter { it.key in favorites && it !in played }.sortedBy { it.title.lowercase() }.take(8)
        // Top picks: games you haven't played, ones just added first, then the best-known (see Popularity).
        // At least two always show, so there's something new to try even with a long recent list.
        val now = System.currentTimeMillis()
        val unplayed = vg.filter { it.key !in lastUsed && it.key !in favorites && !io.github.emotionalleaves.lumen.ui.notDownloaded(it) }
        val score = unplayed.associate { it.key to (io.github.emotionalleaves.lumen.games.Popularity.score(it) ?: -1) }
        val fresh = unplayed.sortedWith(
            compareByDescending<Game> { (firstSeen[it.key] ?: 0L).let { t -> t > 0 && now - t < NEW_FOR_MS } }
                .thenByDescending { score[it.key] }.thenByDescending { it.added },
        ).take(maxOf(2, 6 - played.size - favs.size))
        topPicks = fresh.filter { (score[it.key] ?: -1) > 0 }.map { it.key }.toSet()
        val next = playNextGames().filter { it !in played }.take(3)
        val playedItems = played.map { HomeItem.GameTile(it) to lastUsed[it.key]!! } + appItems.filter { it.second > 0 }
        val ordered = playedItems.sortedByDescending { it.second }.map { it.first } + next.map { HomeItem.GameTile(it) } +
            favs.filter { it !in next }.map { HomeItem.GameTile(it) } + fresh.filter { it !in next }.map { HomeItem.GameTile(it) } + appItems.filter { it.second == 0L }.map { it.first }
        return ordered.take(MAX_HOME) + HomeItem.LibraryTile
    }


    fun focusedHome(): HomeItem? = homeItems().getOrNull(homeIndex)

    /** The series tabs for a game list (counting series over thousands of games on every frame adds up). */
    private var seriesTabsCache: Pair<Any, List<LibTab.Series>>? = null

    private var libTabsCache: Pair<List<Any?>, List<LibTab>>? = null

    /** The Library's tabs; asked for on every frame, so rebuilt only when what they depend on changes. */
    fun libTabs(): List<LibTab> {
        val key = listOf(visibleGames(), favorites, finished, lastUsed, apps, libTab as? LibTab.Series, platformNames, lists, firstSeen)
        libTabsCache?.let { (k, v) -> if (k.indices.all { k[it] === key[it] || (it == 5 && k[it] == key[it]) }) return v }
        return computeLibTabs().also { libTabsCache = key to it }
    }

    private fun computeLibTabs(): List<LibTab> {
        val vg = visibleGames()
        if (vg.isEmpty()) return LibFilter.entries.map { LibTab.Apps(it) } + LibTab.Tools
        val systems = vg.groupBy { it.platform }.keys.sortedBy { systemLabel(it).lowercase() }
            .map { LibTab.Games(it, systemLabel(it)) }
        val fav = (if (vg.any { it.key in favorites }) listOf(LibTab.Favorites) else emptyList()) +
            (if (vg.any { it.key in finished }) listOf(LibTab.Finished) else emptyList()) +
            lists.keys.sortedBy { it.lowercase() }.filter { n -> vg.any { it.key in lists[n].orEmpty() } }.map { LibTab.MyList(it) }
        val recent = (if (vg.any { it.key in lastUsed }) listOf(LibTab.Recent) else emptyList()) +
            (if (justAdded(vg).isNotEmpty()) listOf(LibTab.Added) else emptyList())
        val series = (seriesTabsCache?.takeIf { it.first === vg }?.second
            ?: io.github.emotionalleaves.lumen.games.Series.tabs(vg.map { seriesOf(it) }).map { LibTab.Series(it.first) }.also { seriesTabsCache = vg to it })
            .let { s -> val cur = libTab; if (cur is LibTab.Series && cur !in s && vg.any { seriesOf(it) == cur.name }) s + cur else s }
        return listOf(LibTab.Games(null, "All games")) + recent + fav + series + systems +
            listOf(LibTab.Apps(LibFilter.All, "Apps")) + (if (apps.any { it.kind == Kind.Cloud }) listOf(LibTab.Apps(LibFilter.Cloud)) else emptyList()) +
            listOf(LibTab.Apps(LibFilter.Emulators), LibTab.Apps(LibFilter.Media), LibTab.Tools)
    }

    /** The line under the Library tabs: how many things are here, where you are, and the sort order. */
    fun libSummary(): String {
        val items = libraryItems()
        if (items.isEmpty()) return ""
        val games = items.count { it is LibItem.G }
        val noun = when {
            games == items.size -> if (games == 1) "game" else "games"
            libTab == LibTab.Tools -> if (items.size == 1) "Lumen app" else "Lumen apps"
            else -> if (items.size == 1) "app" else "apps"
        }
        return buildList {
            add("${items.size} $noun")
            if (items.size > 1) add("${libIndex.coerceIn(0, items.lastIndex) + 1} of ${items.size}")
            if (sortableTab()) add("by ${sortMode.label.lowercase()}")
            (libTab as? LibTab.Games)?.platform?.let { coverage[it] }?.takeIf { it.second > 0 }?.let { (have, of) -> add("$have of the $of best-known") }
        }.joinToString("  ·  ")
    }

    private var libCache: Pair<List<Any?>, List<LibItem>>? = null
    fun libraryItems(t: LibTab = libTab): List<LibItem> {
        val key = listOf(t, apps, games, hidden, sortMode, favorites, finished, finishedAt, if (t != LibTab.Recent && (sortMode == SortMode.Name || sortMode == SortMode.Added)) null else lastUsed, if (sortMode == SortMode.MostPlayed) playTime else null, if (sortMode == SortMode.Popular) popularityReady else null, lists, firstSeen, if (sortMode == SortMode.Biggest) gameSizes else null)
        libCache?.let { (k, v) -> if (k.indices.all { i -> if (i == 0 || i == 4 || i == 5) k[i] == key[i] else k[i] === key[i] }) return v }
        return computeLib(t).also { libCache = key to it }
    }

    private fun computeLib(t: LibTab): List<LibItem> = when (t) {
        is LibTab.Apps -> visible().filter { it.kind in t.filter.kinds }.map { LibItem.A(it) }
        is LibTab.Games -> sortGames(visibleGames().filter { t.platform == null || it.platform == t.platform }).map { LibItem.G(it) }
        LibTab.Favorites -> sortGames(visibleGames().filter { it.key in favorites }).map { LibItem.G(it) }
        // Newest first: the trophy shelf reads like a diary (games finished before dates were kept go last).
        LibTab.Finished -> visibleGames().filter { it.key in finished }.sortedByDescending { finishedAt[it.key] ?: 0L }.map { LibItem.G(it) }
        is LibTab.Series -> sortGames(seriesGames(t.name)).map { LibItem.G(it) }
        is LibTab.MyList -> lists[t.name].orEmpty().let { keys -> sortGames(visibleGames().filter { it.key in keys }).map { LibItem.G(it) } }
        LibTab.Recent -> visibleGames().filter { it.key in lastUsed }.sortedByDescending { lastUsed[it.key] }.map { LibItem.G(it) }
        LibTab.Added -> justAdded(visibleGames()).map { LibItem.G(it) }
        LibTab.Tools -> Tool.entries.map { LibItem.T(it) }
    }

    fun sortGames(list: List<Game>): List<Game> = when (sortMode) {
        SortMode.Name -> list
        SortMode.Recent -> list.sortedByDescending { lastUsed[it.key] ?: 0L }
        SortMode.Added -> list.sortedByDescending { it.added }
        SortMode.MostPlayed -> list.sortedByDescending { playTime[it.key] ?: 0L }
        // Your backlog first (never started, newest additions on top), then the rest least recently played first.
        // Best-known games first (see Popularity); games it doesn't know (hacks, homebrew) after, by name.
        SortMode.Popular -> {
            val score = list.associate { it.key to (io.github.emotionalleaves.lumen.games.Popularity.score(it) ?: -1) }
            list.sortedWith(compareByDescending<Game> { score[it.key] }.thenBy { it.title.lowercase() })
        }
        SortMode.Unplayed -> list.sortedWith(compareBy<Game> { it.key in lastUsed }.thenBy { lastUsed[it.key] ?: -it.added })
        // For making room: the games taking the most space first (all discs and versions counted).
        SortMode.Biggest -> list.sortedWith(compareByDescending<Game> { gameSizes[it.key] ?: 0L }.thenBy { it.title.lowercase() })
    }

    // ---- Search ----
    /** Extra words people search for that aren't in a setting's name. */
    private val settingWords = mapOf(
        SettingRow.ChargeLimit to "battery charge limit 95 percent", SettingRow.HomeMusic to "sound audio background ambient",
        SettingRow.Sounds to "audio clicks beeps", SettingRow.Volume to "sound loud quiet", SettingRow.Brightness to "screen display dim",
        SettingRow.Wifi to "internet network wireless", SettingRow.Bluetooth to "controller headphones pair",
        SettingRow.Layout to "nintendo xbox buttons swap a b", SettingRow.RootAccess to "magisk su superuser",
        SettingRow.Reinstall to "emulators retroarch fix broken", SettingRow.SetupEmus to "emulators retroarch cores bios install",
        SettingRow.LastLaunch to "report log crash error why", SettingRow.Updates to "update version new",
        SettingRow.Games to "rescan find roms scan", SettingRow.AddFolder to "roms folder sd card", SettingRow.BoxArt to "covers pictures images", SettingRow.LcdFilters to "shader filter lcd grid game boy gba screen", SettingRow.ArtNow to "download pictures covers art predownload offline",
        SettingRow.GameMenu to "l3 r3 in game menu save state", SettingRow.Capture to "screenshot record video",
        SettingRow.Cleanup to "storage space uninstall apps", SettingRow.GameSpace to "storage space size roms games by system gb full", SettingRow.LumenData to "backup reinstall restore play time notes lists data export", SettingRow.AutoBackup to "saves backup",
    )

    private val actionWords = mapOf(
        QuickCard.Power to "restart reboot shut down turn off sleep", QuickCard.Performance to "speed fast battery saver cpu gpu",
        QuickCard.Captures to "screenshots videos gallery", QuickCard.ControllerTest to "buttons gamepad check",
        QuickCard.AndroidSettings to "system phone", QuickCard.Wifi to "internet network wireless", QuickCard.Airplane to "flight offline radios battery saver", QuickCard.Volume to "sound mute",
    )

    /**
     * Everything that matches what's typed, best first: games, apps, Lumen apps, systems, settings and quick
     * actions. Empty search shows recently played games, so the most likely pick is one press away.
     */
    /** Prepared game names, rebuilt only when the game list changes (preparing is the slow part of searching). */
    private var preparedGames: Triple<Any, Any, Map<String, SearchMatch.Prepared>>? = null
    private fun prepared(g: Game): SearchMatch.Prepared {
        val list = visibleGames(); val names = platformNames
        val cache = preparedGames?.takeIf { it.first === list && it.second === names }?.third
            // A renamed game is still found by the file's own name.
            ?: list.associate { it.key to SearchMatch.Prepared(it.title, listOfNotNull(systemName(it), it.fileTitle).joinToString(" ")) }.also { preparedGames = Triple(list, names, it) }
        return cache[g.key] ?: SearchMatch.Prepared(g.title, systemName(g))
    }

    /** The last answer, reused while nothing it depends on has changed (the screen asks more than once per key). */
    private var searchCache: Pair<List<Any?>, List<SearchHit>>? = null
    /** The last query (cleaned), the game list it ran on, and the games it matched. */
    private var lastGameMatches: Triple<String, List<Game>, List<Game>>? = null

    fun searchResults(): List<SearchHit> {
        val key = listOf(keyboard.text, visibleGames(), apps, hidden, lastUsed, settings, nowPlaying, update, rootAvailable, platformNames, isDefaultHome, fileAccess, finished, lists)
        searchCache?.let { (k, v) -> if (k.size == key.size && k.indices.all { k[it] === key[it] || (it == 0 && k[0] == key[0]) }) return v }
        return computeSearch().also { searchCache = key to it }
    }

    private fun computeSearch(): List<SearchHit> {
        val q = keyboard.text.trim()
        if (q.isEmpty()) {
            val recentGames = visibleGames().filter { it.key in lastUsed }.sortedByDescending { lastUsed[it.key] }.take(8)
            // Then what to play next in series you've finished, so the empty search is a "what now?" list too.
            val recent: List<SearchHit> = (recentGames + playNextGames().filter { it !in recentGames }.take(4)).map { SearchHit.Lib(LibItem.G(it)) }
            return if (visibleGames().size > 1) recent + SearchHit.Surprise else recent
        }
        val scored = ArrayList<Pair<Int, SearchHit>>()
        fun add(score: Int, hit: SearchHit, bias: Int = 0) { if (score > 0) scored += (score + bias) to hit }
        val query = SearchMatch.Query(q)
        // Typing one more letter can only narrow the matches (see SearchMatch), so only the games that matched
        // the shorter query need scoring again: the difference between a keystroke lagging or not on big libraries.
        val vg = visibleGames()
        val pool = lastGameMatches?.takeIf { (prevQ, list, matched) -> list === vg && prevQ.isNotEmpty() && query.q.startsWith(prevQ) }?.third ?: vg
        val matched = ArrayList<Game>()
        pool.forEach { g -> val sc = SearchMatch.score(query, prepared(g)); if (sc > 0) { matched += g; add(sc, SearchHit.Lib(LibItem.G(g)), 30) } }
        lastGameMatches = Triple(query.q, vg, matched)
        visible().forEach { a -> add(SearchMatch.score(q, a.label, a.kind.label), SearchHit.Lib(LibItem.A(a)), 20) }
        Tool.entries.forEach { t -> add(SearchMatch.score(q, t.label, t.blurb), SearchHit.Lib(LibItem.T(t)), 10) }
        visibleGames().groupBy { it.platform }.forEach { (p, gs) ->
            val name = systemLabel(p)
            add(SearchMatch.score(q, name, p), SearchHit.System(p, name, gs.size), 25)
        }
        visibleGames().groupBy { seriesOf(it) }.forEach { (s, gs) ->
            if (s != null && gs.size >= 2) add(SearchMatch.score(q, s, "series games collection"), SearchHit.Series(s, gs.size), 26)
        }
        // Your own lists rank just above series: you named them, so typing the name means you want that list.
        listNames().forEach { n -> listSize(n).takeIf { it > 0 }?.let { c -> add(SearchMatch.score(q, n, "list my lists shelf"), SearchHit.MyList(n, c), 27) } }
        SettingsCat.entries.forEach { cat ->
            cat.rows.filter { it != SettingRow.Handheld || handheldSettings }.forEach { row ->
                val (label, _, detail) = runCatching { describe(this, row) }.getOrDefault(Triple(row.name, "", ""))
                add(SearchMatch.score(q, label, "$detail ${cat.label} ${settingWords[row] ?: ""}"), SearchHit.Setting(row, cat, label, detail))
            }
        }
        quickCards().forEach { c -> add(SearchMatch.score(q, c.label, actionWords[c] ?: ""), SearchHit.Action(c), 5) }
        if (visibleGames().size > 1) add(SearchMatch.score(q, "Surprise me", "random game pick shuffle anything"), SearchHit.Surprise, 5)
        return scored.sortedByDescending { it.first }.map { it.second }.distinct().take(40)
    }

    /** Opens a search result: plays a game, opens an app, jumps to a setting or a system's games, or runs an action. */
    private fun activateHit(h: SearchHit?) {
        when (h) {
            is SearchHit.Lib -> activateLib(h.item)
            is SearchHit.System -> { fx.sound(Sfx.Select); openLibrary(LibTab.Games(h.platform, h.name)) }
            is SearchHit.Series -> openLibrary(LibTab.Series(h.name))
            is SearchHit.MyList -> { fx.sound(Sfx.Select); openLibrary(LibTab.MyList(h.name)) }
            is SearchHit.Setting -> {
                fx.sound(Sfx.Select)
                openScreen(Screen.Settings)
                settingsCat = SettingsCat.entries.indexOf(h.cat)
                settingsInRows = true
                settingsIndex = settingItems(h.cat).indexOfFirst { it is SettingItem.Row && it.row == h.row }.coerceAtLeast(0)
            }
            is SearchHit.Action -> activateQuick(h.card)
            SearchHit.Surprise -> surprise()
            null -> {}
        }
    }

    // ---- Settings ----
    fun settingItems(cat: SettingsCat = SettingsCat.entries[settingsCat]): List<SettingItem> {
        val fixed = cat.rows.filter { it != SettingRow.Handheld || handheldSettings }.map { SettingItem.Row(it) }
        if (cat != SettingsCat.Games) return fixed
        return fixed + visibleGames().map { it.platform }.distinct().sortedBy { systemLabel(it).lowercase() }.map { SettingItem.Emu(it) }
    }

    fun totalPlayTime() = playTime.values.sum()

    /** Games found after Lumen's first scan, in the last [ADDED_FOR_MS], newest first. */
    fun justAdded(games: List<Game>, now: Long = System.currentTimeMillis()): List<Game> =
        games.filter { g -> (firstSeen[g.key] ?: 0L).let { it > 0 && now - it < ADDED_FOR_MS } && !notDownloaded(g) }
            .sortedWith(compareByDescending<Game> { firstSeen[it.key] ?: 0L }.thenBy { it.title.lowercase() })

    /** Your most played systems by total time, most first (only games still here, at least a minute each). */
    fun systemTime(limit: Int = 4): List<Pair<String, Long>> =
        visibleGames().groupBy { systemName(it) }.mapValues { (_, gs) -> gs.sumOf { playTime[it.key] ?: 0L } }
            .filterValues { it >= 60_000L }.entries.sortedByDescending { it.value }.take(limit).map { it.key to it.value }

    fun quickCards(): List<QuickCard> = buildList {
        if (nowPlaying != null) { add(QuickCard.Resume); add(QuickCard.GameSettings); if (rootAvailable && nowPlayingRetroArch) add(QuickCard.SaveAndClose); if (rootAvailable) add(QuickCard.CloseGame) }
        // While the sleep timer runs, a card shows the time left; pressing it turns the timer off.
        if (sleepAt?.let { it > System.currentTimeMillis() } == true) add(QuickCard.SleepTimer)
        if (update != null) add(QuickCard.Update)
        if (!isDefaultHome) add(QuickCard.SetHome)
        if (!fileAccess && !rootAvailable) add(QuickCard.FindGames)
        val special = setOf(QuickCard.GameSettings, QuickCard.LumenApps, QuickCard.Volume, QuickCard.Brightness, QuickCard.Captures, QuickCard.Resume, QuickCard.SaveAndClose, QuickCard.CloseGame, QuickCard.SleepTimer, QuickCard.Update, QuickCard.SetHome, QuickCard.FindGames, QuickCard.Handheld, QuickCard.Cleanup)
        addAll(QuickCard.entries.filter { it !in special })
        // Sound and screen right after Power, adjusted with up and down like a console's control center.
        add(indexOf(QuickCard.Power) + 1, QuickCard.Volume)
        if (rootAvailable) add(indexOf(QuickCard.Volume) + 1, QuickCard.Brightness)
        if (handheldSettings) add(indexOf(QuickCard.Performance) + 1, QuickCard.Handheld)
        add(indexOf(QuickCard.Performance) + 1, QuickCard.Cleanup)
        if (rootAvailable && settings.captureButton) add(indexOf(QuickCard.Cleanup) + 1, QuickCard.Captures)
        add(indexOf(QuickCard.LumenSettings) + 1, QuickCard.LumenApps)
    }

    fun settingRows(): List<SettingRow> = settingItems().mapNotNull { (it as? SettingItem.Row)?.row }

    /** Which disc each multi-disc game starts from (0 = disc 1), chosen in its Options menu. */
    var discChoice by mutableStateOf<Map<String, Int>>(emptyMap())

    /** Which version each game with several starts with (0 = the one shown), chosen in its Options menu. */
    var versionChoice by mutableStateOf<Map<String, Int>>(emptyMap())
    fun versionIndex(game: Game) = (versionChoice[game.key] ?: 0).takeIf { it < game.versions.size } ?: 0

    /** The file to start: the chosen version if it's not the one shown, otherwise the chosen disc, otherwise the game. */
    fun launchPath(game: Game): String = versionIndex(game).let { i -> if (i > 0) game.versions[i] else discPath(game) }

    /** A version's name for the menu: its region and release tags, plus its folder if two have the same name. */
    fun versionName(game: Game, i: Int): String {
        val path = game.versions.getOrNull(i) ?: game.path
        val name = path.substringAfterLast('/')
        val label = io.github.emotionalleaves.lumen.games.GameScanner.versionLabel(name)
        val sameName = game.versions.count { it.substringAfterLast('/') == name } > 1
        return if (sameName) "$label (in ${path.substringBeforeLast('/').substringAfterLast('/')})" else label
    }

    private fun cycleVersion(game: Game, step: Int) {
        val n = game.versions.size
        if (n < 2) return
        versionChoice = versionChoice + (game.key to (versionIndex(game) + step + n) % n)
        fx.versionChoiceChanged(versionChoice)
        fx.sound(Sfx.Move)
    }

    /** The file to start: the chosen disc of a multi-disc game, otherwise the game itself. */
    fun discPath(game: Game): String = game.discs.getOrNull(discChoice[game.key] ?: 0) ?: game.path

    private fun cycleDisc(game: Game, step: Int) {
        val n = game.discs.size
        if (n < 2) return
        val next = ((discChoice[game.key] ?: 0) + step + n) % n
        discChoice = discChoice + (game.key to next)
        fx.discChoiceChanged(discChoice)
        fx.sound(Sfx.Move)
    }

    /** Label and value rows for a game's Info card: where its file is, what plays it, and your history with it. */
    fun gameInfo(game: Game, now: Long = System.currentTimeMillis()): List<Pair<String, String>> = buildList {
        val pc = io.github.emotionalleaves.lumen.games.PcGames.isPc(game)
        add("System" to systemName(game))
        game.fileTitle?.let { add("Renamed from" to it) }
        notes[game.key]?.let { add("Your note" to it) }
        listsOf(game).takeIf { it.isNotEmpty() }?.let { add("Your lists" to it.joinToString(", ")) }
        if (game.key in finished) add("Finished" to (finishedAt[game.key]?.takeIf { it > 0 }?.let { java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date(it)) } ?: "Yes"))
        seriesOf(game)?.let { s -> add("Series" to "$s  ·  ${seriesGames(s).size} in your library") }
        if (pc) add("Runs in" to "GameNative" + if (game.region != null) "  ·  not downloaded yet" else "")
        else {
            add("File" to game.fileName)
            if (game.discs.size > 1) add("Discs" to "${game.discs.size}")
            if (game.versions.size > 1) add("Versions" to "${game.versions.size}  ·  playing ${versionName(game, versionIndex(game))}")
            add("Folder" to game.path.substringBeforeLast('/', "").ifEmpty { "?" })
            gameSizes[game.key]?.takeIf { it > 0 }?.let { add("Size" to bytes(it)) }
            add("Emulator" to (chosenPlayer(game)?.second ?: "None installed"))
        }
        // How many different days you've played it lately, from the two-week daily log ("12 h  ·  9 days in the last 2 weeks").
        val days = playLog.keys.count { it.endsWith("|${game.key}") }
        add("Play time" to (playTime[game.key]?.takeIf { it > 0 }?.let { hours(it) + if (days >= 2) "  ·  $days days in the last 2 weeks" else "" } ?: "Not played yet"))
        lastUsed[game.key]?.let { add("Last played" to ago(it, now)) }
        io.github.emotionalleaves.lumen.games.Popularity.score(game)?.takeIf { it > 0 }?.let { add("Popularity" to "Wikipedia articles in $it language" + if (it == 1) "" else "s") }
        if (game.key in saveStates) add("Save state" to ago(saveStates.getValue(game.key), now))
        firstSeen[game.key]?.takeIf { it > 0 }?.let { add("Found" to ago(it, now)) }
    }

    fun gameActions(game: Game): List<GameAction> = GameAction.entries.filter {
        // Steam/Epic/GOG games belong to GameNative: no emulator choice, and GameNative uninstalls them.
        if (io.github.emotionalleaves.lumen.games.PcGames.isPc(game)) it != GameAction.Delete && it != GameAction.Emulator && it != GameAction.EmulatorForAll && it != GameAction.Missing
        else if (it == GameAction.EmulatorForAll) gameHasOwnPlayer(game)
        else if (it == GameAction.Continue) rootAvailable && game.key in saveStates
        else if (it == GameAction.Disc) game.discs.size > 1 && versionIndex(game) == 0
        else if (it == GameAction.Version) game.versions.size > 1
        else if (it == GameAction.Series) seriesOf(game)?.let { s -> seriesGames(s).size > 1 } == true
        else if (it == GameAction.Captures) capturesOf(game).isNotEmpty()
        else if (it == GameAction.ForgetRecent) game.key in lastUsed
        else it != GameAction.Delete || fileAccess
    }

    fun appActions(app: AppEntry): List<AppAction> = buildList {
        add(AppAction.Open); add(AppAction.TogglePin)
        if (rootAvailable) add(AppAction.Perf)
        add(AppAction.Info); add(AppAction.Hide)
    }

    fun isOnHome(app: AppEntry) = homeItems(Tab.Games).any { it is HomeItem.AppTile && it.app.key == app.key } ||
        homeItems(Tab.Media).any { it is HomeItem.AppTile && it.app.key == app.key }

    // ---- Input --------------------------------------------------------------------------------------

    /** When the last button was pressed, and whether the screen is dimmed for being left alone (see [checkIdle]). */
    var lastInput = System.currentTimeMillis()
    var dimmed by mutableStateOf(false)

    /**
     * Dims Lumen after [IDLE_DIM_MS] with no input, so a still picture doesn't sit on the AMOLED screen.
     * Not while a menu, game launch or the controller test is showing.
     */
    fun checkIdle(now: Long) {
        if (!dimmed && overlay == null && launching == null && screen != Screen.ControllerTest && now - lastInput >= IDLE_DIM_MS) dimmed = true
    }

    fun handle(pad: Pad) {
        lastInput = System.currentTimeMillis()
        // The first press only wakes a dimmed screen, so it can't start anything by accident.
        if (dimmed) { dimmed = false; return }
        if (showIntro) { showIntro = false; return }
        // Y (Search) opens Search from the main screens; anywhere else it's the same as X (Options).
        if (pad == Pad.Search && overlay == null && screen in setOf(Screen.Home, Screen.Library, Screen.Settings, Screen.Profile)) {
            toast = null; fx.sound(Sfx.Open); openScreen(Screen.Search); return
        }
        // L2 / R2: letter jumps in the Library's game lists, otherwise the same as L1 / R1.
        if ((pad == Pad.L2 || pad == Pad.R2) && overlay == null && screen == Screen.Library && libraryItems().any { it is LibItem.G }) {
            toast = null; jumpLetter(if (pad == Pad.R2) 1 else -1); return
        }
        val p = when {
            pad == Pad.L2 -> Pad.L1
            pad == Pad.R2 -> Pad.R1
            pad == Pad.Search -> Pad.Options
            pad == Pad.Alt && !(screen == Screen.Library && overlay == null) -> Pad.Options
            else -> pad
        }
        toast = null
        val o = overlay
        when {
            o != null -> handleOverlay(o, p)
            screen == Screen.Home -> handleHome(p)
            screen == Screen.Library -> handleLibrary(p)
            screen == Screen.Settings -> handleSettings(p)
            screen == Screen.ControllerTest -> if (p == Pad.Back || p == Pad.Menu) back()
            screen == Screen.Cleanup -> handleCleanup(p)
            screen == Screen.Search -> handleSearch(p)
            screen == Screen.Captures -> handleCaptures(p)
            screen == Screen.Bios -> handleBios(p)
            screen == Screen.Backup -> handleBackup(p)
            screen == Screen.Files -> handleFiles(p)
            screen == Screen.Monitor -> if (p == Pad.Back || p == Pad.Menu || p == Pad.Home) { fx.stopMonitor(); if (p == Pad.Back) backToTools() else openOverlay(Overlay.Quick) }
            screen == Screen.Profile -> handleProfile(p)
            screen == Screen.Wifi -> handleWifi(p)
            screen == Screen.Bluetooth -> handleBluetooth(p)
        }
    }

    /** The Home button was pressed while Lumen was already the home app: go back to the start. */
    fun goHome() {
        overlay = null; screen = Screen.Home; zone = Zone.Row; homeIndex = 0; tab = Tab.Games
    }

    fun openScreen(s: Screen) {
        fx.sound(Sfx.Select); overlay = null
        when (s) {
            // Coming back within a few minutes picks up where you were: the same section, the same search.
            Screen.Settings -> { if (!recently(Screen.Settings)) settingsCat = 0; settingsInRows = false; settingsIndex = 0 }
            Screen.Search -> { if (!recently(Screen.Search)) keyboard.reset(); searchInResults = false; searchIndex = 0 }
            Screen.Wifi -> { listIndex = 0; fx.loadWifi() }
            Screen.Bluetooth -> { listIndex = 0; fx.loadBluetooth() }
            Screen.Cleanup -> { cleanupIndex = 0; fx.loadCleanup() }
            Screen.Captures -> { captureIndex = 0; captureOpen = false; captureGame = null; fx.loadCaptures() }
            Screen.Monitor -> { vitals = emptyList(); fx.startMonitor() }
            Screen.Bios -> { listIndex = 0; fx.loadBios() }
            Screen.Backup -> { listIndex = 0; fx.loadBackups() }
            Screen.Files -> { listIndex = 0; fx.loadFileStats() }
            Screen.ControllerTest -> testLog.clear()
            else -> {}
        }
        screen = s
    }

    private fun back() {
        fx.sound(Sfx.Back)
        leftAt[screen] = System.currentTimeMillis()
        if (screen == Screen.Library) tabPlace[libTab] = libIndex
        screen = Screen.Home
    }

    private fun move(changed: Boolean) { if (changed) fx.sound(Sfx.Move) }

    private fun handleHome(p: Pad) {
        val items = homeItems()
        if (homeIndex > items.lastIndex) homeIndex = items.lastIndex.coerceAtLeast(0)
        when (p) {
            Pad.L1, Pad.R1 -> {
                val next = if (p == Pad.R1) Tab.entries.getOrElse(tab.ordinal + 1) { tab } else Tab.entries.getOrElse(tab.ordinal - 1) { tab }
                if (next != tab) { tab = next; homeIndex = 0; zone = Zone.Row; fx.sound(Sfx.Move) }
            }
            Pad.Menu, Pad.Home -> openOverlay(Overlay.Quick)
            else -> when (zone) {
                Zone.Top -> when (p) {
                    Pad.Left -> { move(topIndex > 0); topIndex = (topIndex - 1).coerceAtLeast(0) }
                    Pad.Right -> { move(topIndex < TopItem.entries.lastIndex); topIndex = (topIndex + 1).coerceAtMost(TopItem.entries.lastIndex) }
                    Pad.Down, Pad.Back -> { zone = Zone.Row; fx.sound(Sfx.Move) }
                    Pad.Confirm -> when (TopItem.entries[topIndex]) {
                        TopItem.Search -> openScreen(Screen.Search)
                        TopItem.Settings -> openScreen(Screen.Settings)
                        TopItem.Profile -> openScreen(Screen.Profile)
                    }
                    else -> {}
                }
                Zone.Hub -> when (p) {
                    Pad.Up, Pad.Back -> { zone = Zone.Actions; fx.sound(Sfx.Move) }
                    Pad.Left -> { move(hubIndex > 0); hubIndex = (hubIndex - 1).coerceAtLeast(0) }
                    Pad.Right -> { val last = hubCards(items.getOrNull(homeIndex)).lastIndex; move(hubIndex < last); hubIndex = (hubIndex + 1).coerceAtMost(last) }
                    Pad.Confirm -> activateHub(items.getOrNull(homeIndex), hubIndex)
                    Pad.Options -> optionsFor(items.getOrNull(homeIndex))
                    else -> {}
                }
                Zone.Row -> when (p) {
                    Pad.Up -> { zone = Zone.Top; topIndex = 0; fx.sound(Sfx.Move) }
                    Pad.Left -> { val n = (homeIndex - 1).coerceAtLeast(0); move(n != homeIndex); homeIndex = n }
                    Pad.Right -> { val n = (homeIndex + 1).coerceAtMost(items.lastIndex); move(n != homeIndex); homeIndex = n }
                    Pad.Down -> { zone = Zone.Actions; actionIndex = 0; fx.sound(Sfx.Move) }
                    Pad.Confirm -> activateHome(items.getOrNull(homeIndex))
                    Pad.Options -> optionsFor(items.getOrNull(homeIndex))
                    Pad.Back -> if (homeIndex != 0) { homeIndex = 0; fx.sound(Sfx.Back) }
                    else -> {}
                }
                Zone.Actions -> {
                    val isApp = items.getOrNull(homeIndex).let { it is HomeItem.AppTile || it is HomeItem.GameTile }
                    when (p) {
                        Pad.Up, Pad.Back -> { zone = Zone.Row; fx.sound(Sfx.Move) }
                        Pad.Down -> if (hubCards(items.getOrNull(homeIndex)).isNotEmpty()) {
                            zone = Zone.Hub; hubIndex = 0; fx.sound(Sfx.Move)
                            (items.getOrNull(homeIndex) as? HomeItem.GameTile)?.let { fx.findSaveState(it.game) }
                        }
                        Pad.Left -> { move(actionIndex != 0); actionIndex = 0 }
                        Pad.Right -> if (isApp) { move(actionIndex != 1); actionIndex = 1 }
                        Pad.Confirm -> if (actionIndex == 1 && isApp) optionsFor(items[homeIndex]) else activateHome(items.getOrNull(homeIndex))
                        Pad.Options -> optionsFor(items.getOrNull(homeIndex))
                        else -> {}
                    }
                }
            }
        }
    }

    /** The cards under Play: quick ways into things about the focused game or app. */
    fun hubCards(item: HomeItem?): List<String> = when (item) {
        is HomeItem.GameTile -> (if (rootAvailable && item.game.key in saveStates) listOf("Continue") else emptyList()) +
            listOfNotNull(seriesCard(item.game), listCard(item.game), systemCard(item.game), "Surprise me", "Emulator", "Play time")
        is HomeItem.AppTile -> buildList { add("App info"); if (rootAvailable) add("Performance"); add(if (isOnHome(item.app)) "Remove from Home" else "Add to Home") }
        else -> emptyList()
    }

    /**
     * The system card: "More GBA games", or, when this is your only game for the system, "Missing GBA games"
     * (a list of one isn't worth opening; the best-known ones you don't have are).
     */
    fun systemCard(g: Game): String {
        val alone = visibleGames().count { it.platform == g.platform } <= 1 && !io.github.emotionalleaves.lumen.games.PcGames.isPc(g)
        return if (alone) "Missing ${systemName(g)} games" else "More ${systemName(g)} games"
    }

    /** Installed emulators (by name), each with whether Lumen sets its buttons for the controller style. */
    fun emulatorButtonRows(): List<Pair<String, Boolean>> =
        apps.filter { it.kind == Kind.Emulator }.distinctBy { it.label }.sortedBy { it.label.lowercase() }.map { it.label to lumenSetsButtons(it.pkg) }

    /** The hub card for the focused game's series ("All Pokémon games"), when you have more than one of them. */
    /** Your list names, A to Z (the Lists panel shows them, then "New list"). */
    fun listNames(): List<String> = lists.keys.sortedBy { it.lowercase() }

    /** The lists a game is in, A to Z. */
    fun listsOf(g: Game): List<String> = listNames().filter { g.key in lists[it].orEmpty() }

    /** How many of your games a list holds (games since removed from the device aren't counted). */
    /** Set while a note was asked for from the in-game menu: finishing it goes straight back to the game. */
    var noteThenResume = false

    /** Opens the note keyboard for a game (by key). False if the game isn't in the Library. */
    fun writeNoteFor(key: String, thenResume: Boolean, fallback: Game? = null): Boolean {
        val g = games.firstOrNull { it.key == key } ?: fallback?.takeIf { it.key == key } ?: return false
        noteThenResume = thenResume
        openOverlay(Overlay.Keys(KbPurpose.GameNote, game = g))
        return true
    }

    fun listSize(name: String): Int = lists[name].orEmpty().let { keys -> visibleGames().count { it.key in keys } }

    /** The hub card for the first of your lists the game is in ("Couch co-op list"), or null. */
    fun listCard(g: Game): String? = listsOf(g).firstOrNull()?.let { "$it list" }

    fun seriesCard(g: Game): String? = seriesOf(g)?.takeIf { s -> seriesGames(s).size > 1 }?.let { "All $it games" }

    private fun activateHub(item: HomeItem?, i: Int) {
        when (item) {
            is HomeItem.GameTile -> when (hubCards(item).getOrNull(i)) {
                "Continue" -> { fx.sound(Sfx.Select); fx.continueGame(item.game) }
                "Emulator" -> { openOverlay(Overlay.GameMenu(item.game)); menuIndex = gameActions(item.game).indexOf(GameAction.Emulator).coerceAtLeast(0) }
                "Play time" -> openScreen(Screen.Profile)
                "Surprise me" -> surprise()
                "Missing ${systemName(item.game)} games" -> { fx.sound(Sfx.Select); fx.findMissing(item.game.platform, systemName(item.game)) }
                listCard(item.game) -> listsOf(item.game).firstOrNull()?.let { n -> fx.sound(Sfx.Select); openLibrary(LibTab.MyList(n)); libIndex = libraryItems().indexOfFirst { it is LibItem.G && it.game.key == item.game.key }.coerceAtLeast(0) }
                seriesCard(item.game) -> seriesOf(item.game)?.let { s -> openLibrary(LibTab.Series(s)); libIndex = libraryItems().indexOfFirst { it is LibItem.G && it.game.key == item.game.key }.coerceAtLeast(0) }
                else -> openLibrary(LibTab.Games(item.game.platform, systemName(item.game)))
            }
            is HomeItem.AppTile -> {
                val label = hubCards(item).getOrNull(i)
                openOverlay(Overlay.AppMenu(item.app))
                menuIndex = appActions(item.app).indexOf(
                    when (label) { "App info" -> AppAction.Info; "Performance" -> AppAction.Perf; else -> AppAction.TogglePin },
                ).coerceAtLeast(0)
            }
            else -> {}
        }
    }

    private fun activateHome(item: HomeItem?) {
        when (item) {
            is HomeItem.AppTile -> launch(item.app)
            is HomeItem.GameTile -> launchGame(item.game)
            // The Library tile goes back to the tab and game you left it on.
            HomeItem.LibraryTile -> openLibrary(if (tab == Tab.Media) LibTab.Apps(LibFilter.Media) else lastLibTab?.takeIf { it in libTabs() } ?: libTabs().first(), keepPlace = true)
            null -> {}
        }
    }

    private var lastSurprise: String? = null

    /** Opens the library on a random game (see [surprisePick]) with it focused, so A plays it or Y rolls again. */
    fun surprise() {
        val g = surprisePick(visibleGames(), lastUsed, System.currentTimeMillis(), lastSurprise, kotlin.random.Random.Default, finished)
            ?: run { toast = "No games yet"; return }
        lastSurprise = g.key
        openLibrary(LibTab.Games(g.platform, systemName(g)))
        libIndex = libraryItems().indexOfFirst { it is LibItem.G && it.game.key == g.key }.coerceAtLeast(0)
        toast = "How about ${g.title}?"
    }

    /** The Library tab you were last on, so the Home tile takes you back there (if it still exists). */
    /** When each screen was last left with Back, so a quick return can pick up where you were. */
    private val leftAt = HashMap<Screen, Long>()
    private fun recently(s: Screen) = leftAt[s]?.let { System.currentTimeMillis() - it < RETURN_WINDOW_MS } == true

    /** Where you were in each Library tab, for coming back to it with L1 / R1. */
    private val tabPlace = HashMap<LibTab, Int>()

    private val lastLibTab: LibTab? get() = if (libVisited && libTab !is LibTab.Apps) libTab else null
    private var libVisited = false

    private fun setSleepTimer(minutes: Int) {
        val now = System.currentTimeMillis()
        val current = sleepAt?.takeIf { it > now }
        if (minutes == 0 && current == null) return
        if (minutes > 0 && current != null && ((current - now + 59_999) / 60_000L).toInt() == minutes) return
        sleepAt = if (minutes > 0) now + minutes * 60_000L else null
        fx.sleepTimer(minutes); fx.sound(Sfx.Select)
        toast = if (minutes > 0) "Sleeping in $minutes minutes" else "Sleep timer off"
    }

    fun openLibrary(t: LibTab, keepPlace: Boolean = false) {
        fx.sound(Sfx.Select)
        if (screen == Screen.Library) tabPlace[libTab] = libIndex
        libTab = t; screen = Screen.Library; overlay = null; libVisited = true
        libIndex = if (keepPlace) (tabPlace[t] ?: 0).coerceIn(0, (libraryItems(t).size - 1).coerceAtLeast(0)) else 0
    }

    fun openLibrary(f: LibFilter) = openLibrary(LibTab.Apps(f))

    private fun launchGame(game: Game) {
        fx.sound(Sfx.Select)
        fx.launchGame(game)
        lastUsed = lastUsed + (game.key to System.currentTimeMillis())
    }

    private fun optionsFor(item: HomeItem?) = when (item) {
        is HomeItem.AppTile -> openOverlay(Overlay.AppMenu(item.app))
        is HomeItem.GameTile -> openOverlay(Overlay.GameMenu(item.game))
        else -> {}
    }

    private fun launch(app: AppEntry) {
        fx.sound(Sfx.Select)
        fx.launch(app)
        lastUsed = lastUsed + (app.key to System.currentTimeMillis())
    }

    /** Called after a launch so the row shows the app that was just played first, like a console does. */
    fun settleAfterLaunch() {
        if (screen == Screen.Home) { homeIndex = 0; zone = Zone.Row }
    }

    /** The letter a title files under: A–Z, or # for numbers and symbols ("The " is ignored, as in a shop). */
    fun letterOf(title: String): Char {
        val t = SearchMatch.norm(title).removePrefix("the ").trim()
        val c = t.firstOrNull()?.uppercaseChar() ?: '#'
        return if (c in 'A'..'Z') c else '#'
    }

    /** Moves to the first item of the next (or previous) letter in the current Library list. */
    fun jumpLetter(dir: Int) {
        // Letters only make sense in A–Z order: switch to it first if the list is sorted another way.
        if (sortableTab() && sortMode != SortMode.Name) {
            sortMode = SortMode.Name; libIndex = 0; toast = "Sorted by name"; fx.sortChanged(sortMode)
        }
        val items = libraryItems()
        // Each item's letter, worked out once per list (cleaning thousands of titles on every press was the slow part).
        val letters = lettersCache?.takeIf { it.first === items }?.second
            ?: items.map { i -> letterOf(when (i) { is LibItem.G -> i.game.title; is LibItem.A -> i.app.label; is LibItem.T -> i.tool.label }) }.also { lettersCache = items to it }
        val cur = letters.getOrNull(libIndex) ?: return
        val target = if (dir > 0) (libIndex + 1 until items.size).firstOrNull { letters[it] > cur } ?: -1
        else {
            // The start of the previous letter's group (or this one's, if we're inside it).
            val startOfCur = letters.indexOfFirst { it == cur }
            if (libIndex > startOfCur) startOfCur
            else (libIndex - 1 downTo 0).firstOrNull { letters[it] < cur }?.let { prev -> letters.indexOfFirst { it == letters[prev] } } ?: -1
        }
        if (target >= 0 && target != libIndex) {
            libIndex = target; fx.sound(Sfx.Move)
            letterShown = letters[target]
        }
    }
    private var lettersCache: Pair<List<LibItem>, List<Char>>? = null

    /** The letter just jumped to, shown big for a moment. */
    var letterShown by mutableStateOf<Char?>(null)

    private fun handleLibrary(p: Pad) {
        val items = libraryItems()
        val cols = libColumns.coerceAtLeast(1)
        when (p) {
            Pad.Back -> back()
            Pad.Menu, Pad.Home -> openOverlay(Overlay.Quick)
            Pad.L1, Pad.R1 -> {
                val tabs = libTabs()
                val at = tabs.indexOf(libTab).coerceAtLeast(0)
                val next = tabs.getOrElse(at + if (p == Pad.R1) 1 else -1) { tabs[at] }
                if (next != libTab) {
                    // Each tab keeps its place: flicking to another system and back lands where you were.
                    tabPlace[libTab] = libIndex
                    libTab = next; libIndex = (tabPlace[next] ?: 0).coerceIn(0, (libraryItems(next).size - 1).coerceAtLeast(0)); fx.sound(Sfx.Move)
                }
            }
            Pad.Left -> if (libIndex % cols > 0) { libIndex--; fx.sound(Sfx.Move) }
            Pad.Right -> if (libIndex % cols < cols - 1 && libIndex < items.lastIndex) { libIndex++; fx.sound(Sfx.Move) }
            Pad.Up -> if (libIndex >= cols) { libIndex -= cols; fx.sound(Sfx.Move) }
            Pad.Down -> if (libIndex + cols <= items.lastIndex) { libIndex += cols; fx.sound(Sfx.Move) }
                else if (libIndex / cols < items.lastIndex / cols) { libIndex = items.lastIndex; fx.sound(Sfx.Move) }
            Pad.Alt -> if (sortableTab()) {
                sortMode = SortMode.entries[(sortMode.ordinal + 1) % SortMode.entries.size]; libIndex = 0; fx.sound(Sfx.Move); fx.sortChanged(sortMode)
                toast = "Sorted by ${sortMode.label.lowercase()}"
            }
            Pad.Search, Pad.L2, Pad.R2 -> {} // handled before this (Search, letter jumps)
            Pad.Confirm -> activateLib(items.getOrNull(libIndex))
            Pad.Options -> when (val it = items.getOrNull(libIndex)) {
                is LibItem.A -> openOverlay(Overlay.AppMenu(it.app))
                is LibItem.G -> openOverlay(Overlay.GameMenu(it.game))
                else -> {}
            }
        }
    }

    /** Puts the focus on [biosFocus]'s row in the BIOS check, if its list has it (called again when the list loads). */
    fun focusBiosRow() {
        val p = biosFocus ?: return
        val i = bios.indexOfFirst { it.req.platform == p }
        if (i >= 0 && screen == Screen.Bios) { listIndex = i + 1; biosFocus = null }
    }

    fun openTool(t: Tool) = when (t) {
        Tool.Steam -> { fx.sound(Sfx.Select); fx.openSteam() }
        Tool.GeForceNow -> { fx.sound(Sfx.Select); fx.openCloud("com.nvidia.geforcenow") }
        Tool.Boosteroid -> { fx.sound(Sfx.Select); fx.openCloud("com.boosteroid.streaming") }
        else -> openScreen(when (t) { Tool.Monitor -> Screen.Monitor; Tool.Bios -> Screen.Bios; Tool.Backup -> Screen.Backup; else -> Screen.Files })
    }

    private fun activateLib(item: LibItem?) = when (item) {
        is LibItem.T -> openTool(item.tool)
        is LibItem.A -> launch(item.app)
        is LibItem.G -> launchGame(item.game)
        null -> {}
    }

    private fun handleSettings(p: Pad) {
        val cats = SettingsCat.entries
        // L1 / R1: the previous or next section from anywhere, staying where you are (in the list or its rows).
        if (p == Pad.L1 || p == Pad.R1) {
            val next = (settingsCat + if (p == Pad.R1) 1 else -1).coerceIn(0, cats.lastIndex)
            if (next != settingsCat) { settingsCat = next; settingsIndex = 0; fx.sound(Sfx.Move) }
            return
        }
        if (!settingsInRows) {
            when (p) {
                Pad.Back -> back()
                Pad.Menu, Pad.Home -> openOverlay(Overlay.Quick)
                Pad.Up -> if (settingsCat > 0) { settingsCat--; settingsIndex = 0; fx.sound(Sfx.Move) }
                Pad.Down -> if (settingsCat < cats.lastIndex) { settingsCat++; settingsIndex = 0; fx.sound(Sfx.Move) }
                Pad.Right, Pad.Confirm -> { settingsInRows = true; settingsIndex = 0; fx.sound(Sfx.Move) }
                else -> {}
            }
            return
        }
        val items = settingItems()
        val item = items.getOrNull(settingsIndex)
        when (p) {
            Pad.Back -> { settingsInRows = false; fx.sound(Sfx.Back) }
            Pad.Menu, Pad.Home -> openOverlay(Overlay.Quick)
            Pad.Up -> if (settingsIndex > 0) { settingsIndex--; fx.sound(Sfx.Move) }
            Pad.Down -> if (settingsIndex < items.lastIndex) { settingsIndex++; fx.sound(Sfx.Move) }
            Pad.Left -> if (item != null && isAdjustable(item)) changeItem(item, -1) else { settingsInRows = false; fx.sound(Sfx.Move) }
            Pad.Right -> item?.let { if (isAdjustable(it)) changeItem(it, +1) }
            Pad.Confirm -> item?.let { changeItem(it, +1, pressed = true) }
            else -> {}
        }
    }

    fun isAdjustable(item: SettingItem) = item is SettingItem.Emu ||
        (item as SettingItem.Row).row in setOf(SettingRow.GameMenu, SettingRow.ChargeLimit, SettingRow.Capture, SettingRow.Quiet, SettingRow.Haptics, SettingRow.Snappy, SettingRow.GameBoost, SettingRow.Volume, SettingRow.Brightness, SettingRow.BoxArt, SettingRow.LcdFilters, SettingRow.Layout, SettingRow.Sounds, SettingRow.HomeMusic,
            SettingRow.Intro, SettingRow.Bars, SettingRow.Combo, SettingRow.HomePerf, SettingRow.AndroidTheme)

    fun changeItem(item: SettingItem, dir: Int, pressed: Boolean = false) = when (item) {
        is SettingItem.Row -> changeSetting(item.row, dir, pressed)
        is SettingItem.Emu -> visibleGames().firstOrNull { it.platform == item.platform }?.let { cyclePlayer(it, dir) } ?: Unit
    }

    private fun <T> cycle(values: List<T>, current: T, dir: Int): T =
        values[(values.indexOf(current) + dir).mod(values.size)]

    fun changeSetting(row: SettingRow, dir: Int, pressed: Boolean = false) {
        val s = settings
        val new = when (row) {
            SettingRow.Volume -> { volume = (volume + 0.1f * dir).coerceIn(0f, 1f).let { if (pressed) volume else it }; fx.setVolume(volume); fx.sound(Sfx.Move); null }
            SettingRow.Brightness -> {
                if (!rootAvailable) toast = "Needs root"
                else if (!pressed) { brightness = (brightness + 0.1f * dir).coerceIn(0.05f, 1f); fx.setBrightness(brightness); fx.sound(Sfx.Move) }
                null
            }
            SettingRow.AndroidTheme -> { if (!rootAvailable) toast = "Needs root" else { androidTheme = !androidTheme; fx.setAndroidTheme(androidTheme); fx.sound(Sfx.Move) }; null }
            SettingRow.Wifi -> { if (pressed) openScreen(Screen.Wifi); null }
            SettingRow.Bluetooth -> { if (pressed) openScreen(Screen.Bluetooth); null }
            SettingRow.Battery, SettingRow.StorageInfo -> null
            SettingRow.AndroidSettings -> { if (pressed) { fx.sound(Sfx.Select); fx.openAndroidSettings() }; null }
            SettingRow.Layout -> s.copy(nintendoLayout = !s.nintendoLayout)
            SettingRow.Sounds -> s.copy(sounds = !s.sounds)
            SettingRow.HomeMusic -> s.copy(homeMusic = !s.homeMusic)
            SettingRow.Intro -> s.copy(intro = !s.intro)
            SettingRow.Bars -> if (rootAvailable) s.copy(hideBarsEverywhere = !s.hideBarsEverywhere) else { toast = "Needs root"; null }
            SettingRow.Combo -> if (rootAvailable) s.copy(combo = cycle(Combo.entries, s.combo, dir)) else { toast = "Needs root"; null }
            SettingRow.HomePerf -> if (rootAvailable) s.copy(homePerf = cycle(PerfMode.entries, s.homePerf, dir)) else { toast = "Needs root"; null }
            SettingRow.RootAccess -> { if (pressed && !rootAvailable) { fx.sound(Sfx.Select); toast = "Asking for root…"; fx.askForRoot() }; null }
            SettingRow.Cleanup -> { if (pressed) openScreen(Screen.Cleanup); null }
            SettingRow.AutoBackup -> if (rootAvailable) s.copy(autoBackup = !s.autoBackup) else { toast = "Needs root"; null }
            SettingRow.GameMenu -> if (rootAvailable) s.copy(gameMenu = !s.gameMenu) else { toast = "Needs root"; null }
            SettingRow.ChargeLimit -> if (rootAvailable) s.copy(chargeLimit = cycle(CHARGE_LIMITS, s.chargeLimit.takeIf { it in CHARGE_LIMITS } ?: 95, dir)) else { toast = "Needs root"; null }
            SettingRow.WhatsNew -> { if (pressed) showWhatsNew(fx.whatsNew(all = true)); null }
            SettingRow.Haptics -> s.copy(haptics = !s.haptics)
            SettingRow.Capture -> if (rootAvailable) s.copy(captureButton = !s.captureButton) else { toast = "Needs root"; null }
            SettingRow.Quiet -> if (rootAvailable) s.copy(quietGames = !s.quietGames) else { toast = "Needs root"; null }
            SettingRow.Snappy -> if (rootAvailable) s.copy(snappy = !s.snappy) else { toast = "Needs root"; null }
            SettingRow.GameBoost -> if (rootAvailable) s.copy(gameBoost = !s.gameBoost) else { toast = "Needs root"; null }
            SettingRow.ArtNow -> { if (pressed) { fx.sound(Sfx.Select); toast = "Downloading pictures for every game…"; fx.downloadAllArt() }; null }
            SettingRow.SetupEmus -> { if (pressed) { if (setupStatus != null) toast = setupStatus else { fx.sound(Sfx.Select); fx.setUpEmulators(null) } }; null }
            SettingRow.Reinstall -> { if (pressed) { if (!rootAvailable) toast = "Needs root" else if (setupStatus != null) toast = setupStatus else openOverlay(Overlay.ReinstallConfirm) }; null }
            SettingRow.LastLaunch -> { if (pressed) fx.lastLaunchReport().takeIf { it.isNotBlank() }?.let { openOverlay(Overlay.Report(it)) } ?: run { toast = "No launch report yet" }; null }
            SettingRow.AddFolder -> { if (pressed) { fx.sound(Sfx.Select); fx.pickRomFolder() }; null }
            SettingRow.Games -> { if (pressed) { fx.sound(Sfx.Select); toast = "Looking for games…"; fx.rescanGames() }; null }
            SettingRow.BoxArt -> s.copy(boxArt = !s.boxArt)
            SettingRow.LcdFilters -> s.copy(lcdFilters = !s.lcdFilters)
            SettingRow.Handheld -> { if (pressed) { fx.sound(Sfx.Select); fx.openHandheldSettings() }; null }
            SettingRow.EsDe -> { if (pressed && !fileAccess) { fx.sound(Sfx.Select); fx.openAllFilesAccess() }; null }
            SettingRow.SetHome -> { if (pressed) { fx.sound(Sfx.Select); fx.openHomeSettings() }; null }
            SettingRow.Unhide -> {
                if (pressed && hidden.isNotEmpty()) { hidden = emptySet(); fx.hiddenChanged(hidden); fx.sound(Sfx.Select); toast = "Hidden apps are back" }
                null
            }
            SettingRow.Updates -> { if (pressed) { fx.sound(Sfx.Select); toast = "Checking for updates…"; fx.checkUpdates() }; null }
            SettingRow.Test -> { if (pressed) openScreen(Screen.ControllerTest); null }
            SettingRow.GameSpace -> { if (pressed) { if (gameSpace.isEmpty()) toast = if (gamesScanning) "Still looking at your games…" else "No game files to measure" else { fx.sound(Sfx.Select); openOverlay(Overlay.Space(gameSpace)) } }; null }
            SettingRow.LumenData -> { if (pressed) { fx.sound(Sfx.Select); fx.saveLumenData() }; null }
            SettingRow.EmuButtons -> { if (pressed) openOverlay(Overlay.EmuButtons(emulatorButtonRows())); null }
            SettingRow.About -> null
        }
        if (new != null && new != s) {
            settings = new
            fx.sound(Sfx.Move)
            fx.settingsChanged(new)
        }
    }

    private fun openOverlay(o: Overlay) {
        fx.sound(Sfx.Open)
        when (o) {
            Overlay.Quick -> quickIndex = 0
            Overlay.Power -> powerIndex = 0
            Overlay.Perf -> perfIndex = 0
            is Overlay.AppMenu -> menuIndex = 0
            is Overlay.GameMenu -> { menuIndex = 0; fx.findSaveState(o.game) }
            is Overlay.CleanConfirm -> confirmIndex = 1
            is Overlay.GetEmulator -> confirmIndex = 0
            is Overlay.RestoreConfirm -> confirmIndex = 1
            is Overlay.DeleteGame -> confirmIndex = 1
            is Overlay.GameInfo -> panelLine = 0
            Overlay.ReinstallConfirm -> confirmIndex = 1
            is Overlay.WhatsNew -> panelLine = 0
            is Overlay.Report -> panelLine = 0
            is Overlay.Missing -> panelLine = 0
            is Overlay.EmuButtons -> panelLine = 0
            is Overlay.Space, is Overlay.Milestones, is Overlay.Year -> panelLine = 0
            is Overlay.LaunchFailed, is Overlay.Lists -> menuIndex = 0
            is Overlay.Keys -> keyboard.reset(when (o.purpose) { KbPurpose.ProfileName -> settings.profileName; KbPurpose.GameNote -> o.game?.let { notes[it.key] }.orEmpty(); KbPurpose.GameName -> o.game?.title.orEmpty(); KbPurpose.ListRename -> o.list.orEmpty(); else -> "" })
            is Overlay.Confirm -> confirmIndex = 1
        }
        overlay = o
    }

    private fun handleOverlay(o: Overlay, p: Pad) {
        if (p == Pad.Back || ((p == Pad.Menu || p == Pad.Home) && o == Overlay.Quick)) {
            fx.sound(Sfx.Back)
            overlay = when (o) {
                Overlay.Power, Overlay.Perf -> Overlay.Quick
                is Overlay.Confirm -> Overlay.Power
                is Overlay.GameInfo -> Overlay.GameMenu(o.game)
                is Overlay.Lists -> Overlay.GameMenu(o.game)
                else -> null
            }
            if (o is Overlay.Lists) menuIndex = gameActions(o.game).indexOf(GameAction.Lists).coerceAtLeast(0)
            if (o is Overlay.Keys && o.purpose == KbPurpose.GameNote && noteThenResume) { noteThenResume = false; fx.resumeLast() }
            if (o is Overlay.GameInfo) menuIndex = gameActions(o.game).indexOf(GameAction.Info).coerceAtLeast(0)
            return
        }
        when (o) {
            Overlay.Quick -> {
                val cards = quickCards()
                when (p) {
                    Pad.Left -> if (quickIndex > 0) { quickIndex--; fx.sound(Sfx.Move) }
                    Pad.Right -> if (quickIndex < cards.lastIndex) { quickIndex++; fx.sound(Sfx.Move) }
                    Pad.Confirm -> activateQuick(cards[quickIndex.coerceIn(0, cards.lastIndex)])
                    Pad.Up, Pad.Down -> when (cards.getOrNull(quickIndex)) {
                        QuickCard.Volume -> changeSetting(SettingRow.Volume, if (p == Pad.Up) 1 else -1)
                        QuickCard.Brightness -> changeSetting(SettingRow.Brightness, if (p == Pad.Up) 1 else -1)
                        else -> {}
                    }
                    else -> {}
                }
            }
            Overlay.Power -> {
                val all = PowerAction.entries
                when (p) {
                    // On the sleep timer row (the last one), left and right make it shorter or longer.
                    Pad.Left, Pad.Right -> if (powerIndex == all.size && rootAvailable) setSleepTimer(sleepTimerStep(sleepAt, System.currentTimeMillis(), if (p == Pad.Right) 1 else -1, wrap = false))
                        else if (p == Pad.Left) { if (powerIndex > 0) { powerIndex--; fx.sound(Sfx.Move) } } else if (powerIndex < all.size) { powerIndex++; fx.sound(Sfx.Move) }
                    Pad.Up -> if (powerIndex > 0) { powerIndex--; fx.sound(Sfx.Move) }
                    Pad.Down -> if (powerIndex < all.size) { powerIndex++; fx.sound(Sfx.Move) } // the last row is the sleep timer
                    Pad.Confirm -> {
                        if (!rootAvailable) { toast = "Power controls need root"; return }
                        if (powerIndex == all.size) { setSleepTimer(sleepTimerStep(sleepAt, System.currentTimeMillis(), 1, wrap = true)); return }
                        val a = all[powerIndex]
                        if (a == PowerAction.Sleep) { overlay = null; fx.sound(Sfx.Select); fx.power(a) } else openOverlay(Overlay.Confirm(a))
                    }
                    else -> {}
                }
            }
            is Overlay.Confirm -> when (p) {
                Pad.Left, Pad.Up -> { move(confirmIndex != 0); confirmIndex = 0 }
                Pad.Right, Pad.Down -> { move(confirmIndex != 1); confirmIndex = 1 }
                Pad.Confirm -> if (confirmIndex == 0) { overlay = null; fx.sound(Sfx.Select); fx.power(o.action) } else { fx.sound(Sfx.Back); overlay = Overlay.Power }
                else -> {}
            }
            Overlay.Perf -> {
                val modes = PerfMode.entries
                when (p) {
                    Pad.Up, Pad.Left -> if (perfIndex > 0) { perfIndex--; fx.sound(Sfx.Move) }
                    Pad.Down, Pad.Right -> if (perfIndex < modes.lastIndex) { perfIndex++; fx.sound(Sfx.Move) }
                    Pad.Confirm -> {
                        if (!rootAvailable) { toast = "Performance modes need root"; return }
                        fx.sound(Sfx.Select); fx.applyPerfNow(modes[perfIndex]); overlay = null
                    }
                    else -> {}
                }
            }
            // Reading panels: up and down scroll a long text, any other button closes it.
            is Overlay.WhatsNew, is Overlay.Report, is Overlay.Missing, is Overlay.EmuButtons, is Overlay.Space, is Overlay.Milestones, is Overlay.Year -> when (p) {
                Pad.Up -> if (panelLine > 0) { panelLine--; fx.sound(Sfx.Move) }
                Pad.Down -> if (panelLine < panelLines) { panelLine++; fx.sound(Sfx.Move) }
                else -> { overlay = null; fx.sound(Sfx.Back) }
            }
            Overlay.ReinstallConfirm -> when (p) {
                Pad.Left, Pad.Up -> { move(confirmIndex != 0); confirmIndex = 0 }
                Pad.Right, Pad.Down -> { move(confirmIndex != 1); confirmIndex = 1 }
                Pad.Confirm -> { overlay = null; if (confirmIndex == 0) { fx.sound(Sfx.Select); fx.reinstallEmulators() } else fx.sound(Sfx.Back) }
                else -> {}
            }
            is Overlay.GameInfo -> when (p) {
                Pad.Up -> if (panelLine > 0) { panelLine--; fx.sound(Sfx.Move) }
                Pad.Down -> if (panelLine < panelLines) { panelLine++; fx.sound(Sfx.Move) }
                Pad.Back, Pad.Confirm -> {
                    fx.sound(Sfx.Back)
                    overlay = Overlay.GameMenu(o.game); menuIndex = gameActions(o.game).indexOf(GameAction.Info).coerceAtLeast(0)
                }
                else -> {}
            }
            is Overlay.DeleteGame -> when (p) {
                Pad.Left, Pad.Up -> { move(confirmIndex != 0); confirmIndex = 0 }
                Pad.Right, Pad.Down -> { move(confirmIndex != 1); confirmIndex = 1 }
                Pad.Confirm -> {
                    overlay = null
                    if (confirmIndex == 0) {
                        fx.sound(Sfx.Select); fx.deleteGame(o.game)
                        games = games.filter { it.key != o.game.key }
                        toast = "${o.game.title} deleted"
                        clampFocus()
                    } else fx.sound(Sfx.Back)
                }
                else -> {}
            }
            is Overlay.RestoreConfirm -> when (p) {
                Pad.Left, Pad.Up -> { move(confirmIndex != 0); confirmIndex = 0 }
                Pad.Right, Pad.Down -> { move(confirmIndex != 1); confirmIndex = 1 }
                Pad.Confirm -> { overlay = null; if (confirmIndex == 0) { fx.sound(Sfx.Select); backupBusy = true; toast = "Restoring…"; fx.restoreBackup(o.backup.path) } else fx.sound(Sfx.Back) }
                else -> {}
            }
            is Overlay.GetEmulator -> when (p) {
                Pad.Left, Pad.Up -> { move(confirmIndex != 0); confirmIndex = 0 }
                Pad.Right, Pad.Down -> { move(confirmIndex != 1); confirmIndex = 1 }
                Pad.Confirm -> { overlay = null; if (confirmIndex == 0) { fx.sound(Sfx.Select); fx.setUpEmulators(o.game) } else fx.sound(Sfx.Back) }
                else -> {}
            }
            is Overlay.Lists -> {
                val names = listNames()
                when (p) {
                    Pad.Up, Pad.Left -> if (menuIndex > 0) { menuIndex--; fx.sound(Sfx.Move) }
                    Pad.Down, Pad.Right -> if (menuIndex < names.size) { menuIndex++; fx.sound(Sfx.Move) }
                    Pad.Confirm -> names.getOrNull(menuIndex)?.let { n ->
                        val on = o.game.key !in lists[n].orEmpty()
                        lists = toggleInList(lists, n, o.game.key); fx.listsChanged(lists); fx.sound(Sfx.Select)
                        toast = if (on) "Added to $n" else if (n in lists) "Taken out of $n" else "Taken out of $n (the list was empty, so it's gone)"
                        menuIndex = menuIndex.coerceAtMost(listNames().size)
                        if (!on && libTab == LibTab.MyList(n) && screen == Screen.Library) clampFocus()
                    } ?: openOverlay(Overlay.Keys(KbPurpose.ListName, game = o.game))
                    Pad.Options -> names.getOrNull(menuIndex)?.let { n -> fx.sound(Sfx.Select); openOverlay(Overlay.Keys(KbPurpose.ListRename, game = o.game, list = n)) }
                    else -> {}
                }
            }
            is Overlay.LaunchFailed -> {
                val opts = launchFailedOptions(o)
                when (p) {
                    Pad.Up, Pad.Left -> if (menuIndex > 0) { menuIndex--; fx.sound(Sfx.Move) }
                    Pad.Down, Pad.Right -> if (menuIndex < opts.lastIndex) { menuIndex++; fx.sound(Sfx.Move) }
                    Pad.Confirm -> {
                        overlay = null
                        when (opts.getOrNull(menuIndex)) {
                            "Try again" -> launchGame(o.game)
                            "Try another emulator" -> { cyclePlayer(o.game, 1); launchGame(o.game) }
                            "Check BIOS files" -> { openTool(Tool.Bios); biosFocus = o.game.platform; focusBiosRow() }
                            else -> { fx.sound(Sfx.Select); fx.setUpEmulators(o.game) }
                        }
                    }
                    else -> {}
                }
            }
            is Overlay.Keys -> when (keyboard.handle(p)) {
                Keyboard.Result.Done -> {
                    overlay = null; fx.sound(Sfx.Select)
                    when (o.purpose) {
                        KbPurpose.WifiPassword -> o.wifi?.let { toast = "Connecting to ${it.ssid}…"; fx.connectWifi(it, keyboard.text) }
                        KbPurpose.ProfileName -> keyboard.text.trim().takeIf { it.isNotEmpty() }?.let { settings = settings.copy(profileName = it.take(20)); fx.settingsChanged(settings) }
                        KbPurpose.GameNote -> o.game?.let { g ->
                            val text = keyboard.text.trim().take(NOTE_MAX)
                            notes = if (text.isEmpty()) notes - g.key else notes + (g.key to text)
                            fx.notesChanged(notes)
                            toast = if (text.isEmpty()) "Note removed" else "Note saved. It shows on Home when you pick this game."
                            if (noteThenResume) { noteThenResume = false; toast = if (text.isEmpty()) "Note removed" else "Note saved"; fx.resumeLast() }
                        }
                        KbPurpose.ListName -> o.game?.let { g ->
                            val name = keyboard.text.trim().take(LIST_NAME_MAX)
                            if (name.isNotEmpty()) {
                                val existing = lists.keys.firstOrNull { it.equals(name, ignoreCase = true) }
                                if (existing == null || g.key !in lists[existing].orEmpty()) { lists = toggleInList(lists, name, g.key); fx.listsChanged(lists) }
                                checkMilestones()
                                toast = "Added to ${existing ?: name}. It's a tab in the Library now."
                            }
                        }
                        KbPurpose.ListRename -> o.list?.let { old ->
                            val new = keyboard.text.trim().take(LIST_NAME_MAX)
                            if (new != old) {
                                val wasTab = libTab == LibTab.MyList(old)
                                lists = renameList(lists, old, new); fx.listsChanged(lists)
                                val now = lists.keys.firstOrNull { it.equals(new, ignoreCase = true) }
                                toast = when { new.isEmpty() -> "Deleted the list $old (its games are still in your Library)"; now != new -> "Merged $old into $now"; else -> "Renamed to $new" }
                                if (wasTab) libTab = now?.let { LibTab.MyList(it) } ?: libTabs().first()
                            }
                            o.game?.let { g -> overlay = Overlay.Lists(g); menuIndex = listNames().indexOf(lists.keys.firstOrNull { it.equals(new, ignoreCase = true) }).coerceAtLeast(0) }
                        }
                        KbPurpose.GameName -> o.game?.let { g ->
                            val text = keyboard.text.trim().take(NAME_MAX)
                            val original = g.fileTitle ?: g.title
                            // Empty, or the file's own name again, means "back to the original".
                            val reset = text.isEmpty() || text == original
                            if (reset || text != g.title) {
                                names = if (reset) names - g.key else names + (g.key to text)
                                fx.namesChanged(names)
                                toast = if (reset) "Back to $original" else "Renamed to $text"
                            }
                        }
                    }
                }
                Keyboard.Result.Cancel -> { overlay = null; fx.sound(Sfx.Back); if (o.purpose == KbPurpose.GameNote && noteThenResume) { noteThenResume = false; fx.resumeLast() } }
                Keyboard.Result.Changed -> fx.sound(Sfx.Move)
                else -> fx.sound(Sfx.Move)
            }
            is Overlay.CleanConfirm -> when (p) {
                Pad.Left, Pad.Up -> { move(confirmIndex != 0); confirmIndex = 0 }
                Pad.Right, Pad.Down -> { move(confirmIndex != 1); confirmIndex = 1 }
                Pad.Confirm -> {
                    overlay = null
                    if (confirmIndex == 0) { fx.sound(Sfx.Select); cleanupBusy = true; fx.removeApp(o.item) } else fx.sound(Sfx.Back)
                }
                else -> {}
            }
            is Overlay.GameMenu -> {
                val actions = gameActions(o.game)
                when (p) {
                    Pad.Up -> if (menuIndex > 0) { menuIndex--; fx.sound(Sfx.Move) }
                    Pad.Down -> if (menuIndex < actions.lastIndex) { menuIndex++; fx.sound(Sfx.Move) }
                    Pad.Left, Pad.Right -> when (actions[menuIndex]) {
                        GameAction.Emulator -> cyclePlayer(o.game, if (p == Pad.Right) 1 else -1)
                        GameAction.Disc -> cycleDisc(o.game, if (p == Pad.Right) 1 else -1)
                        GameAction.Version -> cycleVersion(o.game, if (p == Pad.Right) 1 else -1)
                        else -> {}
                    }
                    Pad.Confirm -> when (actions[menuIndex]) {
                        GameAction.Play -> { overlay = null; launchGame(o.game) }
                        GameAction.Continue -> { overlay = null; fx.sound(Sfx.Select); fx.continueGame(o.game) }
                        GameAction.Emulator -> cyclePlayer(o.game, 1)
                        GameAction.Disc -> cycleDisc(o.game, 1)
                        GameAction.Version -> cycleVersion(o.game, 1)
                        GameAction.EmulatorForAll -> { fx.sound(Sfx.Select); fx.usePlayerForSystem(o.game); artVersion++; menuIndex = menuIndex.coerceAtMost(gameActions(o.game).lastIndex) }
                        GameAction.Favorite -> {
                            val on = o.game.key !in favorites
                            favorites = if (on) favorites + o.game.key else favorites - o.game.key
                            fx.favoritesChanged(favorites)
                            fx.sound(Sfx.Select)
                            toast = if (on) "${o.game.title} added to Favorites" else "Removed from Favorites"
                            if (!on && libTab == LibTab.Favorites) { overlay = null; clampFocus() }
                        }
                        GameAction.Delete -> openOverlay(Overlay.DeleteGame(o.game))
                        GameAction.Info -> openOverlay(Overlay.GameInfo(o.game))
                        GameAction.Note -> openOverlay(Overlay.Keys(KbPurpose.GameNote, game = o.game))
                        GameAction.Rename -> openOverlay(Overlay.Keys(KbPurpose.GameName, game = o.game))
                        GameAction.ForgetRecent -> {
                            // Off the Recent row and tab (and out of Home's first spots); play time and notes stay.
                            lastUsed = lastUsed - o.game.key; fx.forgetRecent(o.game.key); fx.sound(Sfx.Select)
                            overlay = null; toast = "${o.game.title} is off your Recent games"
                            clampFocus()
                        }
                        GameAction.Lists -> openOverlay(if (lists.isEmpty()) Overlay.Keys(KbPurpose.ListName, game = o.game) else Overlay.Lists(o.game))
                        GameAction.Captures -> {
                            val name = io.github.emotionalleaves.lumen.root.Root.captureTitle(o.game.title).replace('-', ' ')
                            overlay = null; fx.sound(Sfx.Select); openScreen(Screen.Captures); captureGame = name
                        }
                        GameAction.Finished -> {
                            val on = o.game.key !in finished
                            finished = if (on) finished + o.game.key else finished - o.game.key
                            finishedAt = if (on) finishedAt + (o.game.key to System.currentTimeMillis()) else finishedAt - o.game.key
                            fx.finishedChanged(finished); fx.finishedAtChanged(finishedAt); fx.sound(Sfx.Select)
                            val next = if (on) seriesOf(o.game)?.let { s -> playNextGames().firstOrNull { seriesOf(it) == s } } else null
                            toast = if (!on) "Marked as not finished"
                                else "Finished! ${finished.count { k -> visibleGames().any { it.key == k } }} games finished so far" + (next?.let { "  ·  Up next on Home: ${it.title}" } ?: "")
                            if (!on && libTab == LibTab.Finished) { overlay = null; clampFocus() }
                            if (on) checkMilestones()
                        }
                        GameAction.Missing -> { fx.sound(Sfx.Select); overlay = null; fx.findMissing(o.game.platform, systemName(o.game)) }
                        GameAction.Series -> seriesOf(o.game)?.let { s -> openLibrary(LibTab.Series(s)); libIndex = libraryItems().indexOfFirst { it is LibItem.G && it.game.key == o.game.key }.coerceAtLeast(0) }
                        GameAction.Hide -> {
                            hidden = hidden + o.game.key
                            fx.hiddenChanged(hidden)
                            fx.sound(Sfx.Select)
                            toast = "${o.game.title} hidden. Settings can bring it back."
                            overlay = null
                            clampFocus()
                        }
                    }
                    else -> {}
                }
            }
            is Overlay.AppMenu -> {
                val actions = appActions(o.app)
                when (p) {
                    Pad.Up -> if (menuIndex > 0) { menuIndex--; fx.sound(Sfx.Move) }
                    Pad.Down -> if (menuIndex < actions.lastIndex) { menuIndex++; fx.sound(Sfx.Move) }
                    Pad.Left, Pad.Right -> if (actions[menuIndex] == AppAction.Perf) cycleAppPerf(o.app, if (p == Pad.Right) 1 else -1)
                    Pad.Confirm -> activateAppAction(o.app, actions[menuIndex])
                    else -> {}
                }
            }
        }
    }

    private fun activateQuick(c: QuickCard) {
        fx.sound(Sfx.Select)
        when (c) {
            QuickCard.Update -> { overlay = null; toast = "Downloading update…"; fx.installUpdate() }
            QuickCard.SetHome -> { overlay = null; fx.openHomeSettings() }
            QuickCard.Resume -> { overlay = null; fx.resumeLast() }
            QuickCard.GameSettings -> { overlay = null; fx.openGameMenu() }
            QuickCard.CloseGame -> { overlay = null; toast = "Closed ${nowPlaying}"; fx.closeLast(); nowPlaying = null }
            QuickCard.SleepTimer -> { overlay = null; setSleepTimer(0) }
            QuickCard.SaveAndClose -> { overlay = null; toast = "Saving ${nowPlaying}, then closing it…"; fx.saveAndCloseLast(); nowPlaying = null }
            QuickCard.FindGames -> { overlay = null; fx.openAllFilesAccess() }
            QuickCard.Cleanup -> { overlay = null; openCleanup() }
            QuickCard.Captures -> openScreen(Screen.Captures)
            QuickCard.LumenApps -> openLibrary(LibTab.Tools)
            QuickCard.Volume -> { if (volume > 0f) { mutedVolume = volume; volume = 0f } else volume = mutedVolume.takeIf { it > 0f } ?: 0.5f; fx.setVolume(volume) }
            QuickCard.Brightness -> changeSetting(SettingRow.Brightness, 1)
            QuickCard.Handheld -> { overlay = null; fx.openHandheldSettings() }
            QuickCard.Power -> openOverlay(Overlay.Power)
            QuickCard.Performance -> openOverlay(Overlay.Perf)
            QuickCard.Wifi -> if (rootAvailable) openScreen(Screen.Wifi) else { overlay = null; fx.openWifi() }
            QuickCard.Airplane -> if (rootAvailable) {
                airplaneOn = !airplaneOn; fx.setAirplane(airplaneOn); fx.sound(Sfx.Select)
                toast = if (airplaneOn) "Airplane mode on: Wi-Fi and Bluetooth off, longer battery" else "Airplane mode off"
            } else { overlay = null; fx.openAirplaneSettings() }
            QuickCard.LumenSettings -> openScreen(Screen.Settings)
            QuickCard.AndroidSettings -> { overlay = null; fx.openAndroidSettings() }
            QuickCard.ControllerTest -> openScreen(Screen.ControllerTest)
        }
    }

    private fun handleSearch(p: Pad) {
        if (!searchInResults) {
            when (keyboard.handle(p)) {
                Keyboard.Result.Cancel -> back()
                Keyboard.Result.ExitRight, Keyboard.Result.Done -> if (searchResults().isNotEmpty()) { searchInResults = true; searchIndex = 0; fx.sound(Sfx.Move) }
                Keyboard.Result.Changed -> { searchIndex = 0; fx.sound(Sfx.Move) }
                else -> fx.sound(Sfx.Move)
            }
            return
        }
        val results = searchResults()
        when (p) {
            Pad.Back, Pad.Left -> { searchInResults = false; fx.sound(Sfx.Move) }
            Pad.Up -> if (searchIndex > 0) { searchIndex--; fx.sound(Sfx.Move) }
            Pad.Down -> if (searchIndex < results.lastIndex) { searchIndex++; fx.sound(Sfx.Move) }
            Pad.Confirm -> activateHit(results.getOrNull(searchIndex))
            Pad.Options -> when (val it = (results.getOrNull(searchIndex) as? SearchHit.Lib)?.item) {
                is LibItem.A -> openOverlay(Overlay.AppMenu(it.app)); is LibItem.G -> openOverlay(Overlay.GameMenu(it.game)); else -> {}
            }
            else -> {}
        }
    }

    /** Row 0 searches the device for missing BIOS files; the rest show each one's status. */
    private fun handleBios(p: Pad) {
        when (p) {
            Pad.Back -> backToTools()
            Pad.Up -> if (listIndex > 0) { listIndex--; fx.sound(Sfx.Move) }
            Pad.Down -> if (listIndex < bios.size) { listIndex++; fx.sound(Sfx.Move) }
            Pad.Confirm -> if (listIndex == 0) {
                if (biosBusy) toast = "Still looking…"
                else if (bios.none { it.found == null }) toast = "Nothing missing"
                else { fx.sound(Sfx.Select); biosBusy = true; toast = "Looking everywhere for BIOS files…"; fx.findBios() }
            }
            Pad.Menu, Pad.Home -> openOverlay(Overlay.Quick)
            else -> {}
        }
    }

    /** Row 0 sorts loose games into system folders; the rest list space per system. */
    private fun handleFiles(p: Pad) {
        val last = fileStats.size + unknownFolders.take(12).size
        when (p) {
            Pad.Back -> backToTools()
            Pad.Up -> if (listIndex > 0) { listIndex--; fx.sound(Sfx.Move) }
            Pad.Down -> if (listIndex < last) { listIndex++; fx.sound(Sfx.Move) }
            Pad.Confirm -> if (listIndex == 0) when {
                !fileAccess -> toast = "Lumen needs file access first (Settings → Games)"
                filesBusy -> toast = "Still sorting…"
                looseGames == 0 -> toast = "Every game is already in its system's folder"
                else -> { fx.sound(Sfx.Select); filesBusy = true; toast = "Sorting $looseGames game${if (looseGames == 1) "" else "s"}…"; fx.sortLooseGames() }
            } else fileStats.getOrNull(listIndex - 1)?.let { s -> fx.sound(Sfx.Select); fx.findMissing(s.platform, s.name) }
            Pad.Menu, Pad.Home -> openOverlay(Overlay.Quick)
            else -> {}
        }
    }

    /** Row 0 backs up now, row 1 is automatic daily backups, then the backups themselves (A restores, X deletes). */
    private fun handleBackup(p: Pad) {
        val last = backups.size + 1
        when (p) {
            Pad.Back -> backToTools()
            Pad.Up -> if (listIndex > 0) { listIndex--; fx.sound(Sfx.Move) }
            Pad.Down -> if (listIndex < last) { listIndex++; fx.sound(Sfx.Move) }
            Pad.Confirm -> when (listIndex) {
                0 -> if (!rootAvailable) toast = "Needs root" else if (backupBusy) toast = "Still working…" else { fx.sound(Sfx.Select); backupBusy = true; toast = "Backing up your saves…"; fx.backupNow() }
                1 -> changeSetting(SettingRow.AutoBackup, 1)
                else -> backups.getOrNull(listIndex - 2)?.let { openOverlay(Overlay.RestoreConfirm(it)) }
            }
            Pad.Left, Pad.Right -> if (listIndex == 1) changeSetting(SettingRow.AutoBackup, 1)
            Pad.Options -> backups.getOrNull(listIndex - 2)?.let { b ->
                fx.deleteBackup(b.path); backups = backups - b; listIndex = listIndex.coerceAtMost(backups.size + 1); toast = "Backup deleted"; fx.sound(Sfx.Back)
            }
            Pad.Menu, Pad.Home -> openOverlay(Overlay.Quick)
            else -> {}
        }
    }

    /** Built-in apps go back to the Lumen apps tab they were opened from. */
    fun backToTools() { fx.sound(Sfx.Back); libTab = LibTab.Tools; libIndex = 0; screen = Screen.Library }

    private fun handleCaptures(p: Pad) {
        val cols = 4
        val shown = shownCaptures()
        val last = shown.lastIndex
        // L1 / R1: one game's captures at a time, then all of them again.
        if ((p == Pad.L1 || p == Pad.R1) && !captureOpen) {
            val choices = listOf<String?>(null) + captureGames()
            if (choices.size > 1) {
                captureGame = choices[(choices.indexOf(captureGame) + if (p == Pad.R1) 1 else -1).mod(choices.size)]
                captureIndex = 0; fx.sound(Sfx.Move)
            }
            return
        }
        if (captureOpen) {
            when (p) {
                Pad.Back, Pad.Confirm -> { captureOpen = false; fx.sound(Sfx.Back) }
                Pad.Left -> if (captureIndex > 0) { captureIndex--; fx.sound(Sfx.Move) }
                Pad.Right -> if (captureIndex < last) { captureIndex++; fx.sound(Sfx.Move) }
                Pad.Options -> deleteFocusedCapture()
                else -> {}
            }
            return
        }
        when (p) {
            Pad.Back -> back()
            Pad.Left -> if (captureIndex % cols > 0) { captureIndex--; fx.sound(Sfx.Move) }
            Pad.Right -> if (captureIndex < last && captureIndex % cols < cols - 1) { captureIndex++; fx.sound(Sfx.Move) }
            Pad.Up -> if (captureIndex >= cols) { captureIndex -= cols; fx.sound(Sfx.Move) }
            Pad.Down -> if (captureIndex + cols <= last) { captureIndex += cols; fx.sound(Sfx.Move) }
            Pad.Confirm -> shown.getOrNull(captureIndex)?.let { path ->
                fx.sound(Sfx.Select)
                if (path.endsWith(".mp4", true)) fx.playClip(path) else captureOpen = true
            }
            Pad.Options -> deleteFocusedCapture()
            Pad.Menu, Pad.Home -> openOverlay(Overlay.Quick)
            else -> {}
        }
    }

    /** Asks for a capture's picture to be loaded; it lands in [captureThumbs]. */
    fun fxCapture(path: String) { fx.capture(path) }

    private fun deleteFocusedCapture() {
        val path = shownCaptures().getOrNull(captureIndex) ?: return
        fx.deleteCapture(path)
        captures = captures - path
        if (shownCaptures().isEmpty()) captureGame = null
        captureIndex = captureIndex.coerceAtMost((shownCaptures().size - 1).coerceAtLeast(0))
        if (shownCaptures().isEmpty()) captureOpen = false
        toast = "Capture deleted"
        fx.sound(Sfx.Back)
    }

    /** Milestones already reached this run (null until the library is known, so start-up never "reaches" old ones). */
    private var reachedMilestones: Set<String>? = null

    /**
     * Notices milestones reached just now (after playing, finishing a game, making a list) and says so once.
     * The first call with games present only takes note of where things stand.
     */
    fun checkMilestones() {
        if (visibleGames().isEmpty()) return
        val now = milestones().filter { it.earned }.map { it.title }.toSet()
        val before = reachedMilestones
        reachedMilestones = now
        val fresh = if (before == null) emptyList() else (now - before).toList()
        if (fresh.isNotEmpty()) { toast = "★ Milestone reached: ${fresh.joinToString(", ")}"; fx.sound(Sfx.Select) }
    }

    /** Play time per month and game (see YearRecap). */
    var playMonths by mutableStateOf<Map<String, Long>>(emptyMap())

    /** This year so far, from what Lumen keeps. */
    fun yearRecap(today: java.time.LocalDate = java.time.LocalDate.now()) = io.github.emotionalleaves.lumen.data.YearRecap.of(
        today.year, playMonths, playDays, finishedAt.filterKeys { it in finished }, firstSeen, visibleGames().map { it.key }.toSet(),
    )

    /** On Profile: 0 = Change name, 1 = Milestones, 2 = Your year. */
    var profileIndex by mutableStateOf(0)

    /** What Lumen knows that milestones are made of (only games still here count). */
    fun milestones(): List<io.github.emotionalleaves.lumen.data.Milestones.Milestone> {
        val vg = visibleGames(); val keys = vg.map { it.key }.toSet()
        val played = vg.filter { (playTime[it.key] ?: 0L) > 0 }
        val f = io.github.emotionalleaves.lumen.data.Milestones.Facts(
            totalMs = totalPlayTime(), longestGameMs = played.maxOfOrNull { playTime[it.key] ?: 0L } ?: 0L, games = vg.size,
            systemsPlayed = played.map { it.platform }.distinct().size, finished = vg.count { it.key in finished },
            bestStreak = io.github.emotionalleaves.lumen.data.PlayLog.bestStreak(playDays), lists = lists.size,
            notes = notes.keys.count { it in keys }, daysPlayed = playLog.keys.map { it.substringBefore('|') }.toSet().size.coerceAtLeast(playDays.size),
        )
        return io.github.emotionalleaves.lumen.data.Milestones.of(f).sortedBy { !it.earned }
    }

    private fun handleProfile(p: Pad) = when (p) {
        Pad.Back -> back()
        Pad.Up -> if (profileIndex > 0) { profileIndex--; fx.sound(Sfx.Move) } else {}
        Pad.Down -> if (profileIndex < 2) { profileIndex++; fx.sound(Sfx.Move) } else {}
        Pad.Confirm -> when (profileIndex) { 1 -> openOverlay(Overlay.Milestones(milestones())); 2 -> openOverlay(Overlay.Year(yearRecap())); else -> openOverlay(Overlay.Keys(KbPurpose.ProfileName)) }
        Pad.Menu, Pad.Home -> openOverlay(Overlay.Quick)
        else -> {}
    }

    /** Row 0 turns Wi-Fi on or off; the networks follow. */
    private fun handleWifi(p: Pad) {
        val last = wifiNetworks.size
        when (p) {
            Pad.Back -> { fx.sound(Sfx.Back); screen = Screen.Settings }
            Pad.Up -> if (listIndex > 0) { listIndex--; fx.sound(Sfx.Move) }
            Pad.Down -> if (listIndex < last) { listIndex++; fx.sound(Sfx.Move) }
            Pad.Options -> { fx.sound(Sfx.Select); fx.loadWifi() }
            Pad.Confirm -> if (listIndex == 0) { wifiOn = !wifiOn; fx.setWifi(wifiOn); fx.sound(Sfx.Select) } else {
                val n = wifiNetworks.getOrNull(listIndex - 1) ?: return
                when {
                    n.connected -> toast = "Connected to ${n.ssid}"
                    n.security == "eap" -> toast = "Work and school networks need Android settings"
                    n.security == "open" || n.saved -> { fx.sound(Sfx.Select); toast = "Connecting to ${n.ssid}…"; fx.connectWifi(n, null) }
                    else -> openOverlay(Overlay.Keys(KbPurpose.WifiPassword, n))
                }
            }
            else -> {}
        }
    }

    /** Row 0 turns Bluetooth on or off, row 1 pairs something new, then paired devices. */
    private fun handleBluetooth(p: Pad) {
        val last = btDevices.size + 1
        when (p) {
            Pad.Back -> { fx.sound(Sfx.Back); screen = Screen.Settings }
            Pad.Up -> if (listIndex > 0) { listIndex--; fx.sound(Sfx.Move) }
            Pad.Down -> if (listIndex < last) { listIndex++; fx.sound(Sfx.Move) }
            Pad.Confirm -> when (listIndex) {
                0 -> { btOn = !btOn; fx.setBluetooth(btOn); fx.sound(Sfx.Select) }
                1 -> { fx.sound(Sfx.Select); fx.openBluetoothPairing() }
                else -> {}
            }
            else -> {}
        }
    }

    fun showWhatsNew(items: List<Pair<String, String>>) { if (items.isNotEmpty()) openOverlay(Overlay.WhatsNew(items)) }

    /** What to do after a failed start; "Check BIOS files" too when the reason given mentions BIOS. */
    fun launchFailedOptions(o: Overlay.LaunchFailed? = overlay as? Overlay.LaunchFailed) =
        listOf("Try again", "Try another emulator", "Set up emulators again") + if (o != null && o.hint.contains("BIOS")) listOf("Check BIOS files") else emptyList()

    /** Called by the activity when Play finds no emulator: offer to set one up instead of a dead end. */
    fun offerEmulator(game: Game) { openOverlay(Overlay.GetEmulator(game)) }

    fun launchFailed(game: Game, player: String, hint: String) { if (overlay == null && screen != Screen.ControllerTest) openOverlay(Overlay.LaunchFailed(game, player, hint)) }

    fun openCleanup() {
        fx.sound(Sfx.Select)
        cleanupIndex = 0; screen = Screen.Cleanup; overlay = null
        fx.loadCleanup()
    }

    /** Row 0 is "Clear app caches"; the apps follow. */
    private fun handleCleanup(p: Pad) {
        val last = cleanupItems.size
        when (p) {
            Pad.Back -> back()
            Pad.Menu, Pad.Home -> openOverlay(Overlay.Quick)
            Pad.Up -> if (cleanupIndex > 0) { cleanupIndex--; fx.sound(Sfx.Move) }
            Pad.Down -> if (cleanupIndex < last) { cleanupIndex++; fx.sound(Sfx.Move) }
            Pad.Confirm -> activateCleanup(cleanupIndex)
            else -> {}
        }
    }

    fun activateCleanup(i: Int) {
        if (cleanupBusy) { toast = "Still working on the last one…"; return }
        if (i == 0) {
            if (!rootAvailable) { toast = "Clearing caches needs root"; return }
            fx.sound(Sfx.Select); cleanupBusy = true; toast = "Clearing caches…"; fx.clearCaches(); return
        }
        val item = cleanupItems.getOrNull(i - 1) ?: return
        if (item.disabled) { fx.sound(Sfx.Select); cleanupBusy = true; fx.turnOnApp(item) } else openOverlay(Overlay.CleanConfirm(item))
    }

    private fun cyclePlayer(game: Game, dir: Int) {
        val opts = playerOptions(game)
        if (opts.size < 2) { toast = if (opts.isEmpty()) "No emulator for this system is installed" else "${opts[0].second} is the only emulator installed for this"; return }
        val now = chosenPlayer(game)?.first
        val next = opts[(opts.indexOfFirst { it.first == now } + dir).mod(opts.size)]
        fx.setPreferredPlayer(game, next.first)
        fx.sound(Sfx.Move)
        artVersion++ // redraw the menu with the new choice
    }

    private fun cycleAppPerf(app: AppEntry, dir: Int) {
        val now = perfModes[app.key] ?: PerfMode.Default
        val next = cycle(PerfMode.entries, now, dir)
        perfModes = if (next == PerfMode.Default) perfModes - app.key else perfModes + (app.key to next)
        fx.appPerfChanged(app, next)
        fx.sound(Sfx.Move)
    }

    private fun activateAppAction(app: AppEntry, a: AppAction) {
        when (a) {
            AppAction.Open -> { overlay = null; launch(app) }
            AppAction.TogglePin -> {
                val on = isOnHome(app)
                if (on) { pinned = pinned - app.key; unpinned = unpinned + app.key; toast = "Removed from Home" }
                else { unpinned = unpinned - app.key; pinned = pinned + app.key; toast = "Added to Home" }
                fx.pinChanged(app, pinned = !on, unpinned = on)
                fx.sound(Sfx.Select)
                overlay = null
                clampFocus()
            }
            AppAction.Perf -> cycleAppPerf(app, 1)
            AppAction.Info -> { overlay = null; fx.sound(Sfx.Select); fx.openAppInfo(app) }
            AppAction.Hide -> {
                hidden = hidden + app.key
                fx.hiddenChanged(hidden)
                fx.sound(Sfx.Select)
                toast = "${app.label} hidden. Settings can bring it back."
                overlay = null
                clampFocus()
            }
        }
    }

    fun clampFocus() {
        homeIndex = homeIndex.coerceIn(0, (homeItems().size - 1).coerceAtLeast(0))
        libIndex = libIndex.coerceIn(0, (libraryItems().size - 1).coerceAtLeast(0))
    }

    // ---- Touch: tapping something focuses it; tapping it again opens it -----------------------------

    fun tapHome(i: Int) {
        if (overlay != null) return
        if (zone == Zone.Row && homeIndex == i) activateHome(homeItems().getOrNull(i))
        else { zone = Zone.Row; homeIndex = i; fx.sound(Sfx.Move) }
    }

    fun tapLibrary(i: Int) {
        if (libIndex == i) activateLib(libraryItems().getOrNull(i)) else { libIndex = i; fx.sound(Sfx.Move) }
    }

    fun tap(p: Pad) = handle(p)

    companion object {
        const val MAX_HOME = 14
        /** Charge limits to pick from; 0 is off. */
        val CHARGE_LIMITS = listOf(0, 80, 85, 90, 95)
    }
}
