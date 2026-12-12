package io.github.emotionalleaves.lumen.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.emotionalleaves.lumen.data.AppEntry
import io.github.emotionalleaves.lumen.data.Combo
import io.github.emotionalleaves.lumen.data.EsGame
import io.github.emotionalleaves.lumen.data.Kind
import io.github.emotionalleaves.lumen.data.PerfMode
import io.github.emotionalleaves.lumen.data.Settings
import io.github.emotionalleaves.lumen.input.Pad
import io.github.emotionalleaves.lumen.update.UpdateInfo

enum class Tab(val label: String) { Games("Games"), Media("Media") }
enum class Screen { Home, Library, Settings, ControllerTest }
enum class Zone { Row, Actions }
enum class Sfx { Move, Select, Back, Open }
enum class PowerAction(val label: String, val question: String) {
    Sleep("Sleep", "Put the device to sleep?"),
    Restart("Restart", "Restart the device now?"),
    PowerOff("Power off", "Turn the device off now?"),
}

enum class LibFilter(val label: String, val kinds: Set<Kind>) {
    All("All", Kind.entries.toSet()),
    Games("Games", setOf(Kind.Frontend, Kind.Game)),
    Emulators("Emulators", setOf(Kind.Emulator)),
    Media("Media", setOf(Kind.Media)),
    Apps("Apps", setOf(Kind.App)),
}

sealed interface HomeItem {
    data class AppTile(val app: AppEntry) : HomeItem
    data object LibraryTile : HomeItem
}

enum class QuickCard(val label: String) {
    Update("Install update"), SetHome("Make Lumen your home screen"), Power("Power"), Performance("Performance"), Wifi("Wi-Fi"),
    LumenSettings("Settings"), AndroidSettings("Android settings"), ControllerTest("Controller test"),
}

enum class SettingRow { Layout, Sounds, Intro, Bars, Combo, HomePerf, EsDe, SetHome, Unhide, Updates, Test, About }

enum class AppAction { Open, TogglePin, Perf, Info, Hide }

sealed interface Overlay {
    data object Quick : Overlay
    data object Power : Overlay
    data object Perf : Overlay
    data class AppMenu(val app: AppEntry) : Overlay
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
}

