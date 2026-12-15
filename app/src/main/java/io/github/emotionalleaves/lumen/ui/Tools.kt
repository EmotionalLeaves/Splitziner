package io.github.emotionalleaves.lumen.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.emotionalleaves.lumen.input.Pad

/** Screens for the built-in apps that are lists of rows (BIOS check, Save backup, Game files). */
@Composable
fun ToolScreen(nav: Nav, dims: Dims, screen: Screen) {
    when (screen) {
        Screen.Bios -> BiosScreen(nav, dims)
        Screen.Backup -> BackupScreen(nav, dims)
        Screen.Files -> FilesScreen(nav, dims)
        else -> MonitorScreen(nav, dims)
    }
}

/** The shared frame: title, a note, a scrolling list, and the hint bar. */
@Composable
fun ToolFrame(nav: Nav, dims: Dims, tint: Int, title: String, note: String, rows: List<@Composable (Boolean) -> Unit>) {
    val list = rememberLazyListState()
    LaunchedEffect(nav.listIndex) { list.animateScrollToItem((nav.listIndex - 2).coerceAtLeast(0)) }
    Box(Modifier.fillMaxSize()) {
        HeroBackground(tint, null, dims, art = false)
        Column(Modifier.fillMaxSize().padding(top = dims.h * 0.05f)) {
            Row(Modifier.padding(horizontal = dims.pad), verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = Ink, fontSize = dims.sp(0.062f), fontWeight = FontWeight.Light)
            }
            Text(note, color = InkFaint, fontSize = dims.sp(0.032f), modifier = Modifier.padding(horizontal = dims.pad, vertical = 6.dp))
            LazyColumn(state = list, contentPadding = PaddingValues(start = dims.pad, end = dims.pad, bottom = dims.h * 0.22f), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                itemsIndexed(rows) { i, row -> row(i == nav.listIndex && nav.overlay == null) }
            }
        }
        BottomScrim(dims, Modifier.align(Alignment.BottomCenter))
        HintBar(listOf(confirmGlyph(nav.settings.nintendoLayout) to "Choose", backGlyph(nav.settings.nintendoLayout) to "Back"), dims,
            Modifier.align(Alignment.BottomStart).padding(start = dims.pad, bottom = dims.h * 0.045f))
    }
}

@Composable
fun ToolRow(nav: Nav, i: Int, focused: Boolean, dims: Dims, icon: ImageVector, iconTint: Color, title: String, sub: String, value: String) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(dims.corner))
            .background(if (focused) GlassStrong else Color(0x0FFFFFFF))
            .border(if (focused) 2.dp else 0.dp, if (focused) Ink else Color.Transparent, RoundedCornerShape(dims.corner))
            .clickable { nav.listIndex = i; nav.tap(Pad.Confirm) }
            .padding(horizontal = dims.gap * 1.2f, vertical = dims.h * 0.022f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = iconTint, modifier = Modifier.size(dims.h * 0.055f))
        Spacer(Modifier.width(dims.gap))
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, fontSize = dims.sp(0.04f), fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub.isNotEmpty()) Text(sub, color = InkFaint, fontSize = dims.sp(0.03f), maxLines = 2)
        }
        Text(value, color = if (focused) Ink else InkSoft, fontSize = dims.sp(0.036f))
    }
}

@Composable
fun BiosScreen(nav: Nav, dims: Dims) {
    androidx.compose.runtime.LaunchedEffect(nav.bios) { nav.focusBiosRow() }
    val missing = nav.bios.count { it.found == null && it.req.required }
    val rows = mutableListOf<@Composable (Boolean) -> Unit>()
    rows += { f -> ToolRow(nav, 0, f, dims, Icons.Rounded.Search, Ink, "Find missing BIOS on this device", "Searches everywhere, including emulators' own folders with root, and puts them in place", if (nav.biosBusy) "Looking…" else "Find") }
    nav.bios.forEachIndexed { i, st ->
        rows += { f ->
            val ok = st.found != null
            ToolRow(nav, i + 1, f, dims,
                if (ok) Icons.Rounded.CheckCircle else if (st.req.required) Icons.Rounded.ErrorOutline else Icons.Rounded.RadioButtonUnchecked,
                if (ok) Color(0xFF5BD18B) else if (st.req.required) Color(0xFFFFB45C) else InkFaint,
                st.req.label, if (ok) st.found!! else "Any of: " + st.req.files.joinToString(", "),
                if (ok) "Ready" else if (st.req.required) "Missing" else "Optional")
        }
    }
    ToolFrame(nav, dims, 0xFF6A4BD0.toInt(), "BIOS check",
        when {
            nav.bios.isEmpty() -> "None of your systems need a BIOS. Nothing to do."
            missing == 0 -> "Everything your systems need is in place."
            else -> "$missing needed BIOS file${if (missing == 1) "" else "s"} missing. Lumen can't download BIOS files; if you have them anywhere on the device, Find puts them in place."
        }, rows)
}

