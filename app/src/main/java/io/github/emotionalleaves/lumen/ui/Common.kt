package io.github.emotionalleaves.lumen.ui

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date

val Night = Color(0xFF05070D)
val Ink = Color(0xFFF4F6FB)
val InkSoft = Color(0xB3F4F6FB)
val InkFaint = Color(0x66F4F6FB)
val Glass = Color(0x1FFFFFFF)
val GlassStrong = Color(0x33FFFFFF)

/** Sizes worked out from the screen height, so the layout holds on 5" and 7" handhelds alike. */
class Dims(val h: Dp, val w: Dp) {
    val pad = (w.value * 0.045f).dp
    val tile = (h.value * 0.165f).dp
    val tileFocused = (h.value * 0.25f).dp
    val gap = (h.value * 0.028f).dp
    val corner = (h.value * 0.035f).dp
    fun sp(fraction: Float): TextUnit = (h.value * fraction).sp
}

/** The time, the battery percent, and how long the battery should last ("About 3 h left"), when known. */
data class Clock(val time: String, val battery: Int?, val hoursLeft: Double?)

@Composable
fun rememberClock(): Clock {
    val context = LocalContext.current
    var now by remember { mutableStateOf(Date()) }
    var battery by remember { mutableStateOf<Int?>(null) }
    var left by remember { mutableStateOf<Double?>(null) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            val (pct, _, hours) = batteryNow(context)
            battery = pct
            left = hours
            delay(15_000)
        }
    }
    return Clock(DateFormat.getTimeInstance(DateFormat.SHORT).format(now), battery, left)
}

/**
 * The battery right now: percent, charging, and hours left at the recent rate. Each call also stores a reading;
 * they're kept between visits (and taken by the in-game menu too), so time spent playing counts toward the estimate.
 */
fun batteryNow(context: Context): Triple<Int?, Boolean, Double?> {
    val (pct, charging) = readBattery(context)
    if (pct == null) return Triple(null, charging, null)
    val sp = context.getSharedPreferences("lumen_battery", Context.MODE_PRIVATE)
    val samples = io.github.emotionalleaves.lumen.data.BatteryEstimate.record(
        io.github.emotionalleaves.lumen.data.BatteryEstimate.decode(sp.getString("samples", null)), System.currentTimeMillis(), pct, charging)
    sp.edit().putString("samples", io.github.emotionalleaves.lumen.data.BatteryEstimate.encode(samples)).apply()
    return Triple(pct, charging, io.github.emotionalleaves.lumen.data.BatteryEstimate.hoursLeft(samples))
}

private fun readBattery(context: Context): Pair<Int?, Boolean> {
    val i: Intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null to false
    val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
    val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    return (if (level >= 0 && scale > 0) level * 100 / scale else null) to charging
}

/**
 * The big background: a deep gradient in the focused app's color, a soft glow that drifts very slowly,
 * and the app's icon blown up and faded into the right side.
 */
@Composable
fun HeroBackground(tint: Int, icon: ImageBitmap?, dims: Dims, art: Boolean = true, photo: ImageBitmap? = null) {
    val color by animateColorAsState(Color(tint), tween(700), label = "tint")
    // Static glow: an always-moving background redrew the whole screen every frame and cost smoothness.
    val t = 0.5f
    val iconAlpha by animateFloatAsState(if (icon != null && art) 1f else 0f, tween(500), label = "ia")

    Box(Modifier.fillMaxSize().background(Night)) {
        Canvas(Modifier.fillMaxSize()) {
            val deep = lerp(Night, color, 0.42f)
            drawRect(Brush.linearGradient(listOf(deep, lerp(Night, color, 0.16f), Night), start = Offset(size.width, 0f), end = Offset(0f, size.height)))
            drawCircle(
                Brush.radialGradient(listOf(color.copy(alpha = 0.55f), Color.Transparent), center = Offset(size.width * (0.72f + 0.08f * t), size.height * (0.18f + 0.1f * t)), radius = size.height * 0.95f),
                radius = size.height * 0.95f, center = Offset(size.width * (0.72f + 0.08f * t), size.height * (0.18f + 0.1f * t)),
            )
            drawCircle(
                Brush.radialGradient(listOf(lerp(color, Color.White, 0.25f).copy(alpha = 0.14f), Color.Transparent), center = Offset(size.width * (0.25f - 0.1f * t), size.height * 1.05f), radius = size.height * 0.8f),
                radius = size.height * 0.8f, center = Offset(size.width * (0.25f - 0.1f * t), size.height * 1.05f),
            )
        }
        if (photo != null) {
            // A game screenshot fills the right side, fading into the dark on the left.
            Image(
                photo, null, contentScale = ContentScale.Crop,
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(0.72f).alpha(0.55f),
            )
        } else if (icon != null) {
            Image(
                icon, null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = dims.pad)
                    .size(dims.h * 0.78f)
                    .alpha(0.20f * iconAlpha),
            )
        }
        // Keeps the left side and the bottom dark enough for text.
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Night.copy(alpha = 0.78f), 0.55f to Night.copy(alpha = 0.25f), 1f to Color.Transparent)))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to Night.copy(alpha = 0.85f))))
        // Keeps the top bar readable over bright game screenshots.
        if (photo != null) Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Night.copy(alpha = 0.75f), 0.3f to Color.Transparent)))
    }
}

