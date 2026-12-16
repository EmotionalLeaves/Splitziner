package io.github.emotionalleaves.lumen

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import io.github.emotionalleaves.lumen.data.PerfMode
import io.github.emotionalleaves.lumen.data.Prefs
import io.github.emotionalleaves.lumen.data.SystemControls
import io.github.emotionalleaves.lumen.input.Pad
import io.github.emotionalleaves.lumen.input.PadMapper
import io.github.emotionalleaves.lumen.root.Root
import io.github.emotionalleaves.lumen.ui.Dims
import io.github.emotionalleaves.lumen.ui.Ink
import io.github.emotionalleaves.lumen.ui.InkFaint
import io.github.emotionalleaves.lumen.ui.InkSoft
import io.github.emotionalleaves.lumen.ui.Glass
import io.github.emotionalleaves.lumen.ui.Night
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/** What's being played right now, so the in-game menu knows which emulator it's over. */
object NowPlaying {
    fun set(context: Context, title: String, pkg: String, retroArch: Boolean, gameKey: String? = null, platform: String? = null) {
        context.getSharedPreferences("lumen", Context.MODE_PRIVATE).edit()
            .putString("np_title", title).putString("np_pkg", pkg).putBoolean("np_ra", retroArch)
            .putString("np_key", gameKey).putString("np_platform", platform).putLong("np_since", System.currentTimeMillis())
            // The title as it goes into capture file names, for the root button watcher to read (see Root.comboScript).
            .putString("np_file", Root.captureTitle(title)).apply()
    }
    fun gameKey(context: Context) = context.getSharedPreferences("lumen", Context.MODE_PRIVATE).getString("np_key", null)
    fun platform(context: Context) = context.getSharedPreferences("lumen", Context.MODE_PRIVATE).getString("np_platform", null)
    fun clear(context: Context) = context.getSharedPreferences("lumen", Context.MODE_PRIVATE).edit().remove("np_pkg").remove("np_title").remove("np_file").apply()
    fun title(context: Context) = context.getSharedPreferences("lumen", Context.MODE_PRIVATE).getString("np_title", null)
    fun pkg(context: Context) = context.getSharedPreferences("lumen", Context.MODE_PRIVATE).getString("np_pkg", null)
    fun retroArch(context: Context) = context.getSharedPreferences("lumen", Context.MODE_PRIVATE).getBoolean("np_ra", false)
    /** When the game was started from Lumen (0 if unknown, as for a game ES-DE opened). */
    fun since(context: Context) = context.getSharedPreferences("lumen", Context.MODE_PRIVATE).getLong("np_since", 0L)
}

/**
 * The in-game menu's line about this sitting: "Playing for 42 min · 12 h in all". Null when the start time is
 * unknown or doesn't make sense (in the future, or more than a day ago: a stale record, not a real session).
 */
fun sessionLine(since: Long, now: Long, before: Long): String? {
    val ms = now - since
    if (since <= 0L || ms < 0L || ms > 24 * 3600_000L) return null
    val mins = ms / 60_000L
    val here = if (mins < 1) "Started just now" else "Playing for ${io.github.emotionalleaves.lumen.ui.hours(ms)}"
    return if (before >= 3600_000L) "$here  ·  ${io.github.emotionalleaves.lumen.ui.hours(before + ms)} in all" else here
}

/**
 * RetroArch's network commands: plain text sent to UDP port 55355 on the device itself. Lumen turns this
 * on in RetroArch's settings, so the in-game menu can save, load, fast-forward and more without RetroArch's own menu.
 */
/**
 * RetroArch's own keyboard hotkeys (its defaults), pressed with root. RetroArch on Android doesn't open its
 * network command port, so this is how the in-game menu reaches the running game.
 */
object RetroArchKeys {
    /** Linux key codes (F2, F4, Space, F3, M, H). RetroArch ignores Android's injected keys, so Lumen's
     *  lumenkeys helper presses them on a real kernel keyboard instead (root). */
    val FOR_COMMAND = mapOf(
        "SAVE_STATE" to 60, "LOAD_STATE" to 62, "FAST_FORWARD" to 57,
        "FPS_TOGGLE" to 61, "SHADER_NEXT" to 50, "RESET" to 35,
    )
    /** Matching RetroArch settings, written into its config so the keys work even if they'd been unbound. */
    val CONFIG = mapOf(
        "input_save_state" to "f2", "input_load_state" to "f4", "input_toggle_fast_forward" to "space",
        "input_fps_toggle" to "f3", "input_shader_next" to "m", "input_reset" to "h",
    )

