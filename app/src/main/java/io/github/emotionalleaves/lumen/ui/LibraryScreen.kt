package io.github.emotionalleaves.lumen.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.rounded.Star
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.emotionalleaves.lumen.BuildConfig
import io.github.emotionalleaves.lumen.data.AppRepository
import io.github.emotionalleaves.lumen.root.Root

private val libraryGridState = androidx.compose.foundation.lazy.grid.LazyGridState()

@Composable
fun LibraryScreen(nav: Nav, dims: Dims) {
    val items = nav.libraryItems()
    val tabs = nav.libTabs()
    val focused = items.getOrNull(nav.libIndex)
    val tint = when (focused) {
        is LibItem.A -> focused.app.tint
        is LibItem.T -> AppRepository.DEFAULT_TINT
        is LibItem.G -> nav.tint(focused.game) ?: systemTint(focused.game.platform)
        null -> AppRepository.DEFAULT_TINT
    }
    Box(Modifier.fillMaxSize()) {
        HeroBackground(tint, null, dims, art = false)
        Column(Modifier.fillMaxSize().padding(top = dims.h * 0.05f)) {
            Row(Modifier.padding(start = dims.pad), verticalAlignment = Alignment.CenterVertically) {
                Text("Library", color = Ink, fontSize = dims.sp(0.062f), fontWeight = FontWeight.Light)
                Spacer(Modifier.width(dims.gap * 1.5f))
                val chips = rememberLazyListState()
                val sel = tabs.indexOf(nav.libTab).coerceAtLeast(0)
                LaunchedEffect(sel) { chips.animateScrollToItem((sel - 1).coerceAtLeast(0)) }
                LazyRow(state = chips, modifier = Modifier.weight(1f), contentPadding = PaddingValues(end = dims.pad)) {
                    itemsIndexed(tabs) { i, t ->
                        val on = i == sel
                        Text(
                            t.label,
                            color = if (on) Night else InkSoft,
                            fontSize = dims.sp(0.036f),
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            modifier = Modifier.padding(end = 8.dp).clip(RoundedCornerShape(50))
                                .background(if (on) Ink else Glass)
                                .clickable { nav.libTab = t; nav.libIndex = 0 }
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }
            }
            Text(
                nav.libSummary(), color = InkFaint, fontSize = dims.sp(0.028f), maxLines = 1,
                modifier = Modifier.padding(start = dims.pad, top = dims.h * 0.008f, bottom = dims.h * 0.006f),
            )
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val cell = dims.h * 0.2f
                val cols = ((maxWidth - dims.pad * 2) / (cell + dims.gap)).toInt().coerceIn(4, 10)
                LaunchedEffect(cols) { nav.libColumns = cols }
                val grid = libraryGridState
                // Art for the next rows loads before you get there.
                LaunchedEffect(nav.libIndex, nav.libTab) {
                    for (i in nav.libIndex - cols..nav.libIndex + cols * 3) (items.getOrNull(i) as? LibItem.G)?.game?.let { nav.art(it) }
                }
                LaunchedEffect(nav.libIndex, nav.libTab) {
                    val visible = grid.layoutInfo.visibleItemsInfo
                    val first = visible.firstOrNull()?.index ?: 0
                    val last = visible.lastOrNull()?.index ?: 0
                    if (nav.libIndex < first + cols || nav.libIndex > last - cols) {
                        grid.animateScrollToItem(((nav.libIndex / cols) - 1).coerceAtLeast(0) * cols)
                    }
                }
                if (items.isEmpty()) {
                    Text(
                        if (nav.libTab is LibTab.Games && nav.gamesScanning) "Looking for games…" else "Nothing in ${nav.libTab.label} yet.",
                        color = InkSoft, fontSize = dims.sp(0.04f), modifier = Modifier.padding(horizontal = dims.pad),
                    )
                }
                LazyVerticalGrid(
                    GridCells.Fixed(cols), state = grid,
                    contentPadding = PaddingValues(start = dims.pad, end = dims.pad, bottom = dims.h * 0.16f, top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(dims.gap),
                    verticalArrangement = Arrangement.spacedBy(dims.gap * 0.8f),
                ) {
                    itemsIndexed(items, key = { _, it -> when (it) { is LibItem.A -> it.app.key; is LibItem.G -> it.game.key; is LibItem.T -> "tool:" + it.tool.name } }) { i, item ->
                        val f = i == nav.libIndex && nav.overlay == null
                        val lift by androidx.compose.animation.core.animateFloatAsState(if (f) 1.07f else 1f, androidx.compose.animation.core.spring(dampingRatio = 0.6f, stiffness = 500f), label = "lift")
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.graphicsLayer { scaleX = lift; scaleY = lift }.clickable(remember { MutableInteractionSource() }, null) { nav.tapLibrary(i) },
                        ) {
                            val label = when (item) {
                                is LibItem.A -> { AppTile(item.app.icon, item.app.tint, f, cell, dims.corner); item.app.label }
                                is LibItem.T -> { ToolTile(item.tool, f, cell, dims); item.tool.label }
                                is LibItem.G -> {
                                    Box {
                                        GameTile(nav.art(item.game), item.game.title, nav.systemName(item.game), nav.tint(item.game) ?: systemTint(item.game.platform), f, cell, dims.corner, fit = true, note = item.game.region.takeIf { io.github.emotionalleaves.lumen.games.PcGames.isPc(item.game) }, badge = nav.badgeFor(item.game))
                                        if (item.game.key in nav.favorites) androidx.compose.material3.Icon(
                                            androidx.compose.material.icons.Icons.Rounded.Star, "Favorite", tint = Color(0xFFFFD45C),
                                            modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(dims.h * 0.045f),
                                        )
                                    }
                                    item.game.title
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                label, color = if (f) Ink else InkSoft, fontSize = dims.sp(0.03f),
                                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                                fontWeight = if (f) FontWeight.SemiBold else FontWeight.Normal,
                            )
                            // Under the focused game: how much you've played it, so you can tell what's in progress at a glance.
                            // (Kept in every game cell but only shown on the focused one, so rows never change height.)
                            if (item is LibItem.G) Text(
                                if (!f) "" else if (nav.sortMode == SortMode.Biggest && nav.sortableTab()) nav.gameSizes[item.game.key]?.takeIf { it > 0 }?.let { bytes(it) } ?: "" else nav.playTime[item.game.key]?.takeIf { it > 0 }?.let { "Played " + hours(it) } ?: if (item.game.key in nav.lastUsed) "Played" else "Not played yet",
                                color = InkFaint, fontSize = dims.sp(0.026f), maxLines = 1, textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
        BottomScrim(dims, Modifier.align(Alignment.BottomCenter))
        HintBar(
            listOf(
                confirmGlyph(nav.settings.nintendoLayout) to if (focused is LibItem.G) "Play" else "Open",
                xGlyph() to "Options",
                yGlyph() to "Search",
                backGlyph(nav.settings.nintendoLayout) to "Back",
                "L1 R1" to if (nav.games.isNotEmpty()) "Tabs" else "Filter",
                *(if (nav.libraryItems().any { it is LibItem.G }) arrayOf("L2 R2" to "Letter") else emptyArray()),
                *(if (nav.sortableTab()) arrayOf("Select" to "Sort: ${nav.sortMode.label}") else emptyArray()),
            ),
            dims,
            Modifier.align(Alignment.BottomStart).padding(start = dims.pad, bottom = dims.h * 0.045f),
        )
        // The letter just jumped to with L2 / R2, big in the middle for a moment.
        nav.letterShown?.let { letter ->
            LaunchedEffect(letter, nav.libIndex) { kotlinx.coroutines.delay(750); nav.letterShown = null }
            Box(Modifier.align(Alignment.Center).size(dims.h * 0.28f).clip(RoundedCornerShape(dims.corner)).background(Night.copy(alpha = 0.8f)), contentAlignment = Alignment.Center) {
                Text(letter.toString(), color = Ink, fontSize = dims.sp(0.16f), fontWeight = FontWeight.Light)
            }
        }
    }
}

fun isCycle(row: SettingRow) = row in setOf(SettingRow.BoxArt, SettingRow.Layout, SettingRow.Sounds, SettingRow.Intro, SettingRow.Bars, SettingRow.Combo, SettingRow.HomePerf)

fun onOff(b: Boolean) = if (b) "On" else "Off"

fun describe(nav: Nav, row: SettingRow): Triple<String, String, String> {
    val s = nav.settings
    val needsRoot = if (nav.rootAvailable) "" else "Needs root"
    return when (row) {
        SettingRow.AutoBackup -> Triple("Back up saves every day", if (nav.rootAvailable) onOff(s.autoBackup) else "Needs root", "Keeps the last 5 in Lumen/Backups")
        SettingRow.GameMenu -> Triple("In-game menu", if (nav.rootAvailable) (if (s.gameMenu) "L3 + R3" else "Off") else "Needs root", "Press both sticks in while playing: save and load states, fast-forward, performance, volume and more")
        SettingRow.ChargeLimit -> Triple(
            "Battery care", if (!nav.rootAvailable) "Needs root" else if (s.chargeLimit == 0) "Off" else "Stop at ${s.chargeLimit}%",
            when {
                !nav.rootAvailable -> "Stops charging at a limit to protect the battery"
                nav.batteryCare == "none" -> "This device's kernel doesn't allow charge control"
                s.chargeLimit == 0 -> "Charges to 100%"
                nav.batteryCare == "threshold" -> "Handled by the device's own charge limit"
                nav.batteryCare != null -> "Pauses charging at ${s.chargeLimit}%, resumes at ${s.chargeLimit - 2}%"
                else -> "Protects the battery when it stays plugged in"
            },
        )
        SettingRow.WhatsNew -> Triple("What's new", "Open", "Recent changes to Lumen")
        SettingRow.Capture -> Triple("Capture button", if (nav.rootAvailable) (if (s.captureButton) "On" else "Off") else "Needs root", "Select + R1 saves a screenshot and Select + L1 starts or stops a clip, inside any game. See them in Quick menu → Captures.")
        SettingRow.Quiet -> Triple("Quiet while playing", if (nav.rootAvailable) onOff(s.quietGames) else "Needs root", "Do Not Disturb and no pop-ups during games, back to normal when you return")
        SettingRow.Haptics -> Triple("Vibration", onOff(s.haptics), "A light tick as you move through menus")
        SettingRow.Snappy -> Triple("Snappy animations", if (nav.rootAvailable) onOff(s.snappy) else "Needs root", "Speeds up Android's own app-switching animations")
        SettingRow.GameBoost -> Triple("Game boost", if (nav.rootAvailable) onOff(s.gameBoost) else "Needs root", "Before a game: close background apps, free memory, full CPU and GPU speed. Undone when you're back.")
        SettingRow.SetupEmus -> Triple("Set up emulators", nav.setupStatus ?: "Run", if (nav.rootAvailable) "Installs RetroArch if needed, its cores for your systems, and console-style settings. Runs by itself on Wi-Fi." else "Needs root")
        SettingRow.Reinstall -> Triple("Reinstall emulators", if (nav.rootAvailable) "Start" else "Needs root", "Saves are backed up, every emulator is removed and installed fresh, then set up again")
        SettingRow.LastLaunch -> Triple("Last launch", "Report", nav.lastLaunch)
        SettingRow.AddFolder -> Triple("Add a ROM folder", "Choose", "If your games are somewhere Lumen didn't look, pick the folder they're in")
        SettingRow.Volume -> Triple("Volume", "${(nav.volume * 100).toInt()}%", "")
        SettingRow.Brightness -> Triple("Brightness", if (nav.rootAvailable) "${(nav.brightness * 100).toInt()}%" else "Needs root", "")
        SettingRow.AndroidTheme -> Triple("Match Android to Lumen", if (!nav.rootAvailable) "Needs root" else onOff(nav.androidTheme), "Dark mode and Lumen's blue in Android's own screens")
        SettingRow.Wifi -> Triple("Wi-Fi", if (nav.wifiOn) "On" else "Off", if (nav.rootAvailable) "Networks, passwords and connecting" else "Opens Android's Wi-Fi settings without root")
        SettingRow.Bluetooth -> Triple("Bluetooth", if (nav.btOn) "On" else "Off", "Headphones and controllers")
        SettingRow.Battery -> nav.battery.let { b -> Triple("Battery", b?.percent?.let { "$it%" } ?: "", listOfNotNull(if (b?.charging == true) "Charging" else "On battery", b?.tempC?.let { "%.0f°C".format(it) }, b?.health?.let { "Health: $it" }).joinToString("  ·  ")) }
        SettingRow.GameSpace -> Triple("Space used by games", if (nav.gameSpace.isEmpty()) "" else bytes(nav.gameSpace.sumOf { it.bytes }), nav.gameSpace.take(2).joinToString("  ·  ") { "${it.system} ${bytes(it.bytes)}" }.ifEmpty { "By system, biggest first" } + if (nav.gameSpace.size > 2) "  ·  press for all" else "")
        SettingRow.LumenData -> Triple("Your Lumen data", if (nav.dataSavedAt > 0) "Saved ${ago(nav.dataSavedAt)}" else "Not saved yet", "Play time, notes, lists and settings · press to save now")
        SettingRow.StorageInfo -> nav.storage.let { st -> Triple("Space", st?.let { "${bytes(it.free)} free" } ?: "", st?.let { "of ${bytes(it.total)}" } ?: "") }
        SettingRow.AndroidSettings -> Triple("Android settings", "Open", "For anything Lumen doesn't cover")
        SettingRow.Games -> Triple(
            "Games",
            when { nav.gamesScanning -> "Looking…"; nav.games.isEmpty() -> "None found"; else -> "${nav.games.size} games" },
            if (nav.romFolders.isEmpty()) (if (!nav.fileAccess) "Lumen needs file access first (System → Root access, or File access below). " else "Searched everywhere on " + nav.searchedPlaces.joinToString(", ") { it.removePrefix("/storage/").replace("emulated/0", "internal storage") } + ". ") + "Press to look again, or add the folder below."
            else "Found in " + folderSummary(nav.romFolders) + ". Press to look again.",
        )
        SettingRow.RootAccess -> Triple("Root access", if (nav.rootAvailable) "Granted" else "Ask", if (nav.rootAvailable) "Lumen uses it for setup, power, performance, clean-up and silent updates" else "Press to ask again, then tap Grant")
        SettingRow.Cleanup -> Triple("Clean up", "Open", "Remove apps you don't use and clear caches")
        SettingRow.BoxArt -> Triple("Download box art", onOff(s.boxArt), "Free covers and screenshots from the libretro thumbnail library, downloaded while online and kept on the device")
        SettingRow.LcdFilters -> Triple("Handheld screen filters", onOff(s.lcdFilters), "Game Boy, Game Boy Color and GBA games look like the real LCD screen (RetroArch). Off removes Lumen's filters; your own are kept")
        SettingRow.ArtNow -> Triple(
            "Download all pictures now",
            nav.artProgress?.let { (have, done, all) -> if (done < all) "$done of $all checked" else "$have of $all have box art" } ?: "",
            "Gets every game's cover and screenshot now (internet needed once), so they're all there offline. Games with no art get drawn covers",
        )
        SettingRow.Handheld -> Triple("Handheld settings", "Open", "Retroid's own fan, performance and controller settings")
        SettingRow.Layout -> Triple(
            "Buttons",
            buttonsValue(nav.controllerStyle, s.nintendoLayout),
            if (nav.controllerStyle == io.github.emotionalleaves.lumen.input.ControllerStyle.Other) "Swap if confirm and back feel backwards"
            else "Follows the Retroid's controller style (Handheld settings > Input), in Lumen and RetroArch. A swaps confirm and back",
        )
        SettingRow.Sounds -> Triple("Menu sounds", onOff(s.sounds), "")
        SettingRow.HomeMusic -> Triple("Home music", onOff(s.homeMusic), "Soft music while you're in Lumen's menus")
        SettingRow.Intro -> Triple("Startup intro", onOff(s.intro), "")
        SettingRow.Bars -> Triple(
            "Full screen everywhere", onOff(s.hideBarsEverywhere),
            needsRoot.ifEmpty { if (Root.globalImmersiveSupported) "Hides status and navigation bars in every app" else "Android 11 and newer removed this. Lumen itself always stays full screen." },
        )
        SettingRow.Combo -> Triple("Button combo to come back here", s.combo.label, needsRoot.ifEmpty { "Works inside games and emulators" })
        SettingRow.HomePerf -> Triple("Performance mode at Home", s.homePerf.label, needsRoot.ifEmpty { "Used whenever you're back here; each game can have its own" })
        SettingRow.EsDe -> Triple(
            "File access",
            when { nav.fileAccess -> "Allowed"; nav.rootAvailable -> "Granting…"; else -> "Allow" },
            if (nav.fileAccess) "Lets Lumen find your games and ES-DE's art" else "Needed to find your games. Press to allow.",
        )
        SettingRow.SetHome -> Triple("Make Lumen your home screen", "Open", "Pick Lumen and choose Always")
        SettingRow.Unhide -> Triple("Bring back hidden apps", if (nav.hidden.isEmpty()) "None hidden" else "${nav.hidden.size} hidden", "")
        SettingRow.Updates -> Triple("Check for updates", nav.update?.let { "v${it.version} ready" } ?: "", "")
        SettingRow.Test -> Triple("Controller test", "Open", "Shows exactly what each button sends")
        SettingRow.EmuButtons -> nav.emulatorButtonRows().let { rows ->
            Triple("Buttons in each emulator", if (rows.isEmpty()) "None installed" else "${rows.count { it.second }} of ${rows.size} set", "Which emulators Lumen keeps in step with Retro and Xbox mode")
        }
        SettingRow.About -> Triple("Lumen", "v${BuildConfig.VERSION_NAME}", if (nav.rootAvailable) "Root access: granted" else "Root access: not granted")
    }
}

@Composable
fun ControllerTestScreen(nav: Nav, dims: Dims) {
    Box(Modifier.fillMaxSize().background(Night).padding(horizontal = dims.pad, vertical = dims.h * 0.05f)) {
        Column {
            Text("Controller test", color = Ink, fontSize = dims.sp(0.062f), fontWeight = FontWeight.Light)
            Text("Press anything. Back or Start leaves.", color = InkSoft, fontSize = dims.sp(0.036f))
            Spacer(Modifier.height(dims.h * 0.03f))
            if (nav.testLog.isEmpty()) Text("Waiting for input…", color = InkFaint, fontSize = dims.sp(0.04f))
            nav.testLog.takeLast(12).asReversed().forEachIndexed { i, line ->
                Text(line, color = if (i == 0) Ink else InkSoft, fontFamily = FontFamily.Monospace, fontSize = dims.sp(0.034f), maxLines = 1)
            }
        }
    }
}


/**
 * Game folders said briefly: system folders that share a parent are listed once under it,
 * "Download/ROMs: snes, gba, psx" rather than three full paths.
 */
fun folderSummary(paths: List<String>): String =
    paths.groupBy { it.substringBeforeLast('/', "") }.entries.joinToString("; ") { (parent, kids) ->
        if (parent.isEmpty() || kids.size == 1) kids.joinToString(", ") else "$parent: " + kids.joinToString(", ") { it.substringAfterLast('/') }
    }
