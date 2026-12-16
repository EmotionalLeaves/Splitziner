package io.github.emotionalleaves.lumen.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.VideogameAsset
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.ui.unit.Dp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.emotionalleaves.lumen.data.AppRepository

private fun catIcon(c: SettingsCat): ImageVector = when (c) {
    SettingsCat.Games -> Icons.Rounded.VideogameAsset
    SettingsCat.Home -> Icons.Rounded.Home
    SettingsCat.Controllers -> Icons.Rounded.SportsEsports
    SettingsCat.Sound -> Icons.AutoMirrored.Rounded.VolumeUp
    SettingsCat.Screen -> Icons.Rounded.BrightnessMedium
    SettingsCat.Network -> Icons.Rounded.Wifi
    SettingsCat.Power -> Icons.Rounded.BatteryChargingFull
    SettingsCat.Storage -> Icons.Rounded.SdStorage
    SettingsCat.System -> Icons.Rounded.Info
}

private fun rowBg(f: Boolean, dims: Dims) = Modifier.fillMaxWidth().clip(RoundedCornerShape(dims.corner))
    .background(if (f) GlassStrong else Color(0x0FFFFFFF))
    .border(if (f) 2.dp else 0.dp, if (f) Ink else Color.Transparent, RoundedCornerShape(dims.corner))

/** Settings: sections down the left, that section's settings on the right. */
@Composable
fun SettingsScreen(nav: Nav, dims: Dims) {
    val cats = SettingsCat.entries
    val items = nav.settingItems()
    val list = rememberLazyListState()
    LaunchedEffect(nav.settingsIndex, nav.settingsCat) { list.animateScrollToItem((nav.settingsIndex - 2).coerceAtLeast(0)) }
    Box(Modifier.fillMaxSize()) {
        HeroBackground(AppRepository.DEFAULT_TINT, null, dims, art = false)
        Row(Modifier.fillMaxSize().padding(top = dims.h * 0.05f)) {
            Column(Modifier.width(dims.w * 0.3f).padding(start = dims.pad)) {
                Text("Settings", color = Ink, fontSize = dims.sp(0.062f), fontWeight = FontWeight.Light)
                Spacer(Modifier.height(dims.h * 0.025f))
                cats.forEachIndexed { i, c ->
                    val on = i == nav.settingsCat
                    val f = on && !nav.settingsInRows && nav.overlay == null
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(dims.corner))
                            .background(if (f) Ink else if (on) Glass else Color.Transparent)
                            .clickable { nav.settingsCat = i; nav.settingsIndex = 0; nav.settingsInRows = true }
                            .padding(horizontal = dims.gap, vertical = dims.h * 0.014f),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(catIcon(c), null, tint = if (f) Night else Ink, modifier = Modifier.size(dims.h * 0.048f))
                        Spacer(Modifier.width(dims.gap * 0.8f))
                        Text(c.label, color = if (f) Night else if (on) Ink else InkSoft, fontSize = dims.sp(0.035f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            LazyColumn(
                state = list,
                contentPadding = PaddingValues(start = dims.gap * 1.5f, end = dims.pad, top = dims.h * 0.1f, bottom = dims.h * 0.22f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                itemsIndexed(items) { i, item ->
                    val f = nav.settingsInRows && i == nav.settingsIndex && nav.overlay == null
                    val (label, value, note) = when (item) {
                        is SettingItem.Row -> describe(nav, item.row)
                        is SettingItem.Emu -> {
                            nav.artVersion
                            val game = nav.visibleGames().firstOrNull { it.platform == item.platform }
                            Triple(nav.systemLabel(item.platform), game?.let { nav.chosenPlayer(it)?.second } ?: "None installed", "Emulator for ${nav.systemLabel(item.platform)} games")
                        }
                    }
                    val adjustable = nav.isAdjustable(item)
                    Column(
                        rowBg(f, dims).clickable { nav.settingsInRows = true; nav.settingsIndex = i; nav.changeItem(item, 1, pressed = true) }
                            .padding(horizontal = dims.gap * 1.2f, vertical = dims.h * 0.024f),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(label, color = Ink, fontSize = dims.sp(0.04f), fontWeight = FontWeight.Medium)
                                if (note.isNotEmpty()) Text(note, color = InkFaint, fontSize = dims.sp(0.03f))
                            }
                            if (value.isNotEmpty()) Text(if (f && adjustable) "‹  $value  ›" else value, color = if (f) Ink else InkSoft, fontSize = dims.sp(0.038f))
                        }
                        val level = (item as? SettingItem.Row)?.row?.let { if (it == SettingRow.Volume) nav.volume else if (it == SettingRow.Brightness && nav.rootAvailable) nav.brightness else null }
                        if (level != null) {
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(progress = { level }, modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)), color = Ink, trackColor = Glass)
                        }
                    }
                }
            }
        }
        BottomScrim(dims, Modifier.align(Alignment.BottomCenter))
        HintBar(
            listOf(confirmGlyph(nav.settings.nintendoLayout) to "Choose", "◀ ▶" to "Change", "L1 R1" to "Section", backGlyph(nav.settings.nintendoLayout) to "Back"),
            dims, Modifier.align(Alignment.BottomStart).padding(start = dims.pad, bottom = dims.h * 0.045f),
        )
    }
}