    fun helper(context: Context) = java.io.File(context.applicationInfo.nativeLibraryDir, "liblumenkeys.so")

    fun press(context: Context, cmd: String): Boolean {
        val key = FOR_COMMAND[cmd] ?: return false
        val h = helper(context)
        return h.isFile && Root.available() && Root.run("'${h.absolutePath}' $key", 10).ok
    }
}

object RetroArchCommand {
    const val PORT = 55355
    fun send(cmd: String): Boolean = runCatching {
        DatagramSocket().use { s ->
            val b = cmd.toByteArray()
            s.send(DatagramPacket(b, b.size, InetAddress.getLoopbackAddress(), PORT))
        }
        true
    }.getOrDefault(false)
}

enum class InGame(val label: String, val raOnly: Boolean = false, val rootOnly: Boolean = false) {
    Resume("Resume"),
    SaveState("Save state", raOnly = true),
    LoadState("Load state", raOnly = true),
    FastForward("Fast-forward on/off", raOnly = true),
    Fps("Show FPS on/off", raOnly = true),
    Shader("Next screen filter", raOnly = true),
    Reset("Restart game", raOnly = true),
    Perf("Performance", rootOnly = true),
    StickSensitivity("Stick sensitivity"),
    StickDeadZone("Stick dead zone"),
    Volume("Volume"),
    Brightness("Brightness", rootOnly = true),
    Screenshot("Screenshot", rootOnly = true),
    /** Jot down where you are ("beat gym 3, go to Lilycove") without leaving the game for long: Lumen's keyboard, then straight back. */
    Note("Write a note"),
    /** Credits rolling? Mark it finished right here, the moment it happens. */
    Finished("Mark as finished"),
    /** Done for now: save your place, close the game, back to Lumen; Continue picks it up again. */
    SaveAndClose("Save and close", raOnly = true, rootOnly = true),
    Close("Close game", rootOnly = true),
    Home("Go to Lumen"),
    /** The button shortcuts that work while playing, so nobody has to remember them. */
    Controls("Button shortcuts"),
}

/** The shortcuts that work in a game with these settings: (buttons, what they do). */
fun inGameShortcuts(s: io.github.emotionalleaves.lumen.data.Settings, root: Boolean, retroArch: Boolean): List<Pair<String, String>> = buildList {
    if (root && s.gameMenu) add("L3 + R3" to "This menu")
    when (s.combo) {
        io.github.emotionalleaves.lumen.data.Combo.SelectStart -> if (root) add("Select + Start" to "Back to Lumen")
        io.github.emotionalleaves.lumen.data.Combo.HomeButton -> if (root) add("Home" to "Back to Lumen")
        io.github.emotionalleaves.lumen.data.Combo.Off -> {}
    }
    if (root && s.captureButton) { add("Select + R1" to "Screenshot"); add("Select + L1" to "Start or stop a video clip") }
    if (retroArch) add("Start + Select" to "RetroArch's own menu")
}

