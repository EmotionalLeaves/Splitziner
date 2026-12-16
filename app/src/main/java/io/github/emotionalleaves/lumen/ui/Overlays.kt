package io.github.emotionalleaves.lumen.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideogameAsset
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.emotionalleaves.lumen.data.AppEntry
import io.github.emotionalleaves.lumen.data.PerfMode
import io.github.emotionalleaves.lumen.input.Pad
import kotlinx.coroutines.delay

/** The whole app: the current screen, whatever overlay is open, the toast and the intro. */
@Composable
fun LumenApp(nav: Nav) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Night)) {
        val dims = remember(maxWidth, maxHeight) { Dims(maxHeight, maxWidth) }
        // Screens zoom and fade into each other instead of cutting.
        androidx.compose.animation.AnimatedContent(
            targetState = nav.screen,
            transitionSpec = {
                (fadeIn(tween(240)) + androidx.compose.animation.scaleIn(tween(280, easing = FastOutSlowInEasing), initialScale = if (targetState == Screen.Home) 1.04f else 0.95f)) togetherWith
                    (fadeOut(tween(160)) + androidx.compose.animation.scaleOut(tween(200), targetScale = if (targetState == Screen.Home) 0.96f else 1.03f))
            },
            label = "screens",
        ) { shown -> when (shown) {
            Screen.Home -> HomeScreen(nav, dims)
            Screen.Library -> LibraryScreen(nav, dims)
            Screen.Settings -> SettingsScreen(nav, dims)
            Screen.ControllerTest -> ControllerTestScreen(nav, dims)
            Screen.Cleanup -> CleanupScreen(nav, dims)
            Screen.Search -> SearchScreen(nav, dims)
            Screen.Captures -> CapturesScreen(nav, dims)
            Screen.Monitor -> MonitorScreen(nav, dims)
            Screen.Bios, Screen.Backup, Screen.Files -> ToolScreen(nav, dims, shown)
            Screen.Profile -> ProfileScreen(nav, dims)
            Screen.Wifi -> WifiScreen(nav, dims)
            Screen.Bluetooth -> BluetoothScreen(nav, dims)
        } }

        val o = nav.overlay
        AnimatedVisibility(o != null, enter = fadeIn(tween(160)), exit = fadeOut(tween(160))) {
            Box(
                Modifier.fillMaxSize().background(Night.copy(alpha = 0.6f))
                    .clickable(remember { MutableInteractionSource() }, null) { nav.tap(Pad.Back) },
            )
        }
        AnimatedVisibility(
            o == Overlay.Quick || o == Overlay.Power || o == Overlay.Perf || o is Overlay.Confirm,
            enter = slideInVertically(tween(220, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(),
            exit = slideOutVertically(tween(160)) { it / 2 } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) { QuickMenu(nav, dims) }
        AnimatedVisibility(
            o is Overlay.AppMenu,
            enter = slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { it } + fadeIn(),
            exit = slideOutHorizontally(tween(160)) { it } + fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd),
        ) { (o as? Overlay.AppMenu ?: lastMenu.value)?.let { AppMenu(nav, it.app, dims) } }
        if (o is Overlay.AppMenu) lastMenu.value = o
        AnimatedVisibility(
            o is Overlay.GameMenu,
            enter = slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { it } + fadeIn(),
            exit = slideOutHorizontally(tween(160)) { it } + fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd),
        ) { (o as? Overlay.GameMenu ?: lastGameMenu.value)?.let { GameMenu(nav, it.game, dims) } }
        if (o is Overlay.GameMenu) lastGameMenu.value = o

        when (o) {
            Overlay.Power -> CenterPanel(dims) { PowerPanel(nav, dims) }
            Overlay.Perf -> CenterPanel(dims) { PerfPanel(nav, dims) }
            is Overlay.Confirm -> CenterPanel(dims) { ConfirmPanel(nav, o, dims) }
            is Overlay.CleanConfirm -> CenterPanel(dims) { CleanConfirmPanel(nav, o, dims) }
            is Overlay.Missing -> CenterPanel(dims) {
                Text("Well-known ${o.system} games you don't have", color = Ink, fontSize = dims.sp(0.045f), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(dims.gap * 0.5f))
                if (o.games.isEmpty()) Text("You already have every well-known ${o.system} game Lumen knows about.", color = InkSoft, fontSize = dims.sp(0.032f))
                else Column(Modifier.heightIn(max = dims.h * 0.62f).verticalScroll(panelScroll(nav, dims))) {
                    o.games.forEachIndexed { i, (title, score) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${i + 1}.", color = InkFaint, fontSize = dims.sp(0.03f), modifier = Modifier.width(dims.gap * 2.2f))
                            Text(title, color = Ink, fontSize = dims.sp(0.03f), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text("$score languages", color = InkFaint, fontSize = dims.sp(0.026f))
                        }
                    }
                }
                Spacer(Modifier.height(dims.gap * 0.5f))
                Text("Ranked by how many Wikipedia languages have an article on the game  ·  ${scrollHint(nav)}any button closes", color = InkFaint, fontSize = dims.sp(0.026f))
            }
            is Overlay.Year -> CenterPanel(dims) {
                val r = o.recap
                Text("Your ${r.year} in Lumen", color = Ink, fontSize = dims.sp(0.05f), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(dims.gap * 0.5f))
                Column(Modifier.heightIn(max = dims.h * 0.6f).verticalScroll(panelScroll(nav, dims))) {
                    if (r.daysPlayed == 0 && r.ms == 0L && r.finished == 0) Text("Nothing yet this year. Play something and it starts here.", color = InkSoft, fontSize = dims.sp(0.032f))
                    else {
                        Row(horizontalArrangement = Arrangement.spacedBy(dims.gap)) {
                            listOf("${r.daysPlayed}" to "days played", "${r.bestStreak}" to "best streak", "${r.finished}" to "finished", "${r.added}" to "added").forEach { (v, l) ->
                                Column(Modifier.weight(1f).clip(RoundedCornerShape(dims.corner)).background(Glass).padding(dims.gap * 0.7f)) {
                                    Text(v, color = Ink, fontSize = dims.sp(0.045f), fontWeight = FontWeight.SemiBold)
                                    Text(l, color = InkSoft, fontSize = dims.sp(0.026f), maxLines = 1)
                                }
                            }
                        }
                        Spacer(Modifier.height(dims.gap * 0.6f))
                        if (r.ms > 0) Text("${hours(r.ms)} played" + (r.busiestMonth?.let { (m, ms) -> "  ·  busiest month: ${m.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())} (${hours(ms)})" } ?: ""), color = InkSoft, fontSize = dims.sp(0.03f))
                        r.topGames.forEachIndexed { i, (key, ms) ->
                            val title = nav.games.firstOrNull { it.key == key }?.title ?: key.substringAfterLast('/')
                            Text("${i + 1}.  $title  ·  ${hours(ms)}", color = Ink, fontSize = dims.sp(0.031f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Spacer(Modifier.height(dims.gap * 0.5f))
                Text("Hours are counted from mid-December 2026  ·  any button closes", color = InkFaint, fontSize = dims.sp(0.024f))
            }
            is Overlay.Milestones -> CenterPanel(dims) {
                Text("Milestones", color = Ink, fontSize = dims.sp(0.045f), fontWeight = FontWeight.SemiBold)
                Text("${o.rows.count { it.earned }} of ${o.rows.size} reached. Lumen notices these by itself.", color = InkSoft, fontSize = dims.sp(0.03f))
                Spacer(Modifier.height(dims.gap * 0.5f))
                Column(Modifier.heightIn(max = dims.h * 0.58f).verticalScroll(panelScroll(nav, dims))) {
                    o.rows.forEach { m ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                            Text(if (m.earned) "★" else "☆", color = if (m.earned) Color(0xFFFFC94D) else InkFaint, fontSize = dims.sp(0.036f), modifier = Modifier.width(dims.gap * 2.2f))
                            Column(Modifier.weight(1f)) {
                                Text(m.title, color = if (m.earned) Ink else InkSoft, fontSize = dims.sp(0.031f), fontWeight = FontWeight.Medium)
                                Text(m.goal, color = InkFaint, fontSize = dims.sp(0.026f))
                            }
                            m.progress?.let { Text(it, color = InkFaint, fontSize = dims.sp(0.026f)) }
                        }
                    }
                }
                Spacer(Modifier.height(dims.gap * 0.5f))
                Text("${scrollHint(nav)}any button closes", color = InkFaint, fontSize = dims.sp(0.026f))
            }
            is Overlay.Space -> CenterPanel(dims) {
                Text("Space used by games", color = Ink, fontSize = dims.sp(0.045f), fontWeight = FontWeight.SemiBold)
                Text("${bytes(o.rows.sumOf { it.bytes })} in ${o.rows.sumOf { it.games }.let { if (it == 1) "1 game" else "$it games" }}, biggest systems first", color = InkSoft, fontSize = dims.sp(0.03f))
                Spacer(Modifier.height(dims.gap * 0.5f))
                val biggest = o.rows.maxOfOrNull { it.bytes }?.coerceAtLeast(1L) ?: 1L
                Column(Modifier.heightIn(max = dims.h * 0.55f).verticalScroll(panelScroll(nav, dims))) {
                    o.rows.forEach { r ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                            Text(r.system, color = Ink, fontSize = dims.sp(0.03f), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(dims.w * 0.13f))
                            Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(50)).background(Glass)) {
                                Box(Modifier.fillMaxWidth(r.bytes.toFloat() / biggest).fillMaxHeight().clip(RoundedCornerShape(50)).background(Ink.copy(alpha = 0.8f)))
                            }
                            Text("${bytes(r.bytes)}  ·  ${r.games}", color = InkSoft, fontSize = dims.sp(0.028f), textAlign = androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.width(dims.w * 0.14f))
                        }
                    }
                }
                Spacer(Modifier.height(dims.gap * 0.5f))
                Text("${scrollHint(nav)}any button closes", color = InkFaint, fontSize = dims.sp(0.026f))
            }
            is Overlay.EmuButtons -> CenterPanel(dims) {
                Text("Buttons in each emulator", color = Ink, fontSize = dims.sp(0.045f), fontWeight = FontWeight.SemiBold)
                Text("Lumen sets these to match the Retroid's Retro or Xbox mode, so A is A in every game.", color = InkSoft, fontSize = dims.sp(0.03f))
                Spacer(Modifier.height(dims.gap * 0.5f))
                if (o.rows.isEmpty()) Text("No emulators installed yet.", color = InkSoft, fontSize = dims.sp(0.032f))
                else Column(Modifier.heightIn(max = dims.h * 0.55f).verticalScroll(panelScroll(nav, dims))) {
                    o.rows.forEach { (name, set) ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                            Text(name, color = Ink, fontSize = dims.sp(0.032f), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text(if (set) "Set by Lumen" else "Its own settings", color = if (set) Color(0xFF5BD18B) else InkFaint, fontSize = dims.sp(0.03f))
                        }
                    }
                }
                Spacer(Modifier.height(dims.gap * 0.5f))
                Text("${scrollHint(nav)}any button closes", color = InkFaint, fontSize = dims.sp(0.026f))
            }
            is Overlay.Report -> CenterPanel(dims) {
                Text("Last game launch", color = Ink, fontSize = dims.sp(0.05f), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(dims.gap * 0.5f))
                Column(Modifier.heightIn(max = dims.h * 0.62f).verticalScroll(panelScroll(nav, dims))) {
                    Text(o.text, color = InkSoft, fontSize = dims.sp(0.026f), fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                }
                Spacer(Modifier.height(dims.gap * 0.5f))
                Text("Also saved as Lumen/last-launch.txt  ·  ${scrollHint(nav)}any button closes", color = InkFaint, fontSize = dims.sp(0.03f))
            }
            is Overlay.WhatsNew -> CenterPanel(dims) {
                Text("What's new in Lumen", color = Ink, fontSize = dims.sp(0.05f), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(dims.gap * 0.6f))
                Column(Modifier.heightIn(max = dims.h * 0.6f).verticalScroll(panelScroll(nav, dims))) {
                    o.items.forEach { (v, line) ->
                        Row(Modifier.padding(vertical = 3.dp)) {
                            Text("v$v", color = InkFaint, fontSize = dims.sp(0.028f), modifier = Modifier.width(dims.h * 0.13f))
                            Text(line, color = InkSoft, fontSize = dims.sp(0.032f))
                        }
                    }
                }
                Spacer(Modifier.height(dims.gap * 0.6f))
                Text("${scrollHint(nav)}any button continues", color = InkFaint, fontSize = dims.sp(0.03f))
            }
                        Overlay.ReinstallConfirm -> CenterPanel(dims) {
                Text("Reinstall all emulators?", color = Ink, fontSize = dims.sp(0.05f), fontWeight = FontWeight.SemiBold)
                Text("Lumen backs up your saves, uninstalls every emulator, installs each one fresh (the newest RetroArch is downloaded, so stay on Wi-Fi), " +
                    "sets them all up again and puts your saves back. Emulator settings start over. It takes a few minutes.", color = InkSoft, fontSize = dims.sp(0.034f))
                Spacer(Modifier.height(dims.gap * 1.4f))
                Row(horizontalArrangement = Arrangement.spacedBy(dims.gap)) {
                    Pill("Reinstall", nav.confirmIndex == 0, dims, Modifier.clickable { nav.confirmIndex = 0; nav.tap(Pad.Confirm) })
                    Pill("Cancel", nav.confirmIndex == 1, dims, Modifier.clickable { nav.confirmIndex = 1; nav.tap(Pad.Confirm) })
                }
            }
            is Overlay.GameInfo -> CenterPanel(dims) {
                Text(o.game.title, color = Ink, fontSize = dims.sp(0.05f), fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(dims.gap * 0.8f))
                // The file size is read off the main thread (SD cards can be slow).
                val size = androidx.compose.runtime.produceState<String?>(null, o.game.path) {
                    value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        runCatching { io.github.emotionalleaves.lumen.games.GameFiles.sizeOf(o.game).takeIf { it > 0 } }.getOrNull()
                            ?.let { sizeText(it) }
                    }
                }
                val rows = nav.gameInfo(o.game).toMutableList()
                size.value?.let { s -> rows.add(rows.indexOfFirst { it.first == "Folder" } + 1, "Size" to s) }
                Column(Modifier.heightIn(max = dims.h * 0.58f).verticalScroll(panelScroll(nav, dims))) {
                    rows.forEach { (k, v) ->
                        Row(Modifier.padding(vertical = 2.dp)) {
                            Text(k, color = InkFaint, fontSize = dims.sp(0.032f), modifier = Modifier.width(dims.w * 0.12f))
                            Text(v, color = Ink, fontSize = dims.sp(0.032f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Spacer(Modifier.height(dims.gap))
                Text("${scrollHint(nav)}${confirmGlyph(nav.settings.nintendoLayout)} or ${backGlyph(nav.settings.nintendoLayout)} goes back", color = InkSoft, fontSize = dims.sp(0.028f))
            }
            is Overlay.DeleteGame -> CenterPanel(dims) {
                Text("Delete ${o.game.title}?", color = Ink, fontSize = dims.sp(0.05f), fontWeight = FontWeight.SemiBold)
                Text("The game file is removed from this device" + (if (o.game.discs.size > 1) ", all ${o.game.discs.size} discs" else if (o.game.fileName.substringAfterLast('.').lowercase() in setOf("cue", "gdi", "m3u")) ", with all its disc tracks" else "") +
                    ". Your saves stay.", color = InkSoft, fontSize = dims.sp(0.034f))
                Spacer(Modifier.height(dims.gap * 1.4f))
                Row(horizontalArrangement = Arrangement.spacedBy(dims.gap)) {
                    Pill("Delete", nav.confirmIndex == 0, dims, Modifier.clickable { nav.confirmIndex = 0; nav.tap(Pad.Confirm) })
                    Pill("Cancel", nav.confirmIndex == 1, dims, Modifier.clickable { nav.confirmIndex = 1; nav.tap(Pad.Confirm) })
                }
            }
            is Overlay.RestoreConfirm -> CenterPanel(dims) {
                Text("Restore this backup?", color = Ink, fontSize = dims.sp(0.05f), fontWeight = FontWeight.SemiBold)
                Text("Your current saves for the same games are replaced by the ones from " +
                    java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(java.util.Date(o.backup.time)) +
                    ". Close any running game first.", color = InkSoft, fontSize = dims.sp(0.034f))
                Spacer(Modifier.height(dims.gap * 1.4f))
                Row(horizontalArrangement = Arrangement.spacedBy(dims.gap)) {
                    Pill("Restore", nav.confirmIndex == 0, dims, Modifier.clickable { nav.confirmIndex = 0; nav.tap(Pad.Confirm) })
                    Pill("Cancel", nav.confirmIndex == 1, dims, Modifier.clickable { nav.confirmIndex = 1; nav.tap(Pad.Confirm) })
                }
            }
                        is Overlay.GetEmulator -> CenterPanel(dims) {
                Text("No emulator for ${nav.systemName(o.game)} yet", color = Ink, fontSize = dims.sp(0.05f), fontWeight = FontWeight.SemiBold)
                Text(
                    if (nav.rootAvailable) "Lumen can install RetroArch, add what ${nav.systemName(o.game)} needs and set it up, then start ${o.game.title}. " +
                        "With no Wi-Fi, copy RetroArch_aarch64.apk into Download first (over USB or SD card) and Lumen installs it from there."
                    else "Lumen needs root to install emulators for you. Grant it in Settings → System → Root access.",
                    color = InkSoft, fontSize = dims.sp(0.034f),
                )
                Spacer(Modifier.height(dims.gap * 1.4f))
                Row(horizontalArrangement = Arrangement.spacedBy(dims.gap)) {
                    Pill("Set it up", nav.confirmIndex == 0, dims, Modifier.clickable { nav.confirmIndex = 0; nav.tap(Pad.Confirm) })
                    Pill("Not now", nav.confirmIndex == 1, dims, Modifier.clickable { nav.confirmIndex = 1; nav.tap(Pad.Confirm) })
                }
            }
            is Overlay.Lists -> CenterPanel(dims) {
                Text("Lists for ${o.game.title}", color = Ink, fontSize = dims.sp(0.045f), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Spacer(Modifier.height(dims.gap * 0.5f))
                Column(Modifier.heightIn(max = dims.h * 0.6f).verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                    nav.listNames().forEachIndexed { i, n ->
                        val inIt = o.game.key in nav.lists[n].orEmpty()
                        MenuRow(if (inIt) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank, n, nav.menuIndex == i, dims, sub = nav.listSize(n).let { c -> if (c == 1) "1 game" else "$c games" }) { nav.menuIndex = i; nav.tap(Pad.Confirm) }
                    }
                    MenuRow(Icons.Rounded.Add, "New list", nav.menuIndex == nav.listNames().size, dims) { nav.menuIndex = nav.listNames().size; nav.tap(Pad.Confirm) }
                }
                Text("${confirmGlyph(nav.settings.nintendoLayout)} puts it in or takes it out  ·  ${xGlyph()} renames or deletes a list", color = InkFaint, fontSize = dims.sp(0.026f))
            }
            is Overlay.LaunchFailed -> CenterPanel(dims) {
                Text("${o.game.title} didn't start", color = Ink, fontSize = dims.sp(0.05f), fontWeight = FontWeight.SemiBold)
                Text("${o.player} closed right away. ${o.hint}", color = InkSoft, fontSize = dims.sp(0.034f))
                Spacer(Modifier.height(dims.gap))
                nav.launchFailedOptions(o).forEachIndexed { i, label -> MenuRow(null, label, nav.menuIndex == i, dims) { nav.menuIndex = i; nav.tap(Pad.Confirm) } }
            }
            is Overlay.Keys -> Box(Modifier.fillMaxSize().background(Night.copy(alpha = 0.85f)), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        when (o.purpose) { KbPurpose.WifiPassword -> "Password for ${o.wifi?.ssid}"; KbPurpose.GameNote -> "Note for ${o.game?.title}"; KbPurpose.GameName -> "New name for ${o.game?.fileTitle ?: o.game?.title}"; KbPurpose.ListName -> "Name a new list for ${o.game?.title}"; KbPurpose.ListRename -> "Rename ${o.list} (clear it to delete the list)"; else -> "Your name" },
                        color = Ink, fontSize = dims.sp(0.05f), fontWeight = FontWeight.SemiBold,
                    )
                    Text("${xGlyph()} deletes  ·  Start or Done " + (if (nav.noteThenResume) "saves and goes back to the game" else "finishes") + "  ·  ${backGlyph(nav.settings.nintendoLayout)} " + (if (nav.noteThenResume) "goes back without saving" else "cancels"), color = InkSoft, fontSize = dims.sp(0.032f))
                    Spacer(Modifier.height(dims.gap))
                    KeyboardView(nav, nav.keyboard, true, dims, secret = false)
                }
            }
            else -> {}
        }

        LaunchCard(nav, dims)
        Toast(nav, dims, Modifier.align(Alignment.BottomCenter))
        if (nav.showIntro) Intro(nav, dims)
        IdleDim(nav, dims)
    }
}

/** A dark screen after a few idle minutes; any button (or a tap) brings Lumen back. */
@Composable
private fun IdleDim(nav: Nav, dims: Dims) {
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) { kotlinx.coroutines.delay(15_000); nav.checkIdle(System.currentTimeMillis()) }
    }
    AnimatedVisibility(nav.dimmed, enter = fadeIn(tween(1500)), exit = fadeOut(tween(250))) {
        // The hint drifts a little each minute so nothing stays on the same pixels.
        val minute = (System.currentTimeMillis() / 60_000).toInt()
        Box(
            Modifier.fillMaxSize().background(Color(0xF2000000))
                .clickable(remember { MutableInteractionSource() }, null) { nav.tap(Pad.Back) },
        ) {
            Text(
                "Press any button", color = Color(0x55FFFFFF), fontSize = dims.sp(0.03f),
                modifier = Modifier.align(Alignment.Center).padding(start = dims.w * ((minute * 37) % 30 / 100f), top = dims.h * ((minute * 53) % 30 / 100f)),
            )
        }
    }
}

private val lastMenu = object { var value: Overlay.AppMenu? = null }
private val lastGameMenu = object { var value: Overlay.GameMenu? = null }

@Composable
private fun Toast(nav: Nav, dims: Dims, modifier: Modifier) {
    val msg = nav.toast
    LaunchedEffect(msg) { if (msg != null) { delay(2800); if (nav.toast == msg) nav.toast = null } }
    AnimatedVisibility(msg != null, modifier = modifier.padding(bottom = dims.h * 0.14f), enter = fadeIn() + slideInVertically { it }, exit = fadeOut()) {
        Text(
            msg ?: "", color = Night, fontSize = dims.sp(0.036f), fontWeight = FontWeight.Medium,
            modifier = Modifier.clip(RoundedCornerShape(50)).background(Ink).padding(horizontal = 18.dp, vertical = 8.dp),
        )
    }
}

private fun quickIcon(c: QuickCard): ImageVector = when (c) {
    QuickCard.Resume -> Icons.Rounded.PlayArrow
    QuickCard.GameSettings -> Icons.Rounded.Tune
    QuickCard.CloseGame -> Icons.Rounded.Close
    QuickCard.SaveAndClose -> Icons.Rounded.Save
    QuickCard.SleepTimer -> Icons.Rounded.Bedtime
    QuickCard.Captures -> Icons.Rounded.PhotoLibrary
    QuickCard.Volume -> Icons.AutoMirrored.Rounded.VolumeUp
    QuickCard.LumenApps -> Icons.Rounded.Apps
    QuickCard.Brightness -> Icons.Rounded.BrightnessMedium
    QuickCard.Update -> Icons.Rounded.SystemUpdate
    QuickCard.SetHome -> Icons.Rounded.Home
    QuickCard.FindGames -> Icons.Rounded.FolderOpen
    QuickCard.Handheld -> Icons.Rounded.Tune
    QuickCard.Cleanup -> Icons.Rounded.CleaningServices
    QuickCard.Power -> Icons.Rounded.PowerSettingsNew
    QuickCard.Performance -> Icons.Rounded.Speed
    QuickCard.Wifi -> Icons.Rounded.Wifi
    QuickCard.Airplane -> Icons.Rounded.AirplanemodeActive
    QuickCard.LumenSettings -> Icons.Rounded.Settings
    QuickCard.AndroidSettings -> Icons.Rounded.Android
    QuickCard.ControllerTest -> Icons.Rounded.SportsEsports
}

@Composable
private fun QuickMenu(nav: Nav, dims: Dims) {
    val cards = nav.quickCards()
    val (time, battery, batteryLeft) = rememberClock()
    val state = rememberLazyListState()
    LaunchedEffect(nav.quickIndex) { state.animateScrollToItem((nav.quickIndex - 2).coerceAtLeast(0)) }
    val active = nav.overlay == Overlay.Quick
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(topStart = dims.corner * 1.5f, topEnd = dims.corner * 1.5f))
            .background(Brush.verticalGradient(listOf(Color(0xF2141A2B), Color(0xFA0A0E18))))
            .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(topStart = dims.corner * 1.5f, topEnd = dims.corner * 1.5f))
            .padding(vertical = dims.h * 0.04f),
    ) {
        Row(Modifier.padding(horizontal = dims.pad), verticalAlignment = Alignment.CenterVertically) {
            Text("Quick menu", color = Ink, fontSize = dims.sp(0.045f), fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            val status = buildList {
                add(if (nav.rootAvailable) "Root on" else "No root")
                nav.governor?.let { add("CPU: $it") }
                battery?.let { add("$it%" + (batteryLeft?.let { l -> "  (" + io.github.emotionalleaves.lumen.data.BatteryEstimate.label(l).lowercase() + ")" } ?: "")) }
                add(time)
            }.joinToString("   ·   ")
            Text(status, color = InkSoft, fontSize = dims.sp(0.034f))
        }
        Spacer(Modifier.height(dims.h * 0.03f))
        LazyRow(
            state = state,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = dims.pad),
            horizontalArrangement = Arrangement.spacedBy(dims.gap),
        ) {
            itemsIndexed(cards) { i, c ->
                val f = active && i == nav.quickIndex
                Column(
                    Modifier.width(dims.h * 0.26f).height(dims.h * 0.22f)
                        .clip(RoundedCornerShape(dims.corner))
                        .background(if (f) Ink else Glass)
                        .border(1.dp, if (f) Ink else Color(0x22FFFFFF), RoundedCornerShape(dims.corner))
                        .clickable { nav.quickIndex = i; nav.tap(Pad.Confirm) }
                        .padding(dims.gap),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Icon(quickIcon(c), null, tint = if (f) Night else Ink, modifier = Modifier.size(dims.h * 0.07f))
                    val level = when (c) { QuickCard.Volume -> nav.volume; QuickCard.Brightness -> nav.brightness; else -> null }
                    if (level != null) {
                        Column {
                            Text("${c.label}  ${(level * 100).toInt()}%", color = if (f) Night else Ink, fontSize = dims.sp(0.034f), fontWeight = FontWeight.Medium, maxLines = 1)
                            Spacer(Modifier.height(4.dp))
                            androidx.compose.material3.LinearProgressIndicator(
                                progress = { level }, modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)),
                                color = if (f) Night else Ink, trackColor = if (f) Night.copy(alpha = 0.2f) else Glass,
                            )
                        }
                    } else Text(
                        when (c) { QuickCard.Update -> "Update to v${nav.update?.version}"; QuickCard.Resume -> "Back to ${nav.nowPlaying}"; QuickCard.Airplane -> if (nav.airplaneOn) "Airplane: on" else "Airplane: off"; QuickCard.SleepTimer -> "Sleep in ${nav.sleepAt?.let { ((it - System.currentTimeMillis()) / 60_000L).coerceAtLeast(1) } ?: 0}m"; else -> c.label },
                        color = if (f) Night else Ink, fontSize = dims.sp(0.034f), fontWeight = FontWeight.Medium, maxLines = 2,
                    )
                }
            }
        }
    }
}