/**
 * The whole navigation model: which screen is up, what is focused, and what each button does there.
 * It holds no Android objects, so every rule here is covered by plain unit tests.
 */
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

    var screen by mutableStateOf(Screen.Home)
    var overlay by mutableStateOf<Overlay?>(null)

    var tab by mutableStateOf(Tab.Games)
    var homeIndex by mutableStateOf(0)
    var zone by mutableStateOf(Zone.Row)
    var actionIndex by mutableStateOf(0)

    var libFilter by mutableStateOf(LibFilter.All)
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

    fun homeItems(t: Tab = tab): List<HomeItem> {
        val list = visible()
        val chosen = when (t) {
            Tab.Games -> list.filter {
                it.key !in unpinned && (it.key in pinned || it.kind == Kind.Frontend || it.kind == Kind.Emulator || it.kind == Kind.Game)
            }
            Tab.Media -> list.filter { it.kind == Kind.Media && it.key !in unpinned }
        }
        val kindOrder = mapOf(Kind.Frontend to 0, Kind.Game to 1, Kind.Emulator to 2, Kind.Media to 3, Kind.App to 4)
        val sorted = chosen.sortedWith(
            compareByDescending<AppEntry> { lastUsed[it.key] ?: 0L }
                .thenBy { kindOrder[it.kind] ?: 9 }
                .thenBy { it.label.lowercase() },
        ).take(MAX_HOME)
        return sorted.map { HomeItem.AppTile(it) } + HomeItem.LibraryTile
    }

    fun focusedHome(): HomeItem? = homeItems().getOrNull(homeIndex)

    fun libraryItems(f: LibFilter = libFilter): List<AppEntry> = visible().filter { it.kind in f.kinds }

    fun quickCards(): List<QuickCard> = buildList {
        if (update != null) add(QuickCard.Update)
        if (!isDefaultHome) add(QuickCard.SetHome)
        addAll(QuickCard.entries.filter { it != QuickCard.Update && it != QuickCard.SetHome })
    }

    fun settingRows(): List<SettingRow> = SettingRow.entries

    fun appActions(app: AppEntry): List<AppAction> = buildList {
        add(AppAction.Open); add(AppAction.TogglePin)
        if (rootAvailable) add(AppAction.Perf)
        add(AppAction.Info); add(AppAction.Hide)
    }

    fun isOnHome(app: AppEntry) = homeItems(Tab.Games).any { it is HomeItem.AppTile && it.app.key == app.key } ||
        homeItems(Tab.Media).any { it is HomeItem.AppTile && it.app.key == app.key }

    // ---- Input --------------------------------------------------------------------------------------

    fun handle(p: Pad) {
        if (showIntro) { showIntro = false; return }
        toast = null
        val o = overlay
        when {
            o != null -> handleOverlay(o, p)
            screen == Screen.Home -> handleHome(p)
            screen == Screen.Library -> handleLibrary(p)
            screen == Screen.Settings -> handleSettings(p)
            screen == Screen.ControllerTest -> if (p == Pad.Back || p == Pad.Menu) back()
        }
    }

    /** The Home button was pressed while Lumen was already the home app: go back to the start. */
    fun goHome() {
        overlay = null; screen = Screen.Home; zone = Zone.Row; homeIndex = 0; tab = Tab.Games
    }

    private fun back() {
        fx.sound(Sfx.Back)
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
                Zone.Row -> when (p) {
                    Pad.Left -> { val n = (homeIndex - 1).coerceAtLeast(0); move(n != homeIndex); homeIndex = n }
                    Pad.Right -> { val n = (homeIndex + 1).coerceAtMost(items.lastIndex); move(n != homeIndex); homeIndex = n }
                    Pad.Down -> { zone = Zone.Actions; actionIndex = 0; fx.sound(Sfx.Move) }
                    Pad.Confirm -> activateHome(items.getOrNull(homeIndex))
                    Pad.Options -> (items.getOrNull(homeIndex) as? HomeItem.AppTile)?.let { openOverlay(Overlay.AppMenu(it.app)) }
                    Pad.Back -> if (homeIndex != 0) { homeIndex = 0; fx.sound(Sfx.Back) }
                    else -> {}
                }
                Zone.Actions -> {
                    val isApp = items.getOrNull(homeIndex) is HomeItem.AppTile
                    when (p) {
                        Pad.Up, Pad.Back -> { zone = Zone.Row; fx.sound(Sfx.Move) }
                        Pad.Left -> { move(actionIndex != 0); actionIndex = 0 }
                        Pad.Right -> if (isApp) { move(actionIndex != 1); actionIndex = 1 }
                        Pad.Confirm -> if (actionIndex == 1 && isApp) {
                            openOverlay(Overlay.AppMenu((items[homeIndex] as HomeItem.AppTile).app))
                        } else activateHome(items.getOrNull(homeIndex))
                        Pad.Options -> (items.getOrNull(homeIndex) as? HomeItem.AppTile)?.let { openOverlay(Overlay.AppMenu(it.app)) }
                        else -> {}
                    }
                }
            }
        }
    }

    private fun activateHome(item: HomeItem?) {
        when (item) {
            is HomeItem.AppTile -> launch(item.app)
            HomeItem.LibraryTile -> openLibrary(if (tab == Tab.Media) LibFilter.Media else LibFilter.All)
            null -> {}
        }
    }

    fun openLibrary(f: LibFilter) {
        fx.sound(Sfx.Select)
        libFilter = f; libIndex = 0; screen = Screen.Library; overlay = null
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

    private fun handleLibrary(p: Pad) {
        val items = libraryItems()
        val cols = libColumns.coerceAtLeast(1)
        when (p) {
            Pad.Back -> back()
            Pad.Menu, Pad.Home -> openOverlay(Overlay.Quick)
            Pad.L1, Pad.R1 -> {
                val next = LibFilter.entries.getOrElse(libFilter.ordinal + if (p == Pad.R1) 1 else -1) { libFilter }
                if (next != libFilter) { libFilter = next; libIndex = 0; fx.sound(Sfx.Move) }
            }
            Pad.Left -> if (libIndex % cols > 0) { libIndex--; fx.sound(Sfx.Move) }
            Pad.Right -> if (libIndex % cols < cols - 1 && libIndex < items.lastIndex) { libIndex++; fx.sound(Sfx.Move) }
            Pad.Up -> if (libIndex >= cols) { libIndex -= cols; fx.sound(Sfx.Move) }
            Pad.Down -> if (libIndex + cols <= items.lastIndex) { libIndex += cols; fx.sound(Sfx.Move) }
                else if (libIndex / cols < items.lastIndex / cols) { libIndex = items.lastIndex; fx.sound(Sfx.Move) }
            Pad.Confirm -> items.getOrNull(libIndex)?.let { launch(it) }
            Pad.Options -> items.getOrNull(libIndex)?.let { openOverlay(Overlay.AppMenu(it)) }
        }
    }

    private fun handleSettings(p: Pad) {
        val rows = settingRows()
        when (p) {
            Pad.Back -> back()
            Pad.Menu, Pad.Home -> openOverlay(Overlay.Quick)
            Pad.Up -> if (settingsIndex > 0) { settingsIndex--; fx.sound(Sfx.Move) }
            Pad.Down -> if (settingsIndex < rows.lastIndex) { settingsIndex++; fx.sound(Sfx.Move) }
            Pad.Left -> changeSetting(rows[settingsIndex], -1)
            Pad.Right -> changeSetting(rows[settingsIndex], +1)
            Pad.Confirm -> changeSetting(rows[settingsIndex], +1, pressed = true)
            else -> {}
        }
    }

    private fun <T> cycle(values: List<T>, current: T, dir: Int): T =
        values[(values.indexOf(current) + dir).mod(values.size)]

    fun changeSetting(row: SettingRow, dir: Int, pressed: Boolean = false) {
        val s = settings
        val new = when (row) {
            SettingRow.Layout -> s.copy(nintendoLayout = !s.nintendoLayout)
            SettingRow.Sounds -> s.copy(sounds = !s.sounds)
            SettingRow.Intro -> s.copy(intro = !s.intro)
            SettingRow.Bars -> if (rootAvailable) s.copy(hideBarsEverywhere = !s.hideBarsEverywhere) else { toast = "Needs root"; null }
            SettingRow.Combo -> if (rootAvailable) s.copy(combo = cycle(Combo.entries, s.combo, dir)) else { toast = "Needs root"; null }
            SettingRow.HomePerf -> if (rootAvailable) s.copy(homePerf = cycle(PerfMode.entries, s.homePerf, dir)) else { toast = "Needs root"; null }
            SettingRow.EsDe -> { if (pressed && !rootAvailable && !esAccess) { fx.sound(Sfx.Select); fx.openAllFilesAccess() }; null }
            SettingRow.SetHome -> { if (pressed) { fx.sound(Sfx.Select); fx.openHomeSettings() }; null }
            SettingRow.Unhide -> {
                if (pressed && hidden.isNotEmpty()) { hidden = emptySet(); fx.hiddenChanged(hidden); fx.sound(Sfx.Select); toast = "Hidden apps are back" }
                null
            }
            SettingRow.Updates -> { if (pressed) { fx.sound(Sfx.Select); toast = "Checking for updates…"; fx.checkUpdates() }; null }
            SettingRow.Test -> { if (pressed) { fx.sound(Sfx.Select); testLog.clear(); screen = Screen.ControllerTest }; null }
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
                else -> null
            }
            return
        }
        when (o) {
            Overlay.Quick -> {
                val cards = quickCards()
                when (p) {
                    Pad.Left -> if (quickIndex > 0) { quickIndex--; fx.sound(Sfx.Move) }
                    Pad.Right -> if (quickIndex < cards.lastIndex) { quickIndex++; fx.sound(Sfx.Move) }
                    Pad.Confirm -> activateQuick(cards[quickIndex.coerceIn(0, cards.lastIndex)])
                    else -> {}
                }
            }
            Overlay.Power -> {
                val all = PowerAction.entries
                when (p) {
                    Pad.Up, Pad.Left -> if (powerIndex > 0) { powerIndex--; fx.sound(Sfx.Move) }
                    Pad.Down, Pad.Right -> if (powerIndex < all.lastIndex) { powerIndex++; fx.sound(Sfx.Move) }
                    Pad.Confirm -> {
                        if (!rootAvailable) { toast = "Power controls need root"; return }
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
            QuickCard.Power -> openOverlay(Overlay.Power)
            QuickCard.Performance -> openOverlay(Overlay.Perf)
            QuickCard.Wifi -> { overlay = null; fx.openWifi() }
            QuickCard.LumenSettings -> { overlay = null; settingsIndex = 0; screen = Screen.Settings }
            QuickCard.AndroidSettings -> { overlay = null; fx.openAndroidSettings() }
            QuickCard.ControllerTest -> { overlay = null; testLog.clear(); screen = Screen.ControllerTest }
        }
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
        if (libIndex == i) libraryItems().getOrNull(i)?.let { launch(it) } else { libIndex = i; fx.sound(Sfx.Move) }
    }

    fun tap(p: Pad) = handle(p)

    companion object { const val MAX_HOME = 14 }
}