@Composable
fun BackupScreen(nav: Nav, dims: Dims) {
    val rows = mutableListOf<@Composable (Boolean) -> Unit>()
    rows += { f -> ToolRow(nav, 0, f, dims, Icons.Rounded.Backup, Ink, "Back up now", "Saves and save states from RetroArch (including those next to your ROMs), Dolphin, PPSSPP, DuckStation, NetherSX2, Azahar and Eden", if (nav.backupBusy) "Working…" else if (nav.rootAvailable) "Back up" else "Needs root") }
    rows += { f -> ToolRow(nav, 1, f, dims, Icons.Rounded.Schedule, Ink, "Back up every day", "Automatic, quietly, keeping the last 5", if (nav.settings.autoBackup) "On" else "Off") }
    nav.backups.forEachIndexed { i, b ->
        rows += { f -> ToolRow(nav, i + 2, f, dims, Icons.Rounded.Restore, InkSoft, java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(java.util.Date(b.time)), "${bytes(b.bytes)}  ·  A restores, X deletes", "") }
    }
    ToolFrame(nav, dims, 0xFF1F8F6A.toInt(), "Save backup",
        if (nav.backups.isEmpty()) "No backups yet. Backups go in Lumen/Backups on internal storage." else "${nav.backups.size} backup${if (nav.backups.size == 1) "" else "s"} in Lumen/Backups. Restoring replaces your current saves with the ones in that backup.", rows)
}

/** One system's line in the library check: games, duplicates merged, files its emulators can't open. */
fun systemCheck(s: io.github.emotionalleaves.lumen.games.SystemFiles, skipped: Map<String, Int>, coverage: Pair<Int, Int>? = null): String = buildList {
    add("${s.games} game${if (s.games == 1) "" else "s"}")
    if (coverage != null && coverage.second > 0) add("${coverage.first} of the ${coverage.second} best-known")
    if (s.merged > 0) add("${s.merged} duplicate${if (s.merged == 1) "" else "s"} merged")
    val n = skipped.values.sum()
    if (n > 0) add("$n file${if (n == 1) "" else "s"} skipped: " + skipped.entries.sortedByDescending { it.value }.take(3).joinToString { "${it.key} ×${it.value}" } + " (not a type its emulators open)")
}.joinToString("  ·  ")

@Composable
fun FilesScreen(nav: Nav, dims: Dims) {
    val rows = mutableListOf<@Composable (Boolean) -> Unit>()
    rows += { f -> ToolRow(nav, 0, f, dims, Icons.Rounded.DriveFileMove, Ink, "Sort loose games",
        if (nav.looseGames == 0) "Every game is already in its system's folder" else "${nav.looseGames} game${if (nav.looseGames == 1) " is" else "s are"} outside a system folder (in Download, say). Moves them in, disc tracks included.",
        when { nav.filesBusy -> "Sorting…"; nav.looseGames == 0 -> "Done"; else -> "Sort" }) }
    nav.fileStats.forEachIndexed { i, s ->
        rows += { f -> ToolRow(nav, i + 1, f, dims, Icons.Rounded.SportsEsports, InkSoft, s.name, systemCheck(s, nav.skippedFiles[s.platform].orEmpty(), nav.coverage[s.platform]), bytes(s.bytes)) }
    }
    // Folders that look like they hold games but whose name isn't a system Lumen knows.
    nav.unknownFolders.take(12).forEachIndexed { i, (path, n) ->
        rows += { f -> ToolRow(nav, nav.fileStats.size + 1 + i, f, dims, Icons.Rounded.DriveFileMove, 0xFFE0A030.toInt().let { Color(it) },
            "Not a system folder: ${path.substringAfterLast('/')}",
            "$n game files in $path that aren't in any system. Rename the folder to its system (for example gba, snes, psx, genesis) and rescan.", "") }
    }
    val total = nav.fileStats.sumOf { it.bytes }
    ToolFrame(nav, dims, 0xFFC98A1E.toInt(), "Game files",
        if (nav.fileStats.isEmpty()) "Measuring your games…" else "${nav.fileStats.sumOf { it.games }} games using ${bytes(total)}. Press ${confirmGlyph(nav.settings.nintendoLayout)} on a system to see the well-known games you don't have yet.", rows)
}