@Composable
private fun CenterPanel(dims: Dims, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(Night.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
        Column(
            Modifier.width(dims.w * 0.46f)
                .clip(RoundedCornerShape(dims.corner * 1.4f))
                .background(Color(0xF7121828))
                .border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(dims.corner * 1.4f))
                .padding(dims.gap * 1.4f),
        ) { content() }
    }
}

@Composable
private fun MenuRow(icon: ImageVector?, text: String, focused: Boolean, dims: Dims, value: String? = null, sub: String? = null, picture: androidx.compose.ui.graphics.ImageBitmap? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(dims.corner))
            .background(if (focused) Ink else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = dims.gap, vertical = dims.h * 0.022f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (focused) Night else Ink, modifier = Modifier.size(dims.h * 0.055f))
            Spacer(Modifier.width(dims.gap))
        }
        Column(Modifier.weight(1f)) {
            // The value sits beside the label; the line below gets the full width under both.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text, color = if (focused) Night else Ink, fontSize = dims.sp(0.04f), fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                if (value != null) Text(if (focused) "‹  $value  ›" else value, color = if (focused) Night else InkSoft, fontSize = dims.sp(0.036f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = dims.gap * 0.5f).widthIn(max = dims.w * 0.17f))
            }
            if (sub != null) Text(sub, color = if (focused) Night.copy(alpha = 0.7f) else InkFaint, fontSize = dims.sp(0.029f), maxLines = 2)
        }
        if (picture != null) Image(
            picture, null, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = Modifier.padding(start = dims.gap).height(dims.h * 0.09f).aspectRatio(picture.width.toFloat() / picture.height.coerceAtLeast(1)).clip(RoundedCornerShape(dims.corner * 0.4f)),
        )
    }
}