/** A square app tile. Focused tiles grow, get a bright edge and a soft glow. */
@Composable
fun AppTile(icon: ImageBitmap?, tint: Int, focused: Boolean, size: Dp, corner: Dp, isLibrary: Boolean = false, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(corner)
    val c = Color(tint)
    val glow by animateFloatAsState(if (focused) 1f else 0f, tween(180), label = "glow")
    Box(
        modifier
            .size(size)
            .shadow((14 * glow).dp, shape, ambientColor = c, spotColor = c)
            .clip(shape)
            .background(Brush.linearGradient(listOf(lerp(c, Color.Black, 0.35f), lerp(c, Night, 0.75f))))
            .border(if (focused) 2.5.dp else 1.dp, if (focused) Ink else Color(0x26FFFFFF), shape),
        contentAlignment = Alignment.Center,
    ) {
        if (isLibrary) {
            Icon(Icons.Rounded.GridView, null, tint = Ink, modifier = Modifier.size(size * 0.42f))
        } else if (icon != null) {
            Image(icon, null, modifier = Modifier.size(size * 0.74f), contentScale = ContentScale.Fit)
        }
        if (!focused) Box(Modifier.fillMaxSize().background(Night.copy(alpha = 0.18f)))
    }
}

/** A small round button symbol with a word after it, for the hint bar along the bottom. */
@Composable
fun Hint(glyph: String, label: String, dims: Dims) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        val wide = glyph.length > 1
        Box(
            (if (wide) Modifier.height(dims.h * 0.058f).widthIn(min = dims.h * 0.058f) else Modifier.size(dims.h * 0.058f))
                .clip(if (wide) RoundedCornerShape(50) else CircleShape)
                .background(GlassStrong).padding(horizontal = if (wide) 7.dp else 0.dp),
            contentAlignment = Alignment.Center,
        ) { Text(glyph, color = Ink, fontSize = dims.sp(0.03f), fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) }
        Text(label, color = InkSoft, fontSize = dims.sp(0.034f))
    }
}

/** A dark fade along the bottom so lists can scroll under the hint bar without clashing with it. */
@Composable
fun BottomScrim(dims: Dims, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(dims.h * 0.2f).background(Brush.verticalGradient(listOf(Color.Transparent, Night.copy(alpha = 0.92f), Night))))
}

@Composable
fun HintBar(items: List<Pair<String, String>>, dims: Dims, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(dims.gap * 1.2f), verticalAlignment = Alignment.CenterVertically) {
        items.forEach { (g, l) -> Hint(g, l, dims) }
    }
}

/**
 * Button letters as printed on the button you actually press: they follow the Retroid's Xbox/Retro controller
 * style (see [io.github.emotionalleaves.lumen.input.ButtonLabels]) and the "swap confirm and back" setting.
 */
fun confirmGlyph(swap: Boolean) = io.github.emotionalleaves.lumen.input.ButtonLabels.run { printed(confirmKey(swap)) }
fun backGlyph(swap: Boolean) = io.github.emotionalleaves.lumen.input.ButtonLabels.run { printed(backKey(swap)) }
fun xGlyph() = io.github.emotionalleaves.lumen.input.ButtonLabels.printed(android.view.KeyEvent.KEYCODE_BUTTON_X)
fun yGlyph() = io.github.emotionalleaves.lumen.input.ButtonLabels.printed(android.view.KeyEvent.KEYCODE_BUTTON_Y)

/** Base hues for drawn covers, so a system's games look like they belong together (degrees). */
private val SYSTEM_HUES = mapOf(
    "nintendo" to 355f, "game boy advance" to 265f, "game boy color" to 300f, "game boy" to 95f, "snes" to 250f, "super nintendo" to 250f,
    "nintendo 64" to 140f, "gamecube" to 270f, "ds" to 210f, "3ds" to 0f, "wii" to 200f, "switch" to 350f,
    "playstation" to 220f, "psp" to 230f, "genesis" to 0f, "mega drive" to 0f, "master system" to 5f, "game gear" to 215f,
    "saturn" to 240f, "dreamcast" to 25f, "sega cd" to 200f, "32x" to 15f, "turbografx" to 30f, "pc engine" to 30f,
    "neo geo" to 45f, "arcade" to 50f, "atari" to 20f, "steam" to 210f, "dos" to 180f, "amiga" to 15f,
)

/**
 * A cover drawn for a game no art could be found for (ROM hacks, homebrew, offline): every game has a picture.
 * The system's colour with a small shift per game, the system name on a band, a large faint initial, the title.
 */
