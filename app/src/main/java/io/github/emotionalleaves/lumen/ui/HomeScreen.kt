package io.github.emotionalleaves.lumen.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Battery5Bar
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.emotionalleaves.lumen.data.AppRepository
import io.github.emotionalleaves.lumen.data.EsDe
import io.github.emotionalleaves.lumen.data.EsGame
import io.github.emotionalleaves.lumen.data.PerfMode
import io.github.emotionalleaves.lumen.input.Pad

/** Kept outside the screen so coming back to Home finds the row exactly where it was. */
private val homeRowState = androidx.compose.foundation.lazy.LazyListState()

@Composable
fun HomeScreen(nav: Nav, dims: Dims) {
    val items = nav.homeItems()
    val focused = items.getOrNull(nav.homeIndex)
    val focusedApp = (focused as? HomeItem.AppTile)?.app
    val focusedGame = (focused as? HomeItem.GameTile)?.game
    val tint = focusedApp?.tint ?: focusedGame?.let { nav.tint(it) ?: systemTint(it.platform) } ?: AppRepository.DEFAULT_TINT

    val esFocused = focusedApp != null && focusedApp.pkg.startsWith("org.es_de") && nav.esRecent.isNotEmpty()
    Box(Modifier.fillMaxSize()) {
        // Your own latest screenshot of the game first (where you left off), then the library's picture.
        val shot = focusedGame?.let { g -> nav.capturesOf(g).firstOrNull { it.endsWith(".png", true) } }
        if (shot != null) LaunchedEffect(shot) { if (shot !in nav.captureThumbs) nav.fxCapture(shot) }
        val photo = focusedGame?.let { shot?.let { p -> nav.captureThumbs[p] } ?: nav.art(it, snap = true) ?: nav.art(it) }
        HeroBackground(tint, focusedApp?.icon, dims, art = !esFocused, photo = photo)
        if (esFocused) CoverFan(nav.esRecent, dims, Modifier.align(Alignment.BottomEnd))

        // Moving down into the game hub slides the page up, like scrolling a console's home screen.
        val lift by androidx.compose.animation.core.animateDpAsState(if (nav.zone == Zone.Hub) -(dims.h * 0.42f) else 0.dp, androidx.compose.animation.core.tween(320), label = "lift")
        Column(Modifier.fillMaxSize().offset(y = lift)) {
            TopBar(nav, dims)
            Spacer(Modifier.height(dims.h * 0.03f))
            TileRow(nav, items, dims)
            Spacer(Modifier.height(dims.h * 0.035f))
            Details(nav, focused, dims)
            Spacer(Modifier.height(dims.h * 0.08f))
            Hub(nav, focused, dims)
        }

        HintBar(
            listOf(
                confirmGlyph(nav.settings.nintendoLayout) to (if (focused is HomeItem.LibraryTile) "Open" else "Play"),
                xGlyph() to "Options",
                "☰" to "Quick menu",
                yGlyph() to "Search",
                "L1 R1" to "Games / Media",
            ),
            dims,
            Modifier.align(Alignment.BottomStart).padding(start = dims.pad, bottom = dims.h * 0.045f),
        )
    }
}