/** The picture saved with a game's state, decoded off the main thread; null while loading or when there's none. */
@Composable
fun savePicture(nav: Nav, game: io.github.emotionalleaves.lumen.games.Game): androidx.compose.ui.graphics.ImageBitmap? {
    val path = nav.saveShots[game.key]
    // Keyed on the save's time too: a new save keeps the same file name but has a new picture.
    return androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, path, nav.saveStates[game.key]) {
        this.value = path?.let { p -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { android.graphics.BitmapFactory.decodeFile(p)?.asImageBitmap() }.getOrNull() } }
    }.value
}

@Composable
private fun PowerPanel(nav: Nav, dims: Dims) {
    Text("Power", color = Ink, fontSize = dims.sp(0.05f), fontWeight = FontWeight.SemiBold)
    if (!nav.rootAvailable) Text("These need root access, which Lumen doesn't have yet.", color = InkFaint, fontSize = dims.sp(0.032f))
    Spacer(Modifier.height(dims.gap))
    PowerAction.entries.forEachIndexed { i, a ->
        val icon = when (a) { PowerAction.Sleep -> Icons.Rounded.Bedtime; PowerAction.Restart -> Icons.Rounded.RestartAlt; PowerAction.PowerOff -> Icons.Rounded.PowerSettingsNew }
        MenuRow(icon, a.label, i == nav.powerIndex, dims) { nav.powerIndex = i; nav.tap(Pad.Confirm) }
    }
    // Sleep timer: falls asleep later on its own, even mid-game (handy at bedtime).
    val i = PowerAction.entries.size
    val left = nav.sleepAt?.takeIf { it > System.currentTimeMillis() }?.let { ((it - System.currentTimeMillis()) / 60_000L).coerceAtLeast(1) }
    MenuRow(Icons.Rounded.Timer, "Sleep timer", i == nav.powerIndex, dims,
        value = left?.let { "in $it min" } ?: "Off",
        sub = nav.sleepAt?.takeIf { left != null }?.let { at -> "Sleeps at " + java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(at)) }
            ?: "◀ ▶ sets 15, 30, 60 or 90 minutes") { nav.powerIndex = i; nav.tap(Pad.Confirm) }
}