class GameMenuActivity : ComponentActivity() {
    private lateinit var system: SystemControls
    private var index by mutableStateOf(0)
    private var volume by mutableStateOf(0.5f)
    private var brightness by mutableStateOf(0.5f)
    private var perf by mutableStateOf(PerfMode.Performance)
    private var note by mutableStateOf<String?>(null)
    private var items: List<InGame> = emptyList()
    private var root = false
    private var lastMove = 0L
    private var gameKey: String? = null
    private var platform: String? = null
    private var stick by mutableStateOf(io.github.emotionalleaves.lumen.input.StickSetting())
    private var isFinished by mutableStateOf(false)
    private var showControls by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        system = SystemControls(this)
        root = Root.available()
        val ra = NowPlaying.retroArch(this)
        gameKey = NowPlaying.gameKey(this); platform = NowPlaying.platform(this)
        stick = io.github.emotionalleaves.lumen.input.StickSetting.decode(gameKey?.let { Prefs(this).stickFor(it) })
        isFinished = gameKey?.let { it in Prefs(this).finished() } == true
        items = InGame.entries.filter { (!it.raOnly || ra) && (!it.rootOnly || root) && (it != InGame.Finished || gameKey != null) && (it != InGame.Note || gameKey != null) }
            // Stick settings for games Lumen can tune them for: RetroArch and PPSSPP.
            .filter {
                val pkg = NowPlaying.pkg(this) ?: ""
                val ppsspp = pkg in io.github.emotionalleaves.lumen.games.StandaloneControls.PPSSPP_PACKAGES
                val dolphin = io.github.emotionalleaves.lumen.games.StandaloneControls.isDolphin(pkg)
                when (it) {
                    InGame.StickSensitivity -> gameKey != null && (ra || ppsspp)
                    InGame.StickDeadZone -> gameKey != null && (ra || ppsspp || dolphin) // Dolphin has a dead zone but no sensitivity
                    else -> true
                }
            }
        volume = system.volume(); brightness = system.brightness()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        val title = NowPlaying.title(this) ?: "Game"
        val gameNote = gameKey?.let { Prefs(this).notes()[it] }
        val shortcuts = inGameShortcuts(Prefs(this).settings(), root, ra)
        // Battery, with time left: the in-game menu is where you'd want to know before the game gets cut off.
        val (pct, charging, hours) = io.github.emotionalleaves.lumen.ui.batteryNow(this)
        val batteryLine = pct?.let { p ->
            "Battery $p%" + when { charging -> "  ·  charging"; hours != null -> "  ·  " + io.github.emotionalleaves.lumen.data.BatteryEstimate.label(hours).replaceFirstChar { it.lowercase() }; else -> "" }
        }
        val batteryLow = pct != null && !charging && (pct <= 15 || (hours != null && hours < 0.5))
        val session = sessionLine(NowPlaying.since(this), System.currentTimeMillis(), gameKey?.let { Prefs(this).playTime()[it] } ?: 0L)
        val sleepMins = getSharedPreferences("lumen", MODE_PRIVATE).getLong("sleep_at", 0L).let { at -> if (at > System.currentTimeMillis()) ((at - System.currentTimeMillis()) / 60_000L).coerceAtLeast(1) else null }
        setContent {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val dims = remember(maxWidth, maxHeight) { Dims(maxHeight, maxWidth) }
                var shown by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { shown = true }
                Box(
                    Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color.Transparent, Night.copy(alpha = 0.55f), Night.copy(alpha = 0.85f))))
                        .clickable { finish() },
                )
                AnimatedVisibility(shown, enter = slideInHorizontally(tween(220)) { it } + fadeIn(), modifier = Modifier.align(Alignment.CenterEnd)) {
                    Column(
                        Modifier.fillMaxHeight().width(dims.w * 0.36f).background(Color(0xF20A0E18))
                            .padding(horizontal = dims.gap * 1.4f, vertical = dims.h * 0.05f)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Text(title, color = Ink, fontSize = dims.sp(0.048f), fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(note ?: "Game paused. ${if (root) "L3 + R3" else "Home"} brings this back.", color = InkFaint, fontSize = dims.sp(0.03f))
                        if (session != null) Text(session, color = InkFaint, fontSize = dims.sp(0.028f))
                        if (batteryLine != null) Text(batteryLine + if (batteryLow) "  ·  save soon" else "", color = if (batteryLow) Color(0xFFFFB347) else InkFaint, fontSize = dims.sp(0.028f))
                        if (sleepMins != null) Text("Sleep timer: the device sleeps in $sleepMins min", color = if (sleepMins <= 5) Color(0xFFFFB347) else InkFaint, fontSize = dims.sp(0.028f))
                        if (gameNote != null) {
                            Spacer(Modifier.height(dims.gap * 0.6f))
                            Text("✎  $gameNote", color = Ink, fontSize = dims.sp(0.032f),
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(dims.corner)).background(Color(0x22FFFFFF)).padding(dims.gap * 0.6f))
                        }
                        Spacer(Modifier.height(dims.gap))
                        // Keep the focused row on screen: the list is taller than the screen, and the pad moves the focus.
                        val requesters = remember(items) { items.map { androidx.compose.foundation.relocation.BringIntoViewRequester() } }
                        LaunchedEffect(index) { requesters.getOrNull(index)?.bringIntoView() }
                        items.forEachIndexed { i, item ->
                            val f = i == index
                            val value = when (item) {
                                InGame.Perf -> perf.label
                                InGame.Finished -> if (isFinished) "Finished ✓" else null
                                InGame.Note -> if (gameNote != null) "Edit" else null
                                InGame.Controls -> if (showControls) "Hide" else "Show"
                                InGame.StickSensitivity -> io.github.emotionalleaves.lumen.input.Stick.label(stick.sensitivity, io.github.emotionalleaves.lumen.input.Stick.auto(platform).first)
                                InGame.StickDeadZone -> io.github.emotionalleaves.lumen.input.Stick.label(stick.deadZone, io.github.emotionalleaves.lumen.input.Stick.auto(platform).second)
                                InGame.Volume -> "${(volume * 100).toInt()}%"
                                InGame.Brightness -> "${(brightness * 100).toInt()}%"
                                else -> null
                            }
                            Column(
                                Modifier.fillMaxWidth().bringIntoViewRequester(requesters[i]).clip(RoundedCornerShape(dims.corner)).background(if (f) Ink else Color.Transparent)
                                    .clickable { index = i; activate(item) }
                                    .padding(horizontal = dims.gap, vertical = dims.h * 0.011f),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(item.label, color = if (f) Night else Ink, fontSize = dims.sp(0.038f), fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                                    if (value != null) Text(if (f && item != InGame.Finished && item != InGame.Controls && item != InGame.Note) "‹  $value  ›" else value, color = if (f) Night else InkSoft, fontSize = dims.sp(0.034f))
                                }
                                val level = when (item) { InGame.Volume -> volume; InGame.Brightness -> brightness; else -> null }
                                if (level != null) {
                                    Spacer(Modifier.height(4.dp))
                                    LinearProgressIndicator(progress = { level }, modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)),
                                        color = if (f) Night else Ink, trackColor = if (f) Night.copy(alpha = 0.2f) else Glass)
                                }
                                if (item == InGame.Controls && showControls) {
                                    Spacer(Modifier.height(4.dp))
                                    if (shortcuts.isEmpty()) Text("No shortcuts are on. Turn them on in Lumen's Settings.", color = if (f) Night else InkSoft, fontSize = dims.sp(0.03f))
                                    shortcuts.forEach { (keys, what) ->
                                        Row {
                                            Text(keys, color = if (f) Night else Ink, fontSize = dims.sp(0.03f), fontWeight = FontWeight.SemiBold, modifier = Modifier.width(dims.w * 0.12f))
                                            Text(what, color = if (f) Night else InkSoft, fontSize = dims.sp(0.03f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val pad = PadMapper.fromKey(event.keyCode, Prefs(this).settings().nintendoLayout) ?: return super.dispatchKeyEvent(event)
        if (event.action != KeyEvent.ACTION_DOWN) return true
        if (event.repeatCount > 0 && !PadMapper.repeats(pad)) return true
        val now = SystemClock.uptimeMillis()
        if (event.repeatCount > 0 && now - lastMove < 90) return true
        lastMove = now
        handle(pad)
        return true
    }

    private fun tick() = window.decorView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)

    private fun handle(p: Pad) {
        val item = items.getOrNull(index)
        when (p) {
            Pad.Back, Pad.Menu, Pad.Home -> finish()
            Pad.Up -> if (index > 0) { index--; tick() }
            Pad.Down -> if (index < items.lastIndex) { index++; tick() }
            Pad.Left, Pad.Right -> item?.let { adjust(it, if (p == Pad.Right) 1 else -1) }
            Pad.Confirm -> item?.let { activate(it) }
            else -> {}
        }
    }

    private fun adjust(item: InGame, dir: Int) {
        when (item) {
            InGame.Volume -> { volume = (volume + 0.1f * dir).coerceIn(0f, 1f); system.setVolume(volume); tick() }
            InGame.Brightness -> { brightness = (brightness + 0.1f * dir).coerceIn(0.05f, 1f); val b = brightness; lifecycleScope.launch(Dispatchers.IO) { system.setBrightness(b) }; tick() }
            InGame.Perf -> {
                val modes = PerfMode.entries.filter { it != PerfMode.Default }
                perf = modes[(modes.indexOf(perf) + dir).mod(modes.size)]
                val m = perf
                lifecycleScope.launch(Dispatchers.IO) { Root.applyPerf(m) }
                note = "Performance: ${m.label}"; tick()
            }
            InGame.StickSensitivity, InGame.StickDeadZone -> {
                val key = gameKey ?: return
                val S = io.github.emotionalleaves.lumen.input.Stick
                val (aSens, aDead) = S.auto(platform)
                stick = if (item == InGame.StickSensitivity) stick.copy(sensitivity = S.step(stick.sensitivity, dir, S.SENSITIVITY, aSens))
                else stick.copy(deadZone = S.step(stick.deadZone, dir, S.DEAD_ZONE, aDead))
                Prefs(this).setStickFor(key, stick.encode())
                note = "Saved for this game. Applies the next time it starts."
                tick()
            }
            else -> {}
        }
    }

    /** RetroArch actions close the menu first, so they act on the running game. */
    private fun raAndResume(cmd: String, message: String) {
        finish()
        // Once RetroArch has its window (and focus) back, press its hotkey; without root, try its command port.
        val app = applicationContext
        Thread { Thread.sleep(600); if (!RetroArchKeys.press(app, cmd)) RetroArchCommand.send(cmd) }.start()
        runCatching { android.widget.Toast.makeText(applicationContext, message, android.widget.Toast.LENGTH_SHORT).show() }
    }

    private fun activate(item: InGame) {
        window.decorView.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        when (item) {
            InGame.Resume -> finish()
            InGame.SaveState -> raAndResume("SAVE_STATE", "Saved")
            InGame.LoadState -> raAndResume("LOAD_STATE", "Loaded your save state")
            InGame.FastForward -> raAndResume("FAST_FORWARD", "Fast-forward toggled")
            InGame.Fps -> raAndResume("FPS_TOGGLE", "FPS display toggled")
            InGame.Shader -> raAndResume("SHADER_NEXT", "Next screen filter")
            InGame.Reset -> raAndResume("RESET", "Game restarted")
            InGame.Perf, InGame.Volume, InGame.Brightness, InGame.StickSensitivity, InGame.StickDeadZone -> adjust(item, 1)
            InGame.Screenshot -> {
                finish()
                Thread {
                    Thread.sleep(600)
                    val name = Root.captureName(NowPlaying.title(this), java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")), "png")
                    Root.run("mkdir -p ${Root.CAPTURES}; screencap -p '${Root.CAPTURES}/$name'")
                }.start()
            }
            InGame.SaveAndClose -> {
                val pkg = NowPlaying.pkg(this)
                val app = applicationContext
                NowPlaying.clear(this)
                finish()
                runCatching { android.widget.Toast.makeText(app, "Saving, then closing…", android.widget.Toast.LENGTH_SHORT).show() }
                Thread {
                    // RetroArch needs its window back to take the save key, and a moment to write the state.
                    Thread.sleep(600)
                    if (!RetroArchKeys.press(app, "SAVE_STATE")) RetroArchCommand.send("SAVE_STATE")
                    Thread.sleep(2500)
                    pkg?.let { Root.forceStop(it) }
                    app.startActivity(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT).addCategory(Intent.CATEGORY_HOME))
                }.start()
            }
            InGame.Close -> {
                val pkg = NowPlaying.pkg(this)
                NowPlaying.clear(this)
                Thread { pkg?.let { Root.forceStop(it) } }.start()
                goHome()
            }
            InGame.Home -> goHome()
            InGame.Note -> gameKey?.let { key ->
                // Lumen's own keyboard (made for the pad), which goes back to the game when you're done.
                startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT).putExtra(MainActivity.EXTRA_NOTE_FOR, key))
                finish()
            }
            InGame.Controls -> showControls = !showControls
            InGame.Finished -> gameKey?.let { key ->
                val prefs = Prefs(this)
                isFinished = key !in prefs.finished()
                prefs.setFinishedOne(key, isFinished)
                note = if (isFinished) "Well played! It's on your Finished shelf in the Library." else "Taken off your Finished shelf."
            }
        }
    }

    private fun goHome() {
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT).addCategory(Intent.CATEGORY_HOME))
        finish()
    }
}