@Composable
private fun TopBar(nav: Nav, dims: Dims) {
    val (time, battery, batteryLeft) = rememberClock()
    Row(
        Modifier.fillMaxWidth().padding(start = dims.pad, end = dims.pad, top = dims.h * 0.05f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Tab.entries.forEach { t ->
            val selected = t == nav.tab
            Column(
                Modifier.padding(end = dims.gap * 1.4f).clickable(remember { MutableInteractionSource() }, null) {
                    if (!selected) nav.tap(if (t.ordinal > nav.tab.ordinal) Pad.R1 else Pad.L1)
                },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    t.label, color = if (selected) Ink else InkFaint,
                    fontSize = dims.sp(0.052f), fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                )
                Box(Modifier.padding(top = 4.dp).size(width = dims.h * 0.05f, height = 2.5.dp).clip(RoundedCornerShape(2.dp)).background(if (selected) Ink else Color.Transparent))
            }
        }
        Spacer(Modifier.weight(1f))
        val topOn = nav.zone == Zone.Top && nav.overlay == null
        TopButton(Icons.Rounded.Search, topOn && nav.topIndex == 0, dims) { nav.zone = Zone.Top; nav.topIndex = 0; nav.tap(Pad.Confirm) }
        Spacer(Modifier.width(dims.gap * 0.6f))
        TopButton(Icons.Rounded.Settings, topOn && nav.topIndex == 1, dims) { nav.zone = Zone.Top; nav.topIndex = 1; nav.tap(Pad.Confirm) }
        Spacer(Modifier.width(dims.gap))
        nav.setupStatus?.let { st ->
            Text(st, color = Ink, fontSize = dims.sp(0.032f), maxLines = 1,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(Glass).padding(horizontal = 10.dp, vertical = 4.dp))
            Spacer(Modifier.width(dims.gap))
        }
        if (nav.update != null) {
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(Glass).padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.SystemUpdate, null, tint = Ink, modifier = Modifier.size(dims.h * 0.045f))
                Spacer(Modifier.width(6.dp))
                Text("v${nav.update!!.version} ready", color = Ink, fontSize = dims.sp(0.032f))
            }
            Spacer(Modifier.width(dims.gap))
        }
        val profileOn = topOn && nav.topIndex == 2
        Box(
            Modifier.size(dims.h * 0.075f).clip(CircleShape).background(Color(0xFF3A5BD9))
                .border(if (profileOn) 2.5.dp else 0.dp, if (profileOn) Ink else Color.Transparent, CircleShape)
                .clickable { nav.zone = Zone.Top; nav.topIndex = 2; nav.tap(Pad.Confirm) },
            contentAlignment = Alignment.Center,
        ) { Text(nav.settings.profileName.take(1).uppercase(), color = Ink, fontWeight = FontWeight.Bold, fontSize = dims.sp(0.036f)) }
        Spacer(Modifier.width(dims.gap))
        // While the sleep timer runs: a moon and the minutes left (the clock above ticks every 15 s, so this updates).
        nav.sleepAt?.let { at -> ((at - System.currentTimeMillis()) / 60_000L).takeIf { at > System.currentTimeMillis() }?.coerceAtLeast(1) }?.let { mins ->
            Icon(Icons.Rounded.Bedtime, "Sleep timer", tint = InkSoft, modifier = Modifier.size(dims.h * 0.045f))
            Text("${mins}m", color = InkSoft, fontSize = dims.sp(0.036f))
            Spacer(Modifier.width(dims.gap))
        }
        if (battery != null) {
            Icon(Icons.Rounded.Battery5Bar, null, tint = InkSoft, modifier = Modifier.size(dims.h * 0.05f))
            // Amber when it's getting low, so it's noticed before the game is cut off.
            val low = battery <= 15 || (batteryLeft != null && batteryLeft < 0.5)
            Text("$battery%" + (batteryLeft?.let { "  ·  " + io.github.emotionalleaves.lumen.data.BatteryEstimate.short(it) } ?: ""), color = if (low) Color(0xFFFFB347) else InkSoft, fontSize = dims.sp(0.036f))
            Spacer(Modifier.width(dims.gap))
        }
        Text(time, color = Ink, fontSize = dims.sp(0.042f), fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun TileRow(nav: Nav, items: List<HomeItem>, dims: Dims) {
    val state = homeRowState
    // Load art for the tiles around the focused one ahead of time, so nothing pops in while scrolling.
    LaunchedEffect(nav.homeIndex, items.size) {
        for (d in -2..5) (items.getOrNull(nav.homeIndex + d) as? HomeItem.GameTile)?.game?.let { g ->
            nav.art(g); if (d in -1..1) nav.art(g, snap = true)
        }
    }
    LaunchedEffect(nav.homeIndex, nav.tab, items.size) {
        // The focused tile stays at the left edge and everything else slides past it, console style.
        state.animateScrollToItem(nav.homeIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0)))
    }
    LazyRow(
        state = state,
        contentPadding = PaddingValues(start = dims.pad, end = dims.w),
        horizontalArrangement = Arrangement.spacedBy(dims.gap),
        verticalAlignment = Alignment.Top,
        userScrollEnabled = true,
        modifier = Modifier.fillMaxWidth().height(dims.tileFocused + 4.dp),
    ) {
        itemsIndexed(items, key = { _, it -> when (it) { is HomeItem.AppTile -> it.app.key; is HomeItem.GameTile -> it.game.key; else -> "library" } }) { i, item ->
            val isFocused = i == nav.homeIndex
            val tileFocused = isFocused && nav.overlay == null
            val tileSize by androidx.compose.animation.core.animateDpAsState(if (isFocused) dims.tileFocused else dims.tile, androidx.compose.animation.core.tween(170), label = "tile")
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable(remember { MutableInteractionSource() }, null) { nav.tapHome(i) },
            ) {
                when (item) {
                    is HomeItem.AppTile -> AppTile(item.app.icon, item.app.tint, tileFocused, tileSize, dims.corner)
                    is HomeItem.GameTile -> GameTile(
                        nav.art(item.game), item.game.title, nav.systemName(item.game),
                        nav.tint(item.game) ?: systemTint(item.game.platform), tileFocused,
                        tileSize, dims.corner,
                        note = item.game.region.takeIf { io.github.emotionalleaves.lumen.games.PcGames.isPc(item.game) }, badge = nav.badgeFor(item.game),
                    )
                    HomeItem.LibraryTile -> AppTile(null, 0xFF2A3350.toInt(), tileFocused, tileSize, dims.corner, isLibrary = true)
                }
                if (isFocused) {
                    Column(Modifier.padding(start = dims.gap, end = dims.gap * 0.5f).widthIn(max = dims.h * 0.5f)) {
                        Text(
                            when (item) { is HomeItem.AppTile -> item.app.label; is HomeItem.GameTile -> item.game.title; else -> "Game Library" },
                            color = Ink, fontSize = dims.sp(0.042f), fontWeight = FontWeight.SemiBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            when (item) {
                                is HomeItem.AppTile -> item.app.kind.label
                                is HomeItem.GameTile -> nav.systemName(item.game)
                                else -> if (nav.games.isNotEmpty()) "${nav.visibleGames().size} games" else "Everything installed"
                            },
                            color = InkSoft, fontSize = dims.sp(0.032f), maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Details(nav: Nav, item: HomeItem?, dims: Dims) {
    if (item == null) {
        Column(Modifier.padding(horizontal = dims.pad)) {
            Text("Nothing here yet", color = Ink, fontSize = dims.sp(0.07f), fontWeight = FontWeight.Light)
            Text("Install ES-DE, an emulator or a game and it will show up here.", color = InkSoft, fontSize = dims.sp(0.038f))
        }
        return
    }
    AnimatedContent(
        targetState = item,
        transitionSpec = { (fadeIn(tween(220)) + slideInHorizontally(tween(260)) { it / 14 }) togetherWith fadeOut(tween(120)) },
        contentKey = { when (it) { is HomeItem.AppTile -> it.app.key; is HomeItem.GameTile -> it.game.key; else -> "library" } },
        label = "details",
    ) { shown ->
        Column(Modifier.padding(horizontal = dims.pad)) {
            val title = when (shown) { is HomeItem.AppTile -> shown.app.label; is HomeItem.GameTile -> shown.game.title; else -> "Game Library" }
            Text(
                title, color = Ink, fontSize = dims.sp(0.085f), fontWeight = FontWeight.Light,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.offset(x = (-2).dp),
            )
            Spacer(Modifier.height(4.dp))
            Text(subtitle(nav, shown), color = InkSoft, fontSize = dims.sp(0.037f), maxLines = 1)
            (shown as? HomeItem.GameTile)?.let { nav.notes[it.game.key] }?.let { note ->
                Spacer(Modifier.height(2.dp))
                Text("✎  $note", color = Ink, fontSize = dims.sp(0.034f), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(dims.h * 0.04f))
            Row(horizontalArrangement = Arrangement.spacedBy(dims.gap), verticalAlignment = Alignment.CenterVertically) {
                val actions = nav.zone == Zone.Actions && nav.overlay == null
                Pill(
                    if (shown is HomeItem.LibraryTile) "Open" else "Play",
                    focused = actions && nav.actionIndex == 0, dims = dims,
                    modifier = Modifier.clickable { nav.zone = Zone.Actions; nav.actionIndex = 0; nav.tap(Pad.Confirm) },
                    leading = { Icon(Icons.Rounded.PlayArrow, null, tint = if (actions && nav.actionIndex == 0) Night else Ink, modifier = Modifier.size(dims.h * 0.05f)) },
                )
                if (shown is HomeItem.AppTile || shown is HomeItem.GameTile) {
                    val f = actions && nav.actionIndex == 1
                    Box(
                        Modifier.size(dims.h * 0.094f).clip(CircleShape).background(if (f) Ink else Glass)
                            .clickable { nav.zone = Zone.Actions; nav.actionIndex = 1; nav.tap(Pad.Confirm) },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.MoreHoriz, "Options", tint = if (f) Night else Ink) }
                }
            }
        }
    }
}

private fun subtitle(nav: Nav, item: HomeItem): String {
    if (item is HomeItem.GameTile) {
        val g = item.game
        val player = nav.chosenPlayer(g)?.second
        val used = nav.lastUsed[g.key]
        return listOfNotNull(
            nav.systemName(g),
            player ?: "No ${nav.systemName(g)} emulator installed",
            g.region,
            if (used == null) "New" else "Played ${ago(used)}",
        ).joinToString("  ·  ")
    }
    if (item !is HomeItem.AppTile) return when {
        nav.games.isNotEmpty() -> "${nav.visibleGames().size} games on ${nav.visibleGames().map { it.platform }.distinct().size} systems, plus your apps"
        !nav.fileAccess && !nav.rootAvailable -> "Lumen needs file access to find your games  ·  Quick menu → Find my games"
        nav.gamesScanning -> "Looking for games…"
        else -> "All your games, emulators and apps in one place"
    }
    val app = item.app
    if (app.pkg.startsWith("org.es_de")) {
        val g = nav.esRecent.firstOrNull()
        if (g != null) return "Last played  ${g.name}  ·  ${EsDe.systemName(g.system)}  ·  ${ago(g.lastPlayed)}"
        if (!nav.rootAvailable && !nav.esAccess) return "Your game library  ·  Settings can show your recent games here"
    }
    val parts = mutableListOf(app.kind.label)
    val used = nav.lastUsed[app.key]
    parts += if (used == null) "Not played yet" else "Played ${ago(used)}"
    val perf = nav.perfModes[app.key]
    if (perf != null && perf != PerfMode.Default) parts += perf.label
    return parts.joinToString("  ·  ")
}

fun ago(t: Long, now: Long = System.currentTimeMillis()): String {
    val m = (now - t) / 60_000
    return when {
        m < 1 -> "just now"
        m < 60 -> "$m min ago"
        m < 60 * 24 -> "${m / 60} h ago"
        m < 60 * 24 * 2 -> "yesterday"
        else -> "${m / (60 * 24)} days ago"
    }
}

/** The last few ES-DE games as box art, fanned out on the right like a stack on a shelf. */
@Composable
private fun CoverFan(games: List<EsGame>, dims: Dims, modifier: Modifier) {
    val covers = games.filter { it.cover != null }.take(4)
    if (covers.isEmpty()) return
    // Sits in the lower right, under the tile row, so it never covers the tiles.
    Box(modifier.padding(end = dims.pad, bottom = dims.h * 0.09f).height(dims.h * 0.44f).width(dims.w * 0.5f)) {
        covers.asReversed().forEachIndexed { revIndex, g ->
            val i = covers.size - 1 - revIndex // 0 is the newest, drawn last so it sits in front
            val img = g.cover!!
            val h = dims.h * (0.42f - 0.05f * i)
            val w = h * (img.width.toFloat() / img.height.toFloat()).coerceIn(0.6f, 1.5f)
            Image(
                img, g.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = -(dims.h * 0.17f) * i, y = -(dims.h * 0.015f) * i)
                    .graphicsLayer { rotationZ = if (i == 0) 0f else -4f * i; alpha = 1f - 0.18f * i }
                    .size(w, h)
                    .shadow(18.dp, RoundedCornerShape(dims.corner * 0.5f))
                    .clip(RoundedCornerShape(dims.corner * 0.5f)),
            )
        }
    }
}

@Composable
private fun TopButton(icon: androidx.compose.ui.graphics.vector.ImageVector, focused: Boolean, dims: Dims, onClick: () -> Unit) {
    Box(
        Modifier.size(dims.h * 0.075f).clip(CircleShape).background(if (focused) Ink else Color.Transparent).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = if (focused) Night else InkSoft, modifier = Modifier.size(dims.h * 0.05f)) }
}

/** Cards under the Play button: continue, more of the same system, surprise me, the emulator, play time; or app shortcuts. */
@Composable
private fun Hub(nav: Nav, item: HomeItem?, dims: Dims) {
    val cards = nav.hubCards(item)
    if (cards.isEmpty()) return
    // Only shown once you move down into it, so it never sits under the button hints.
    val shown by androidx.compose.animation.core.animateFloatAsState(if (nav.zone == Zone.Hub) 1f else 0f, androidx.compose.animation.core.tween(250), label = "hub")
    // Cards share the screen width so all of them fit, up to a comfortable maximum.
    val cardW = minOf(dims.w * 0.26f, (dims.w - dims.pad * 2 - dims.gap * (cards.size - 1)) / cards.size)
    Row(Modifier.padding(horizontal = dims.pad).alpha(shown), horizontalArrangement = Arrangement.spacedBy(dims.gap)) {
        cards.forEachIndexed { i, label ->
            val f = nav.zone == Zone.Hub && nav.hubIndex == i && nav.overlay == null
            val value = when (item) {
                is HomeItem.GameTile -> when (label) {
                    "Continue" -> nav.saveStates[item.game.key]?.let { "Saved " + android.text.format.DateUtils.getRelativeTimeSpanString(it).toString().lowercase() } ?: ""
                    "Emulator" -> nav.chosenPlayer(item.game)?.second ?: "None installed"
                    // "2 h · yesterday", or "Played today" when the time played is still under a minute.
                    "Play time" -> {
                        val total = nav.playTime[item.game.key]?.takeIf { it >= 60_000 }?.let { hours(it) }
                        val last = nav.lastUsed[item.game.key]?.let { android.text.format.DateUtils.getRelativeTimeSpanString(it, System.currentTimeMillis(), android.text.format.DateUtils.DAY_IN_MILLIS).toString().lowercase() }
                        when {
                            total != null -> listOfNotNull(total, last).joinToString("  ·  ")
                            last != null -> "Played $last"
                            else -> "Not played yet"
                        }
                    }
                    "Surprise me" -> "Random game"
                    // Short enough for the card: your share of the system's best-known games, when known.
                    "Missing ${nav.systemName(item.game)} games" -> nav.coverage[item.game.platform]?.takeIf { it.second > 0 }?.let { (have, of) -> "$have of $of owned" } ?: "See the list"
                    nav.seriesCard(item.game) -> nav.seriesOf(item.game)?.let { s -> val gs = nav.seriesGames(s); val systems = gs.map { it.platform }.distinct().size; "${gs.size} games" + if (systems > 1) " on $systems systems" else "" } ?: ""
                    else -> nav.visibleGames().count { it.platform == item.game.platform }.let { if (it == 1) "1 game" else "$it games" }
                }
                is HomeItem.AppTile -> when (label) {
                    "Performance" -> (nav.perfModes[item.app.key] ?: PerfMode.Default).label
                    "App info" -> item.app.kind.label
                    else -> ""
                }
                else -> ""
            }
            // The Continue card shows the picture saved with the state, like a console's resume card.
            val shot = if (label == "Continue" && item is HomeItem.GameTile) savePicture(nav, item.game) else null
            Box(Modifier.width(cardW).height(dims.h * 0.24f).clip(RoundedCornerShape(dims.corner))) {
            if (shot != null) {
                Image(shot, null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.matchParentSize())
                Box(Modifier.matchParentSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0x33000000), Color(0xCC000000)))))
            }
            Column(
                Modifier.matchParentSize().clip(RoundedCornerShape(dims.corner))
                    .background(if (f && shot == null) Ink else if (shot != null) Color.Transparent else Glass)
                    .border(if (f && shot != null) 3.dp else 1.dp, if (f) Ink else Color(0x22FFFFFF), RoundedCornerShape(dims.corner))
                    .clickable { nav.zone = Zone.Hub; nav.hubIndex = i; nav.tap(Pad.Confirm) }
                    .padding(dims.gap),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                val dark = f && shot == null
                Text(label, color = if (dark) Night.copy(alpha = 0.7f) else InkSoft, fontSize = dims.sp(0.032f), maxLines = 2)
                Text(value, color = if (dark) Night else Ink, fontSize = dims.sp(0.045f), fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            }
        }
    }
}