@Composable
private fun ConfirmPanel(nav: Nav, o: Overlay.Confirm, dims: Dims) {
    Text(o.action.question, color = Ink, fontSize = dims.sp(0.05f), fontWeight = FontWeight.SemiBold)
    Text("Anything unsaved in a game will be lost.", color = InkSoft, fontSize = dims.sp(0.034f))
    Spacer(Modifier.height(dims.gap * 1.4f))
    Row(horizontalArrangement = Arrangement.spacedBy(dims.gap)) {
        Pill(o.action.label, nav.confirmIndex == 0, dims, Modifier.clickable { nav.confirmIndex = 0; nav.tap(Pad.Confirm) })
        Pill("Cancel", nav.confirmIndex == 1, dims, Modifier.clickable { nav.confirmIndex = 1; nav.tap(Pad.Confirm) })
    }
}

@Composable
private fun CleanConfirmPanel(nav: Nav, o: Overlay.CleanConfirm, dims: Dims) {
    val it = o.item
    val verb = if (it.system) "Turn off" else "Uninstall"
    Text("$verb ${it.label}?", color = Ink, fontSize = dims.sp(0.05f), fontWeight = FontWeight.SemiBold)
    Text(
        if (it.system) "It came with the device, so it's only turned off. You can turn it back on here any time."
        else "This deletes the app and its data${it.bytes?.let { b -> ", freeing about ${bytes(b)}" } ?: ""}. It can't be undone.",
        color = InkSoft, fontSize = dims.sp(0.034f),
    )
    Spacer(Modifier.height(dims.gap * 1.4f))
    Row(horizontalArrangement = Arrangement.spacedBy(dims.gap)) {
        Pill(verb, nav.confirmIndex == 0, dims, Modifier.clickable { nav.confirmIndex = 0; nav.tap(Pad.Confirm) })
        Pill("Cancel", nav.confirmIndex == 1, dims, Modifier.clickable { nav.confirmIndex = 1; nav.tap(Pad.Confirm) })
    }
}