/** The d-pad keyboard used by Search, Wi-Fi passwords and the profile name. */
@Composable
fun KeyboardView(nav: Nav, kb: Keyboard, focused: Boolean, dims: Dims, modifier: Modifier = Modifier, secret: Boolean = false) {
    Column(modifier) {
        Text(
            (if (secret) "•".repeat(kb.text.length) else kb.text).ifEmpty { " " } + if (focused) "▏" else "",
            color = Ink, fontSize = dims.sp(0.05f), maxLines = 1,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(dims.corner)).background(Glass).padding(horizontal = dims.gap, vertical = dims.h * 0.02f),
        )
        Spacer(Modifier.height(dims.gap * 0.6f))
        val key = dims.h * 0.085f
        Keyboard.ROWS.forEachIndexed { r, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(bottom = 4.dp)) {
                row.forEachIndexed { c, _ ->
                    val f = focused && kb.row == r && kb.col == c
                    Box(
                        Modifier.size(key).clip(RoundedCornerShape(8.dp)).background(if (f) Ink else Glass)
                            .clickable { kb.row = r; kb.col = c; nav.tap(io.github.emotionalleaves.lumen.input.Pad.Confirm) },
                        contentAlignment = Alignment.Center,
                    ) { Text(kb.keyAt(r, c), color = if (f) Night else Ink, fontSize = dims.sp(0.04f)) }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Keyboard.SPECIAL.forEachIndexed { c, label ->
                val f = focused && kb.row == Keyboard.ROWS.size && kb.col == c
                val wide = if (label == Keyboard.SPACE) 4f else 2f
                Box(
                    Modifier.height(key).width(key * wide + 4.dp * (wide - 1)).clip(RoundedCornerShape(8.dp))
                        .background(if (f) Ink else if (label == Keyboard.SHIFT && kb.shift) GlassStrong else Glass)
                        .clickable { kb.row = Keyboard.ROWS.size; kb.col = c; nav.tap(io.github.emotionalleaves.lumen.input.Pad.Confirm) },
                    contentAlignment = Alignment.Center,
                ) { Text(label, color = if (f) Night else Ink, fontSize = dims.sp(0.036f)) }
            }
        }
    }
}