@Composable
fun DrawnCover(title: String, system: String, size: Dp) {
    val sys = system.lowercase()
    val base = SYSTEM_HUES.entries.sortedByDescending { it.key.length }.firstOrNull { sys.contains(it.key) }?.value
        ?: ((sys.hashCode() and 0x7fffffff) % 360).toFloat()
    val hue = (base + ((title.hashCode() and 0x7fffffff) % 41 - 20) + 360f) % 360f
    val top = Color.hsv(hue, 0.55f, 0.62f); val bottom = Color.hsv((hue + 25f) % 360f, 0.75f, 0.16f)
    val initial = title.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "?"
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(top, bottom)))) {
        Text(
            initial, color = Color.White.copy(alpha = 0.13f), fontSize = (size.value * 0.95f).sp, fontWeight = FontWeight.Black,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = size * 0.02f),
        )
        Box(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.28f)).padding(horizontal = size * 0.08f, vertical = size * 0.035f)) {
            Text(system.uppercase(), color = Color.White.copy(alpha = 0.85f), fontSize = (size.value * 0.065f).sp, fontWeight = FontWeight.SemiBold,
                letterSpacing = (size.value * 0.006f).sp, maxLines = 1)
        }
        Text(
            title, color = Color.White, fontSize = (size.value * 0.12f).sp, fontWeight = FontWeight.Bold, maxLines = 3,
            lineHeight = (size.value * 0.135f).sp, modifier = Modifier.align(Alignment.BottomStart).padding(size * 0.08f),
        )
    }
}

/** A pill-shaped choice; filled white when focused. */
@Composable
fun Pill(text: String, focused: Boolean, dims: Dims, modifier: Modifier = Modifier, leading: (@Composable () -> Unit)? = null) {
    val bg by animateColorAsState(if (focused) Ink else Glass, tween(140), label = "pill")
    val fg = if (focused) Night else Ink
    Row(
        modifier.clip(RoundedCornerShape(50)).background(bg)
            .border(1.dp, if (focused) Ink else Color(0x33FFFFFF), RoundedCornerShape(50))
            .padding(horizontal = dims.h * 0.05f, vertical = dims.h * 0.022f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        leading?.invoke()
        Text(text, color = fg, fontSize = dims.sp(0.04f), fontWeight = FontWeight.SemiBold)
    }
}

/** Soft light sweep across focused cards, drawn on top of their content. */
fun Modifier.focusSheen(on: Boolean): Modifier = if (!on) this else drawWithContent {
    drawContent()
    drawRect(Brush.verticalGradient(listOf(Color(0x22FFFFFF), Color.Transparent), endY = size.height * 0.6f))
}

/** A game tile: box art filling the tile, or the game's name on its system's color while art loads. */
@Composable
fun GameTile(art: ImageBitmap?, title: String, system: String, tint: Int, focused: Boolean, size: Dp, corner: Dp, fit: Boolean = false, modifier: Modifier = Modifier, note: String? = null, badge: String? = null) {
    val shape = RoundedCornerShape(corner)
    val c = Color(tint)
    val glow by animateFloatAsState(if (focused) 1f else 0f, tween(180), label = "glow")
    Box(
        modifier.size(size)
            .shadow((14 * glow).dp, shape, ambientColor = c, spotColor = c)
            .clip(shape)
            .background(Brush.linearGradient(listOf(lerp(c, Color.Black, 0.3f), lerp(c, Night, 0.8f))))
            .border(if (focused) 2.5.dp else 1.dp, if (focused) Ink else Color(0x26FFFFFF), shape),
        contentAlignment = Alignment.Center,
    ) {
        if (art != null) {
            Image(art, title, contentScale = if (fit) ContentScale.Fit else ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            DrawnCover(title, system, size)
        }
        if (!focused) Box(Modifier.fillMaxSize().background(Night.copy(alpha = if (note != null) 0.45f else 0.18f)))
        // A bright tag in the corner, e.g. "New" for a game added in the last few days.
        if (badge != null) Text(
            badge, color = Color.White, fontSize = (size.value * 0.07f).sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
            modifier = Modifier.align(Alignment.TopStart).padding(size * 0.05f)
                .background(if (badge == "Finished") Color(0xFFC9932A) else Color(0xFF2F7BFF), RoundedCornerShape(50)).padding(horizontal = size * 0.05f, vertical = size * 0.012f),
        )
        // A small label along the bottom, e.g. "Not installed" for a PC game GameNative hasn't downloaded yet.
        if (note != null) Text(
            note, color = Ink, fontSize = (size.value * 0.075f).sp, maxLines = 1,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = size * 0.05f)
                .background(Night.copy(alpha = 0.7f), RoundedCornerShape(50)).padding(horizontal = size * 0.06f, vertical = size * 0.015f),
        )
    }
}

/** A steady color per system for tiles that have no art yet. */
fun systemTint(platform: String): Int {
    val palette = intArrayOf(0xFF2F5BD3.toInt(), 0xFF7A3FD1.toInt(), 0xFFCB4B3A.toInt(), 0xFF1E9C7A.toInt(), 0xFFD08A1E.toInt(), 0xFF2A93C9.toInt(), 0xFFB23C8A.toInt())
    return palette[(platform.hashCode() and 0x7fffffff) % palette.size]
}