@Composable
private fun PerfPanel(nav: Nav, dims: Dims) {
    Text("Performance", color = Ink, fontSize = dims.sp(0.05f), fontWeight = FontWeight.SemiBold)
    Text(
        if (nav.rootAvailable) "Right now: ${nav.governor ?: "unknown"}. Applies until you open something with its own mode." else "Needs root access.",
        color = InkFaint, fontSize = dims.sp(0.032f),
    )
    Spacer(Modifier.height(dims.gap))
    PerfMode.entries.forEachIndexed { i, m ->
        MenuRow(null, m.label, i == nav.perfIndex, dims, sub = m.blurb) { nav.perfIndex = i; nav.tap(Pad.Confirm) }
    }
}

@Composable
private fun AppMenu(nav: Nav, app: AppEntry, dims: Dims) {
    Column(
        Modifier.fillMaxHeight().width(dims.w * 0.36f)
            .background(Brush.horizontalGradient(listOf(Color(0xF0101626), Color(0xFA0A0E18))))
            .padding(horizontal = dims.gap * 1.4f, vertical = dims.h * 0.06f),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (app.icon != null) Image(app.icon, null, Modifier.size(dims.h * 0.11f))
            Spacer(Modifier.width(dims.gap))
            Column {
                Text(app.label, color = Ink, fontSize = dims.sp(0.045f), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(app.kind.label, color = InkSoft, fontSize = dims.sp(0.032f))
            }
        }
        Spacer(Modifier.height(dims.gap * 1.2f))
        nav.appActions(app).forEachIndexed { i, a ->
            val f = i == nav.menuIndex && nav.overlay is Overlay.AppMenu
            val click = { nav.menuIndex = i; nav.tap(Pad.Confirm) }
            when (a) {
                AppAction.Open -> MenuRow(Icons.Rounded.PlayArrow, "Open", f, dims, onClick = click)
                AppAction.TogglePin -> MenuRow(Icons.Rounded.PushPin, if (nav.isOnHome(app)) "Remove from Home" else "Add to Home", f, dims, onClick = click)
                AppAction.Perf -> MenuRow(Icons.Rounded.Speed, "Performance", f, dims, value = (nav.perfModes[app.key] ?: PerfMode.Default).label, sub = "Applied each time this opens", onClick = click)
                AppAction.Info -> MenuRow(Icons.Rounded.Info, "App info", f, dims, onClick = click)
                AppAction.Hide -> MenuRow(Icons.Rounded.VisibilityOff, "Hide from Lumen", f, dims, onClick = click)
            }
        }
    }
}