@Composable
fun SearchScreen(nav: Nav, dims: Dims) {
    val results = nav.searchResults()
    Box(Modifier.fillMaxSize()) {
        HeroBackground(AppRepository.DEFAULT_TINT, null, dims, art = false)
        Row(Modifier.fillMaxSize().padding(start = dims.pad, end = dims.pad, top = dims.h * 0.05f)) {
            // A fixed width for the keyboard side: its text box fills its width, and without a limit it took
            // the whole screen and left the results no room at all.
            Column(Modifier.width(dims.w * 0.52f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Search, null, tint = Ink, modifier = Modifier.size(dims.h * 0.06f))
                    Spacer(Modifier.width(8.dp))
                    Text("Search", color = Ink, fontSize = dims.sp(0.062f), fontWeight = FontWeight.Light)
                }
                Spacer(Modifier.height(dims.gap * 0.6f))
                KeyboardView(nav, nav.keyboard, !nav.searchInResults && nav.overlay == null, dims)
            }
            Spacer(Modifier.width(dims.gap * 1.5f))
            // Keep the focused result on screen as the pad moves through up to 40 of them.
            val resultList = rememberLazyListState()
            val header = if (results.isNotEmpty() && nav.keyboard.text.isBlank()) 1 else 0
            LaunchedEffect(nav.searchIndex, nav.searchInResults) { if (nav.searchInResults) resultList.animateScrollToItem((nav.searchIndex + header - 1).coerceAtLeast(0)) }
            LazyColumn(Modifier.weight(1f).fillMaxHeight(), state = resultList, contentPadding = PaddingValues(top = dims.h * 0.1f, bottom = dims.h * 0.2f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (results.isEmpty()) item {
                    Text(if (nav.keyboard.text.isBlank()) "Find games, apps, systems, settings and actions. Words in any order, or initials like \"smw\"."
                        else "Nothing matches \"${nav.keyboard.text}\".", color = InkSoft, fontSize = dims.sp(0.036f))
                } else if (nav.keyboard.text.isBlank()) item {
                    Text("Recently played", color = InkSoft, fontSize = dims.sp(0.034f))
                }
                itemsIndexed(results) { i, hit ->
                    val f = nav.searchInResults && i == nav.searchIndex && nav.overlay == null
                    val tile = dims.h * 0.1f
                    Row(rowBg(f, dims).clickable { nav.searchInResults = true; nav.searchIndex = i; nav.tap(io.github.emotionalleaves.lumen.input.Pad.Confirm) }.padding(dims.gap * 0.6f), verticalAlignment = Alignment.CenterVertically) {
                        val (title, sub) = when (hit) {
                            is SearchHit.Lib -> when (val item = hit.item) {
                                is LibItem.G -> { GameTile(nav.art(item.game), item.game.title, nav.systemName(item.game), nav.tint(item.game) ?: systemTint(item.game.platform), false, tile, dims.corner * 0.5f, fit = true, note = item.game.region.takeIf { io.github.emotionalleaves.lumen.games.PcGames.isPc(item.game) }, badge = nav.badgeFor(item.game)); item.game.title to nav.systemName(item.game) }
                                is LibItem.A -> { AppTile(item.app.icon, item.app.tint, false, tile, dims.corner * 0.5f); item.app.label to item.app.kind.label }
                                is LibItem.T -> { ToolTile(item.tool, false, tile, dims); item.tool.label to "Lumen app" }
                            }
                            is SearchHit.System -> { SearchIcon(Icons.Rounded.SportsEsports, systemTint(hit.platform), tile, dims); hit.name to "${hit.count} game${if (hit.count == 1) "" else "s"}  ·  System" }
                            is SearchHit.MyList -> { SearchIcon(Icons.AutoMirrored.Rounded.PlaylistPlay, 0xFF3A8FB0.toInt(), tile, dims); hit.name to "${hit.count} game${if (hit.count == 1) "" else "s"}  ·  Your list" }
                            is SearchHit.Series -> { SearchIcon(Icons.Rounded.CollectionsBookmark, 0xFFB0703A.toInt(), tile, dims); hit.name to "${hit.count} games  ·  Series" }
                            is SearchHit.Setting -> { SearchIcon(Icons.Rounded.Settings, 0xFF4A5568.toInt(), tile, dims); hit.label to "Setting  ·  ${hit.cat.label}" + (hit.detail.takeIf { it.isNotBlank() }?.let { "  ·  $it" } ?: "") }
                            is SearchHit.Action -> { SearchIcon(Icons.Rounded.Bolt, 0xFF2F5BD3.toInt(), tile, dims); hit.card.label to "Quick action" }
                            SearchHit.Surprise -> { SearchIcon(Icons.Rounded.Shuffle, 0xFF7A4FD3.toInt(), tile, dims); "Surprise me" to "A random game you haven't played lately" }
                        }
                        Spacer(Modifier.width(dims.gap))
                        Column {
                            Text(title, color = Ink, fontSize = dims.sp(0.038f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(sub, color = InkFaint, fontSize = dims.sp(0.03f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        HintBar(
            listOf(confirmGlyph(nav.settings.nintendoLayout) to "Type", xGlyph() to "Delete", "☰" to "Results", backGlyph(nav.settings.nintendoLayout) to "Back"),
            dims, Modifier.align(Alignment.BottomStart).padding(start = dims.pad, bottom = dims.h * 0.045f),
        )
    }
}

fun hours(ms: Long): String {
    val m = ms / 60_000
    return if (m < 60) "$m min" else if (m % 60 == 0L) "${m / 60} h" else "${m / 60} h ${m % 60} min"
}

@Composable
fun ProfileScreen(nav: Nav, dims: Dims) {
    // Only games and apps still on the device: a deleted game would show up as a bare file name.
    val known = androidx.compose.runtime.remember(nav.games, nav.apps) { (nav.games.map { it.key } + nav.apps.map { it.key }).toSet() }
    val top = nav.playTime.entries.filter { it.key in known }.sortedByDescending { it.value }.take(3).map { it.key to it.value }
    val weekTop = io.github.emotionalleaves.lumen.data.PlayLog.topThisWeek(nav.playLog, java.time.LocalDate.now(), 50).filter { it.first in known }.take(3)
    val shown = weekTop.ifEmpty { top }
    Box(Modifier.fillMaxSize()) {
        HeroBackground(0xFF3A5BD9.toInt(), null, dims, art = false)
        Row(Modifier.fillMaxSize().padding(horizontal = dims.pad, vertical = dims.h * 0.08f)) {
            Column(Modifier.width(dims.w * 0.32f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(dims.h * 0.3f).clip(CircleShape).background(Color(0xFF3A5BD9)), contentAlignment = Alignment.Center) {
                    Text(nav.settings.profileName.take(1).uppercase(), color = Ink, fontSize = dims.sp(0.14f), fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(dims.gap))
                Text(nav.settings.profileName, color = Ink, fontSize = dims.sp(0.06f), fontWeight = FontWeight.Light, textAlign = TextAlign.Center)
                Spacer(Modifier.height(dims.gap))
                Pill("Change name", nav.overlay == null && nav.profileIndex == 0, dims, Modifier.clickable { nav.profileIndex = 0; nav.tap(io.github.emotionalleaves.lumen.input.Pad.Confirm) })
                Spacer(Modifier.height(dims.gap * 0.6f))
                val ms = androidx.compose.runtime.remember(nav.playTime, nav.finished, nav.games, nav.lists, nav.notes, nav.playDays) { nav.milestones() }
                Pill("Milestones  ${ms.count { it.earned }} of ${ms.size}", nav.overlay == null && nav.profileIndex == 1, dims, Modifier.clickable { nav.profileIndex = 1; nav.tap(io.github.emotionalleaves.lumen.input.Pad.Confirm) })
                Spacer(Modifier.height(dims.gap * 0.6f))
                Pill("Your ${java.time.LocalDate.now().year}", nav.overlay == null && nav.profileIndex == 2, dims, Modifier.clickable { nav.profileIndex = 2; nav.tap(io.github.emotionalleaves.lumen.input.Pad.Confirm) })
            }
            Spacer(Modifier.width(dims.gap * 2))
            Column(Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(dims.gap)) {
                    Stat("${nav.visibleGames().size}", "games", dims, Modifier.weight(1f))
                    Stat("${nav.visibleGames().map { it.platform }.distinct().size}", "systems", dims, Modifier.weight(1f))
                    Stat(hours(nav.totalPlayTime()), "played", dims, Modifier.weight(1f))
                    nav.visibleGames().count { it.key in nav.finished }.takeIf { it > 0 }?.let { Stat("$it", "finished", dims, Modifier.weight(1f)) }
                    val streak = io.github.emotionalleaves.lumen.data.PlayLog.streak(nav.playDays, java.time.LocalDate.now())
                    val best = io.github.emotionalleaves.lumen.data.PlayLog.bestStreak(nav.playDays)
                    if (streak >= 2) Stat("$streak", if (best > streak) "streak · best $best" else "day streak", dims, Modifier.weight(1f))
                }
                Spacer(Modifier.height(dims.gap))
                // This month's finished games (dated ones) after the week's play: the small wins, in one line.
                val monthStart = java.time.LocalDate.now().withDayOfMonth(1).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                val finishedThisMonth = nav.visibleGames().count { g -> g.key in nav.finished && (nav.finishedAt[g.key] ?: 0L) >= monthStart }
                listOfNotNull(
                    io.github.emotionalleaves.lumen.data.PlayLog.recap(io.github.emotionalleaves.lumen.data.PlayLog.week(nav.playLog, java.time.LocalDate.now(), compare = true), ::hours),
                    finishedThisMonth.takeIf { it > 0 }?.let { "$it game${if (it == 1) "" else "s"} finished this month" },
                ).takeIf { it.isNotEmpty() }?.joinToString("  ·  ")?.let {
                    Text(it, color = InkSoft, fontSize = dims.sp(0.032f))
                    Spacer(Modifier.height(dims.gap * 0.4f))
                }
                // Where your time goes, by system ("GBA 12 h · SNES 3 h"), once more than one system has some.
                nav.systemTime().takeIf { it.size >= 2 }?.let { st ->
                    Text(st.joinToString("  ·  ") { (s, ms) -> "$s ${hours(ms)}" }, color = InkFaint, fontSize = dims.sp(0.03f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(dims.gap * 0.4f))
                }
                WeekChart(nav, dims)
                Spacer(Modifier.height(dims.gap * 0.8f))
                Text(if (weekTop.isNotEmpty()) "Most played this week" else "Most played", color = InkSoft, fontSize = dims.sp(0.036f))
                Spacer(Modifier.height(6.dp))
                if (shown.isEmpty()) Text("Play something and it shows up here.", color = InkFaint, fontSize = dims.sp(0.034f))
                shown.forEach { (key, ms) ->
                    val game = nav.games.firstOrNull { it.key == key }
                    val app = nav.apps.firstOrNull { it.key == key }
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        when {
                            game != null -> GameTile(nav.art(game), game.title, nav.systemName(game), nav.tint(game) ?: systemTint(game.platform), false, dims.h * 0.09f, dims.corner * 0.5f, fit = true, note = game.region.takeIf { io.github.emotionalleaves.lumen.games.PcGames.isPc(game) }, badge = nav.badgeFor(game))
                            app != null -> AppTile(app.icon, app.tint, false, dims.h * 0.09f, dims.corner * 0.5f)
                        }
                        Spacer(Modifier.width(dims.gap))
                        Text(game?.title ?: app?.label ?: key.substringAfterLast('/'), color = Ink, fontSize = dims.sp(0.036f), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(hours(ms), color = InkSoft, fontSize = dims.sp(0.034f))
                    }
                }
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String, dims: Dims, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(dims.corner)).background(Glass).padding(dims.gap)) {
        Text(value, color = Ink, fontSize = dims.sp(0.05f), fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(label, color = InkSoft, fontSize = dims.sp(0.032f), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun WifiScreen(nav: Nav, dims: Dims) {
    ListScreen(nav, dims, "Wi-Fi", if (nav.wifiLoading) "Looking for networks…" else "X looks again") {
        listRow(0, nav, dims, Icons.Rounded.Wifi, "Wi-Fi", if (nav.wifiOn) "On" else "Off", null)
        nav.wifiNetworks.forEachIndexed { i, n ->
            listRow(i + 1, nav, dims, if (n.security == "open") Icons.Rounded.Wifi else Icons.Rounded.Lock, n.ssid,
                when { n.connected -> "Connected"; n.saved -> "Saved"; else -> "${n.signal}%" },
                listOfNotNull(if (n.security == "open") "Open" else n.security.uppercase(), if (n.connected) "${n.signal}% signal" else null).joinToString("  ·  "))
        }
    }
}

@Composable
fun BluetoothScreen(nav: Nav, dims: Dims) {
    ListScreen(nav, dims, "Bluetooth", "Paired devices") {
        listRow(0, nav, dims, Icons.Rounded.Bluetooth, "Bluetooth", if (nav.btOn) "On" else "Off", null)
        listRow(1, nav, dims, Icons.Rounded.Bluetooth, "Pair a new device", "Open", "Uses Android's pairing screen")
        nav.btDevices.forEachIndexed { i, d -> listRow(i + 2, nav, dims, Icons.Rounded.Bluetooth, d.name, if (d.connected) "Connected" else "Paired", null) }
    }
}

@Composable
private fun ListScreen(nav: Nav, dims: Dims, title: String, note: String, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        HeroBackground(AppRepository.DEFAULT_TINT, null, dims, art = false)
        Column(Modifier.fillMaxSize().padding(horizontal = dims.pad, vertical = dims.h * 0.05f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = Ink, fontSize = dims.sp(0.062f), fontWeight = FontWeight.Light)
                Spacer(Modifier.weight(1f))
                Text(note, color = InkFaint, fontSize = dims.sp(0.032f))
            }
            Spacer(Modifier.height(dims.gap))
            val scroll = androidx.compose.foundation.rememberScrollState()
            LaunchedEffect(nav.listIndex) { scroll.animateScrollTo(((nav.listIndex - 2).coerceAtLeast(0) * dims.h.value * 0.16f * 2.5f).toInt()) }
            Column(Modifier.weight(1f).verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(6.dp)) { content(); Spacer(Modifier.height(dims.h * 0.2f)) }
        }
        HintBar(
            listOf(confirmGlyph(nav.settings.nintendoLayout) to "Choose", backGlyph(nav.settings.nintendoLayout) to "Back"),
            dims, Modifier.align(Alignment.BottomStart).padding(start = dims.pad, bottom = dims.h * 0.045f),
        )
    }
}


@Composable
private fun listRow(i: Int, nav: Nav, dims: Dims, icon: ImageVector, title: String, value: String, note: String?) {
    val f = nav.listIndex == i && nav.overlay == null
    Row(rowBg(f, dims).clickable { nav.listIndex = i; nav.tap(io.github.emotionalleaves.lumen.input.Pad.Confirm) }.padding(horizontal = dims.gap * 1.2f, vertical = dims.h * 0.024f), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Ink, modifier = Modifier.size(dims.h * 0.055f))
        Spacer(Modifier.width(dims.gap))
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, fontSize = dims.sp(0.04f), fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!note.isNullOrEmpty()) Text(note, color = InkFaint, fontSize = dims.sp(0.03f))
        }
        Text(value, color = if (f) Ink else InkSoft, fontSize = dims.sp(0.038f))
    }
}

/** Screenshots taken with the capture button, newest first. A opens one big, X deletes. */
@Composable
fun CapturesScreen(nav: Nav, dims: Dims) {
    Box(Modifier.fillMaxSize()) {
        HeroBackground(AppRepository.DEFAULT_TINT, null, dims, art = false)
        Column(Modifier.fillMaxSize().padding(horizontal = dims.pad, vertical = dims.h * 0.05f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Captures", color = Ink, fontSize = dims.sp(0.062f), fontWeight = FontWeight.Light)
                Spacer(Modifier.weight(1f))
                Text(listOfNotNull(nav.captureGame, "${nav.shownCaptures().size}", if (nav.captureGames().isNotEmpty()) "L1 R1 one game at a time" else null, "In a game: Select + R1 screenshot, Select + L1 start/stop a clip").joinToString("  ·  "), color = InkFaint, fontSize = dims.sp(0.032f))
            }
            Spacer(Modifier.height(dims.gap))
            if (nav.captures.isEmpty()) Text("No captures yet. While playing, Select + R1 saves a screenshot and Select + L1 records a clip.", color = InkSoft, fontSize = dims.sp(0.04f))
            val grid = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
            LaunchedEffect(nav.captureIndex) { grid.animateScrollToItem(((nav.captureIndex / 4) - 1).coerceAtLeast(0) * 4) }
            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                androidx.compose.foundation.lazy.grid.GridCells.Fixed(4), state = grid,
                horizontalArrangement = Arrangement.spacedBy(dims.gap * 0.7f), verticalArrangement = Arrangement.spacedBy(dims.gap * 0.7f),
                contentPadding = PaddingValues(bottom = dims.h * 0.2f),
            ) {
                val shown = nav.shownCaptures()
                items(shown.size) { i ->
                    val path = shown[i]
                    val f = i == nav.captureIndex && !nav.captureOpen && nav.overlay == null
                    Box(
                        Modifier.fillMaxWidth().height(dims.h * 0.22f).clip(RoundedCornerShape(dims.corner * 0.6f)).background(Glass)
                            .border(if (f) 2.5.dp else 0.dp, if (f) Ink else Color.Transparent, RoundedCornerShape(dims.corner * 0.6f))
                            .clickable { nav.captureIndex = i; nav.tap(io.github.emotionalleaves.lumen.input.Pad.Confirm) },
                    ) {
                        nav.captureThumbs[path]?.let { Image(it, null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                            ?: run { nav.fxCapture(path) }
                        io.github.emotionalleaves.lumen.root.Root.captureInfo(path.substringAfterLast('/'))?.first?.let { game ->
                            Text(game, color = Ink, fontSize = dims.sp(0.026f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Night.copy(alpha = 0.6f)).padding(horizontal = dims.gap * 0.5f, vertical = 2.dp))
                        }
                        if (path.endsWith(".mp4", true)) Icon(
                            androidx.compose.material.icons.Icons.Rounded.PlayCircle, "Clip", tint = Ink,
                            modifier = Modifier.align(Alignment.Center).size(dims.h * 0.08f),
                        )
                    }
                }
            }
        }
        if (nav.captureOpen) nav.shownCaptures().getOrNull(nav.captureIndex)?.let { path ->
            Box(Modifier.fillMaxSize().background(Night), contentAlignment = Alignment.Center) {
                nav.captureThumbs[path]?.let { Image(it, null, contentScale = androidx.compose.ui.layout.ContentScale.Fit, modifier = Modifier.fillMaxSize()) }
                Text(captureLabel(path), color = InkSoft, fontSize = dims.sp(0.032f), modifier = Modifier.align(Alignment.TopStart).padding(dims.pad))
            }
        }
        HintBar(
            listOf(confirmGlyph(nav.settings.nintendoLayout) to (if (nav.captureOpen) "Close" else "View"), xGlyph() to "Delete", backGlyph(nav.settings.nintendoLayout) to "Back"),
            dims, Modifier.align(Alignment.BottomStart).padding(start = dims.pad, bottom = dims.h * 0.045f),
        )
    }
}


fun toolIcon(t: Tool): ImageVector = when (t) {
    Tool.Monitor -> Icons.Rounded.Speed
    Tool.Bios -> Icons.Rounded.Memory
    Tool.Backup -> Icons.Rounded.Backup
    Tool.Files -> Icons.Rounded.FolderOpen
    Tool.Steam -> Icons.Rounded.SportsEsports
    Tool.GeForceNow, Tool.Boosteroid -> Icons.Rounded.Cloud
}

private fun toolTint(t: Tool) = when (t) {
    Tool.Monitor -> 0xFFC2453A; Tool.Bios -> 0xFF6A4BD0; Tool.Backup -> 0xFF1F8F6A; Tool.Files -> 0xFFC98A1E
    Tool.Steam -> 0xFF1B4F8A; Tool.GeForceNow -> 0xFF5E9E1A; Tool.Boosteroid -> 0xFF6B3FD1
}.toInt()

/** A built-in app's tile: its icon on its own color, same shape as every other tile. */
@Composable
fun ToolTile(t: Tool, focused: Boolean, size: androidx.compose.ui.unit.Dp, dims: Dims) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(dims.corner))
            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(toolTint(t)), androidx.compose.ui.graphics.lerp(Color(toolTint(t)), Night, 0.7f))))
            .border(if (focused) 2.5.dp else 1.dp, if (focused) Ink else Color(0x26FFFFFF), RoundedCornerShape(dims.corner)),
        contentAlignment = Alignment.Center,
    ) { Icon(toolIcon(t), t.label, tint = Ink, modifier = Modifier.size(size * 0.45f)) }
}

/** A small line chart of recent values, for the Device monitor. */
@Composable
fun Sparkline(values: List<Float>, max: Float, modifier: Modifier) {
    androidx.compose.foundation.Canvas(modifier) {
        if (values.size < 2) return@Canvas
        val step = size.width / (60 - 1).coerceAtLeast(1)
        val path = androidx.compose.ui.graphics.Path()
        values.takeLast(60).forEachIndexed { i, v ->
            val x = size.width - (values.takeLast(60).size - 1 - i) * step
            val y = size.height * (1f - (v / max).coerceIn(0f, 1f))
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, Ink.copy(alpha = 0.85f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()))
    }
}

@Composable
private fun VitalCard(title: String, value: String, sub: String, history: List<Float>?, max: Float, dims: Dims, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(dims.corner)).background(Glass).padding(dims.gap)) {
        Text(title, color = InkSoft, fontSize = dims.sp(0.03f))
        Text(value, color = Ink, fontSize = dims.sp(0.055f), fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(sub, color = InkFaint, fontSize = dims.sp(0.027f), maxLines = 1)
        if (history != null) { Spacer(Modifier.height(4.dp)); Sparkline(history, max, Modifier.fillMaxWidth().height(dims.h * 0.07f)) }
    }
}

@Composable
fun MonitorScreen(nav: Nav, dims: Dims) {
    val v = nav.vitals.lastOrNull()
    fun deg(f: Float?) = f?.let { "%.0f°C".format(it) } ?: "—"
    Box(Modifier.fillMaxSize()) {
        HeroBackground(0xFFC2453A.toInt(), null, dims, art = false)
        Column(Modifier.fillMaxSize().padding(horizontal = dims.pad, vertical = dims.h * 0.05f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Device monitor", color = Ink, fontSize = dims.sp(0.062f), fontWeight = FontWeight.Light)
                Spacer(Modifier.weight(1f))
                Text(if (nav.rootAvailable) "Live, every second" else "Live · some readings need root", color = InkFaint, fontSize = dims.sp(0.032f))
            }
            Spacer(Modifier.height(dims.gap))
            if (v == null) { Text("Reading…", color = InkSoft, fontSize = dims.sp(0.04f)); return@Column }
            val gap = Arrangement.spacedBy(dims.gap * 0.8f)
            Row(horizontalArrangement = gap) {
                // Without root the speeds can read as zeros: show a dash rather than a misleading "0 MHz".
                val mhz = v.cpuMhz.filter { it > 0 }
                VitalCard("CPU", mhz.takeIf { it.isNotEmpty() }?.let { "${it.max()} MHz" } ?: "—",
                    mhz.joinToString(" / ") { "$it" }.ifEmpty { "Speeds unavailable" } + (nav.governor?.let { "  ·  $it" } ?: ""),
                    nav.vitals.mapNotNull { it.cpuMhz.maxOrNull()?.toFloat() }, 3200f, dims, Modifier.weight(1f))
                VitalCard("CPU temperature", deg(v.cpuTemp), "Hottest core", nav.vitals.mapNotNull { it.cpuTemp }, 100f, dims, Modifier.weight(1f))
                VitalCard("GPU", v.gpuLoad?.let { "$it%" } ?: "—", v.gpuMhz?.let { "$it MHz" } ?: "Load", nav.vitals.mapNotNull { it.gpuLoad?.toFloat() }, 100f, dims, Modifier.weight(1f))
            }
            Spacer(Modifier.height(dims.gap * 0.8f))
            Row(horizontalArrangement = gap) {
                VitalCard("GPU temperature", deg(v.gpuTemp), "", nav.vitals.mapNotNull { it.gpuTemp }, 100f, dims, Modifier.weight(1f))
                VitalCard("Memory", v.memUsedMb?.let { "%.1f GB".format(it / 1024f) } ?: "—", v.memTotalMb?.let { "of %.1f GB".format(it / 1024f) } ?: "", nav.vitals.mapNotNull { it.memUsedMb?.toFloat() }, (v.memTotalMb ?: 8192).toFloat(), dims, Modifier.weight(1f))
                VitalCard("Battery", v.watts?.let { "%.1f W".format(it) } ?: (nav.battery?.percent?.let { "$it%" } ?: "—"),
                    listOfNotNull(nav.battery?.percent?.let { "$it%" }, v.batteryTemp?.let { deg(it) }, v.fanRpm?.let { "Fan $it rpm" }).joinToString("  ·  "),
                    nav.vitals.mapNotNull { it.watts }, 15f, dims, Modifier.weight(1f))
            }
        }
        HintBar(listOf(backGlyph(nav.settings.nintendoLayout) to "Back"), dims, Modifier.align(Alignment.BottomStart).padding(start = dims.pad, bottom = dims.h * 0.045f))
    }
}

/** The last 7 days of play as bars, today on the right and highlighted, with the week's total. */
@Composable
fun WeekChart(nav: Nav, dims: Dims) {
    val today = java.time.LocalDate.now()
    val week = io.github.emotionalleaves.lumen.data.PlayLog.week(nav.playLog, today)
    val max = (week.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(30 * 60_000L)
    val total = week.sumOf { it.second }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(dims.corner * 0.6f)).background(Color(0x1FFFFFFF)).padding(dims.gap * 0.8f)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("Your week", color = Ink, fontSize = dims.sp(0.038f), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(if (total > 0) hours(total) + " played" else "Nothing played yet this week", color = InkSoft, fontSize = dims.sp(0.03f))
        }
        Spacer(Modifier.height(dims.gap * 0.6f))
        Row(Modifier.fillMaxWidth().height(dims.h * 0.13f), horizontalArrangement = Arrangement.spacedBy(dims.gap * 0.5f), verticalAlignment = Alignment.Bottom) {
            week.forEach { (day, ms) ->
                val isToday = day == today
                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                    // Bars only use the space above the day letter, so a full bar never squeezes it.
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                        Box(Modifier.fillMaxWidth(0.62f).fillMaxHeight((ms.toFloat() / max).coerceIn(0.03f, 1f))
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .background(if (isToday) Ink else Color(0x80FFFFFF)))
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(day.dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, java.util.Locale.getDefault()),
                        color = if (isToday) Ink else InkFaint, fontSize = dims.sp(0.026f))
                }
            }
        }
    }
}

/** A square icon tile for search results that aren't games or apps (systems, settings, actions). */
@Composable
private fun SearchIcon(icon: ImageVector, tint: Int, size: Dp, dims: Dims) {
    Box(Modifier.size(size).clip(RoundedCornerShape(dims.corner * 0.5f)).background(Color(tint)), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Ink, modifier = Modifier.size(size * 0.5f))
    }
}


/** "Pokemon Emerald  ·  14 Dec 2026, 18:30" for a capture, or its file name when Lumen didn't name it. */
fun captureLabel(path: String): String {
    val name = path.substringAfterLast('/')
    val (game, at) = io.github.emotionalleaves.lumen.root.Root.captureInfo(name) ?: return name
    val whenText = at.format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", java.util.Locale.getDefault()))
    return listOfNotNull(game, whenText).joinToString("  ·  ")
}