@Composable
private fun GameMenu(nav: Nav, game: io.github.emotionalleaves.lumen.games.Game, dims: Dims) {
    Column(
        Modifier.fillMaxHeight().width(dims.w * 0.36f)
            .background(Brush.horizontalGradient(listOf(Color(0xF0101626), Color(0xFA0A0E18))))
            .padding(horizontal = dims.gap * 1.4f, vertical = dims.h * 0.06f),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GameTile(nav.art(game), game.title, nav.systemName(game), nav.tint(game) ?: systemTint(game.platform), false, dims.h * 0.13f, dims.corner * 0.6f, fit = true, note = game.region.takeIf { io.github.emotionalleaves.lumen.games.PcGames.isPc(game) }, badge = nav.badgeFor(game))
            Spacer(Modifier.width(dims.gap))
            Column {
                Text(game.title, color = Ink, fontSize = dims.sp(0.042f), fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(listOfNotNull(nav.systemName(game), game.region).joinToString("  ·  "), color = InkSoft, fontSize = dims.sp(0.032f))
            }
        }
        Spacer(Modifier.height(dims.gap * 1.2f))
        nav.artVersion // redraw when the emulator choice changes
        // The list can be taller than the screen: it scrolls, and keeps the focused row in view.
        val actions = nav.gameActions(game)
        val requesters = remember(actions) { actions.map { androidx.compose.foundation.relocation.BringIntoViewRequester() } }
        LaunchedEffect(nav.menuIndex, actions) { requesters.getOrNull(nav.menuIndex)?.bringIntoView() }
        Column(Modifier.weight(1f).verticalScroll(androidx.compose.foundation.rememberScrollState())) {
        actions.forEachIndexed { i, a ->
            val f = i == nav.menuIndex && nav.overlay is Overlay.GameMenu
            val click = { nav.menuIndex = i; nav.tap(Pad.Confirm) }
            Box(Modifier.bringIntoViewRequester(requesters[i])) {
            when (a) {
                GameAction.Play -> MenuRow(Icons.Rounded.PlayArrow, "Play", f, dims, onClick = click)
                GameAction.Continue -> MenuRow(Icons.Rounded.History, "Continue from your save", f, dims,
                    sub = nav.saveStates[game.key]?.let { "Saved " + android.text.format.DateUtils.getRelativeTimeSpanString(it).toString().lowercase() } ?: "",
                    picture = savePicture(nav, game), onClick = click)
                GameAction.Emulator -> MenuRow(
                    Icons.Rounded.VideogameAsset, "Emulator", f, dims,
                    value = nav.chosenPlayer(game)?.second ?: "None installed",
                    sub = if (nav.gameHasOwnPlayer(game)) "Just for this game" else "Same as other ${nav.systemName(game)} games  ·  ◀ ▶ for just this one", onClick = click,
                )
                GameAction.Version -> MenuRow(
                    Icons.Rounded.Album, "Version", f, dims,
                    value = nav.versionName(game, nav.versionIndex(game)),
                    sub = "${game.versions.size} versions of this game  ·  ← → picks one", onClick = click,
                )
                GameAction.Disc -> MenuRow(
                    Icons.Rounded.Album, "Start from", f, dims,
                    value = "Disc ${(nav.discChoice[game.key] ?: 0) + 1} of ${game.discs.size}",
                    sub = "← → picks the disc  ·  Play starts it", onClick = click,
                )
                GameAction.EmulatorForAll -> MenuRow(Icons.Rounded.DoneAll, "Use it for every ${nav.systemName(game)} game", f, dims, onClick = click)
                GameAction.Favorite -> MenuRow(Icons.Rounded.Star, if (game.key in nav.favorites) "Remove from Favorites" else "Add to Favorites", f, dims, onClick = click)
                GameAction.Series -> MenuRow(Icons.Rounded.CollectionsBookmark, "More from this series", f, dims, sub = nav.seriesOf(game)?.let { s -> "${nav.seriesGames(s).size} ${s} games on all your systems" }, onClick = click)
                GameAction.Missing -> MenuRow(Icons.Rounded.Search, "Missing ${nav.systemName(game)} games", f, dims, sub = "The best-known ones you don't have yet", onClick = click)
                GameAction.Note -> MenuRow(Icons.Rounded.EditNote, if (game.key in nav.notes) "Edit your note" else "Write a note", f, dims, sub = nav.notes[game.key] ?: "Where you left off, a password, what to do next", onClick = click)
                GameAction.Lists -> MenuRow(Icons.Rounded.PlaylistAdd, "Add to a list", f, dims, sub = nav.listsOf(game).takeIf { it.isNotEmpty() }?.let { "In ${it.joinToString(", ")}" } ?: "Your own shelves, like \"Couch co-op\"", onClick = click)
                GameAction.Rename -> MenuRow(Icons.Rounded.DriveFileRenameOutline, "Rename", f, dims, sub = game.fileTitle?.let { "Was $it · clear the name to put it back" } ?: "Give it a clearer name everywhere in Lumen", onClick = click)
                GameAction.Finished -> MenuRow(Icons.Rounded.EmojiEvents, if (game.key in nav.finished) "Not finished yet" else "Mark as finished", f, dims, sub = if (game.key in nav.finished) "Takes it off your Finished shelf" else "Beat it? Put it on your Finished shelf", onClick = click)
                GameAction.Captures -> nav.capturesOf(game).size.let { n -> MenuRow(Icons.Rounded.PhotoLibrary, "Screenshots and clips", f, dims, sub = "$n from this game", onClick = click) }
                GameAction.Info -> MenuRow(Icons.Rounded.Info, "Game info", f, dims, sub = "File, folder, size and play history", onClick = click)
                GameAction.ForgetRecent -> MenuRow(Icons.Rounded.History, "Take off Recent", f, dims, sub = "Out of your recently played; play time and notes stay", onClick = click)
                GameAction.Hide -> MenuRow(Icons.Rounded.VisibilityOff, "Hide this game", f, dims, onClick = click)
                GameAction.Delete -> MenuRow(Icons.Rounded.Delete, "Delete game", f, dims, onClick = click)
            }
            }
        }
        }
    }
}

/** The game's art zooming up to fill the screen for a moment as it starts. */
@Composable
private fun LaunchCard(nav: Nav, dims: Dims) {
    val g = nav.launching
    AnimatedVisibility(g != null, enter = fadeIn(tween(180)) + androidx.compose.animation.scaleIn(tween(320, easing = FastOutSlowInEasing), initialScale = 0.85f), exit = fadeOut(tween(250))) {
        val game = g ?: lastLaunching.value ?: return@AnimatedVisibility
        Box(Modifier.fillMaxSize().background(Night), contentAlignment = Alignment.Center) {
            val photo = nav.art(game, snap = true)
            if (photo != null) Image(photo, null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize().alpha(0.45f))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                GameTile(nav.art(game), game.title, nav.systemName(game), nav.tint(game) ?: systemTint(game.platform), true, dims.h * 0.42f, dims.corner, fit = true, note = game.region.takeIf { io.github.emotionalleaves.lumen.games.PcGames.isPc(game) }, badge = nav.badgeFor(game))
                Spacer(Modifier.height(dims.gap))
                Text(game.title, color = Ink, fontSize = dims.sp(0.06f), fontWeight = FontWeight.Light)
                nav.launchNote?.let { Text(it, color = InkSoft, fontSize = dims.sp(0.034f)) }
                // Your own note on the game: the reminder of where you left off, right as it starts.
                nav.notes[game.key]?.let {
                    Spacer(Modifier.height(dims.gap * 0.6f))
                    Text("✎  $it", color = Ink, fontSize = dims.sp(0.036f), textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.width(dims.w * 0.6f))
                }
                nav.launchTip?.let {
                    Spacer(Modifier.height(dims.gap * 1.5f))
                    Text(it, color = InkFaint, fontSize = dims.sp(0.03f), textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.width(dims.w * 0.6f))
                }
            }
        }
    }
    if (g != null) lastLaunching.value = g
}

private val lastLaunching = object { var value: io.github.emotionalleaves.lumen.games.Game? = null }

/** A short original intro: a ring of light draws itself, the name fades in, then Home appears. */
@Composable
private fun Intro(nav: Nav, dims: Dims) {
    val ring = remember { Animatable(0f) }
    val word = remember { Animatable(0f) }
    val out = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        ring.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        word.animateTo(1f, tween(450))
        delay(450)
        out.animateTo(0f, tween(400))
        nav.showIntro = false
    }
    Box(
        Modifier.fillMaxSize().alpha(out.value).background(Night)
            .clickable(remember { MutableInteractionSource() }, null) { nav.showIntro = false },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.size(dims.h * 0.24f)) {
                val r = size.minDimension / 2 * 0.86f
                drawCircle(Brush.radialGradient(listOf(Color(0x553A5BD9), Color.Transparent)), radius = size.minDimension / 2)
                drawArc(
                    Color(0x66FFFFFF), -90f, 360f * ring.value, false,
                    topLeft = Offset(center.x - r, center.y - r), size = androidx.compose.ui.geometry.Size(r * 2, r * 2),
                    style = Stroke(width = r * 0.09f, cap = StrokeCap.Round),
                )
                drawArc(
                    Color.White, -90f, 80f * ring.value, false,
                    topLeft = Offset(center.x - r, center.y - r), size = androidx.compose.ui.geometry.Size(r * 2, r * 2),
                    style = Stroke(width = r * 0.14f, cap = StrokeCap.Round),
                )
                drawCircle(Color.White.copy(alpha = ring.value), radius = r * 0.3f)
            }
            Spacer(Modifier.height(dims.gap))
            Text(
                "L U M E N", color = Ink.copy(alpha = word.value), fontSize = dims.sp(0.05f),
                fontWeight = FontWeight.Light, letterSpacing = 4.sp,
            )
        }
    }
}


/** A reading panel's scroll, moved by the pad's up and down in steps of a few lines (see Nav.panelLine). */
@Composable
private fun panelScroll(nav: Nav, dims: Dims): androidx.compose.foundation.ScrollState {
    val scroll = androidx.compose.foundation.rememberScrollState()
    val step = with(androidx.compose.ui.platform.LocalDensity.current) { (dims.h * 0.15f).toPx() }.toInt().coerceAtLeast(1)
    LaunchedEffect(scroll.maxValue) { nav.panelLines = (scroll.maxValue + step - 1) / step }
    LaunchedEffect(nav.panelLine) { scroll.animateScrollTo((nav.panelLine * step).coerceAtMost(scroll.maxValue)) }
    return scroll
}


/** "▲▼ scroll  ·  " when the open reading panel has more than fits, otherwise nothing. */
private fun scrollHint(nav: Nav) = if (nav.panelLines > 0) "▲▼ scroll  ·  " else ""
