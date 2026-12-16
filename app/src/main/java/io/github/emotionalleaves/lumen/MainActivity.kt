package io.github.emotionalleaves.lumen

import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.SoundPool
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.SystemClock
import android.provider.Settings as AndroidSettings
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import io.github.emotionalleaves.lumen.data.AppEntry
import io.github.emotionalleaves.lumen.data.AppRepository
import io.github.emotionalleaves.lumen.data.Cleanup
import io.github.emotionalleaves.lumen.data.CleanupItem
import io.github.emotionalleaves.lumen.data.EsDe
import io.github.emotionalleaves.lumen.data.TintPicker
import io.github.emotionalleaves.lumen.games.ArtKind
import io.github.emotionalleaves.lumen.games.Game
import io.github.emotionalleaves.lumen.games.GameLauncher
import io.github.emotionalleaves.lumen.games.GameLibrary
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import io.github.emotionalleaves.lumen.data.PerfMode
import io.github.emotionalleaves.lumen.data.Prefs
import io.github.emotionalleaves.lumen.data.Settings
import io.github.emotionalleaves.lumen.input.Pad
import io.github.emotionalleaves.lumen.input.PadMapper
import io.github.emotionalleaves.lumen.input.StickState
import io.github.emotionalleaves.lumen.root.Root
import io.github.emotionalleaves.lumen.ui.Effects
import io.github.emotionalleaves.lumen.ui.LumenApp
import io.github.emotionalleaves.lumen.ui.Nav
import io.github.emotionalleaves.lumen.ui.PowerAction
import io.github.emotionalleaves.lumen.ui.Screen
import io.github.emotionalleaves.lumen.ui.Sfx
import io.github.emotionalleaves.lumen.update.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity(), Effects {
    private lateinit var prefs: Prefs
    private lateinit var repo: AppRepository
    internal lateinit var nav: Nav
    private lateinit var updater: Updater
    private var sounds: SoundPool? = null
    private val soundIds = HashMap<Sfx, Int>()
    private var startupSound = 0

    private val stick = StickState()
    private var repeatJob: Job? = null
    private var lastDpadKeyAt = 0L
    private var lastRepeatAt = 0L
    private var loadJob: Job? = null
    private var esJob: Job? = null
    private var watchJob: Job? = null
    private lateinit var esde: EsDe
    internal lateinit var library: GameLibrary
    private lateinit var cleanup: Cleanup
    private lateinit var system: io.github.emotionalleaves.lumen.data.SystemControls

    /** Android's folder picker, for adding a ROM folder by hand. */
    private val folderPicker = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()) { uri ->
        val path = uri?.let { treeToPath(it) }
        if (path == null) { if (uri != null) nav.toast = "Couldn't use that folder"; return@registerForActivityResult }
        prefs.addRomFolder(path)
        library.extraRoots = prefs.romFolders()
        // Earlier versions kept a separate RetroArch settings file here; it could leave RetroArch on a black screen.
        runCatching { File(Environment.getExternalStorageDirectory(), "Lumen/retroarch.cfg").delete() }
        nav.toast = "Looking in ${path.substringAfterLast('/')}…"
        rescanGames(quiet = false)
    }
    /** What was last started from Lumen, for play time and "Return to game". */
    private var session: Triple<String, Long, Intent>? = null
    private var sessionGame: Pair<Game, io.github.emotionalleaves.lumen.games.Player>? = null
    private val autoSwitched = HashSet<String>()
    private lateinit var setup: io.github.emotionalleaves.lumen.games.EmulatorSetup
    private var setupJob: Job? = null
    /** The CPU governor from before Game boost, put back when you return to Lumen. */
    @Volatile private var governorBeforeGame: String? = null
    /** Do Not Disturb state from before a game, restored when you return. */
    @Volatile private var quietBefore: String? = null
    @Volatile private var gpuBefore: String? = null
    private var scanJob: Job? = null
    private var prefetchJob: Job? = null
    private var lastScanAt = 0L
    private var installedPkgs: Set<String> = emptySet()
    private var handheldComponent: android.content.ComponentName? = null
    private val artLoading = ConcurrentHashMap.newKeySet<String>()
    private val tints = ConcurrentHashMap<String, Int>()

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            i.data?.schemeSpecificPart?.let { repo.forget(it) }
            installedPkgs = emptySet()
            library.forgetCores()
            reloadApps()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        io.github.emotionalleaves.lumen.input.ControllerStyle.entries.firstOrNull { it.name == prefs.controllerStyle }?.let { io.github.emotionalleaves.lumen.input.ButtonLabels.style = it }
        runCatching { getSystemService(android.hardware.input.InputManager::class.java).registerInputDeviceListener(padListener, null) }
        repo = AppRepository(this)
        esde = EsDe(this)
        library = GameLibrary(this)
        setup = io.github.emotionalleaves.lumen.games.EmulatorSetup(this, library)
        setup.safeMode = { pkg -> prefs.flag("safe_$pkg") }
        cleanup = Cleanup(this)
        system = io.github.emotionalleaves.lumen.data.SystemControls(this)
        nav = Nav(this)
        updater = Updater(BuildConfig.UPDATE_REPO, BuildConfig.VERSION_NAME).apply {
            localFiles = { library.storageRoots().flatMap { r -> listOf(java.io.File(r, "Download"), java.io.File(r, "Downloads"), r) }.flatMap { it.listFiles()?.toList() ?: emptyList() } }
        }

        loadSaved()
        restoreDataIfFresh()
        lifecycleScope.launch { nav.dataSavedAt = withContext(Dispatchers.IO) { runCatching { java.io.File(io.github.emotionalleaves.lumen.data.LumenData.PATH).lastModified() }.getOrDefault(0L) } }
        // The popularity table for the "Most popular" sort ships in the app (works offline).
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching { assets.open("popularity.dat").use { io.github.emotionalleaves.lumen.games.Popularity.load(it) } }
            withContext(Dispatchers.Main) {
                nav.popularityReady = io.github.emotionalleaves.lumen.games.Popularity.loaded
                if (nav.popularityReady && nav.games.isNotEmpty()) lifecycleScope.launch { refreshCoverage(nav.games.filter { !io.github.emotionalleaves.lumen.games.PcGames.isPc(it) }) }
            }
        }
        nav.platformNames = library.platforms.all.associate { it.id to it.shortName } + io.github.emotionalleaves.lumen.games.PcGames.PLATFORMS
        library.art.downloads = nav.settings.boxArt
        library.extraRoots = prefs.romFolders()
        nav.playerOptions = { g ->
            library.platforms[g.platform]?.let { GameLauncher.options(it, g.fileName, installed()) }?.map { it.id to it.name } ?: emptyList()
        }
        nav.chosenPlayer = { g -> playerFor(g, consume = false)?.let { it.id to it.name } }
        nav.gameHasOwnPlayer = { g -> g.key in prefs.gamePlayers() }

        setupSounds()
        goImmersive()
        if (!getSharedPreferences("lumen", MODE_PRIVATE).getBoolean("welcomed", false) && !isDefaultHome()) {
            getSharedPreferences("lumen", MODE_PRIVATE).edit().putBoolean("welcomed", true).apply()
            lifecycleScope.launch { delay(2600); nav.toast = "Press Start, then pick \"Make Lumen your home screen\"" }
        }
        if (savedInstanceState == null && nav.settings.intro) {
            nav.showIntro = true
            if (nav.settings.sounds) lifecycleScope.launch { delay(250); sounds?.play(startupSound, 0.8f, 0.8f, 1, 0, 1f) }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = nav.handle(Pad.Back)
        })

        ContextCompat.registerReceiver(
            this, packageReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED); addAction(Intent.ACTION_PACKAGE_REMOVED)
                addAction(Intent.ACTION_PACKAGE_CHANGED); addDataScheme("package")
            },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        setContent { LumenApp(nav) }
        reloadApps()
        startRootServices()
        findHandheldSettings()
        maybeShowWhatsNew()
        // Debug builds (the emulator test) carry no real version, so they don't look for updates.
        if (BuildConfig.AUTO_UPDATE && !BuildConfig.DEBUG) startUpdateChecks()
    }

    override fun onDestroy() {
        runCatching { getSystemService(android.hardware.input.InputManager::class.java).unregisterInputDeviceListener(padListener) }
        runCatching { music?.release() }; music = null
        runCatching { unregisterReceiver(packageReceiver) }
        sounds?.release()
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Pressing Home (or the return-home combo) while Lumen is up goes back to the start of the row.
        if (intent.hasCategory(Intent.CATEGORY_HOME)) nav.goHome()
        noteFromGame(intent)
    }

    /** From the in-game menu's "Write a note": open the note keyboard for that game; Done goes back to the game. */
    private fun noteFromGame(intent: Intent?) {
        val key = intent?.getStringExtra(EXTRA_NOTE_FOR) ?: return
        intent.removeExtra(EXTRA_NOTE_FOR)
        // A game ES-DE or a folder outside the Library started is still known by what the in-game menu saw.
        val path = key.removePrefix("game:")
        val fallback = io.github.emotionalleaves.lumen.games.Game(path, NowPlaying.platform(this) ?: "", NowPlaying.title(this) ?: path.substringAfterLast('/'), null, path.substringAfterLast('/'), 0L)
        if (!nav.writeNoteFor(key, thenResume = true, fallback = fallback)) nav.toast = "Couldn't find that game"
    }

    // ---- Home music: soft and looping while Lumen is in front, quiet whenever anything else is ----
    private var music: android.media.MediaPlayer? = null
    private var musicFade: kotlinx.coroutines.Job? = null
    private var musicLevel = 0f
    private val musicMax = 0.22f

    private fun musicWanted() = nav.settings.homeMusic && nav.launching == null && nav.screen != Screen.ControllerTest

    private fun fadeMusic(to: Float, ms: Long) {
        musicFade?.cancel()
        musicFade = lifecycleScope.launch {
            val p = music ?: runCatching { android.media.MediaPlayer.create(this@MainActivity, R.raw.home_music)?.apply { isLooping = true; setVolume(0f, 0f) } }.getOrNull()?.also { music = it } ?: return@launch
            if (to > 0f && !p.isPlaying) runCatching { p.start() }
            val from = musicLevel; val steps = 20
            for (i in 1..steps) { musicLevel = from + (to - from) * i / steps; runCatching { p.setVolume(musicLevel, musicLevel) }; delay(ms / steps) }
            if (to == 0f) runCatching { p.pause() }
        }
    }

    /** Puts what Lumen keeps (settings, play time, favorites, notes, lists…) into the screens' state. */
    private fun loadSaved() {
        nav.settings = prefs.settings()
        io.github.emotionalleaves.lumen.input.ControllerStyle.entries.firstOrNull { it.name == prefs.controllerStyle }?.let { io.github.emotionalleaves.lumen.input.ButtonLabels.style = it }
        nav.lastUsed = prefs.lastUsed()
        nav.pinned = prefs.pinned()
        nav.unpinned = prefs.unpinned()
        nav.hidden = prefs.hidden()
        nav.perfModes = prefs.perfModes()
        nav.playTime = prefs.playTime()
        nav.playLog = prefs.playLog(); nav.playDays = prefs.playDays(); nav.playMonths = prefs.playMonths()
        nav.favorites = prefs.favorites()
        nav.notes = prefs.notes()
        nav.names = prefs.names()
        nav.lists = prefs.lists()
        nav.sleepAt = getSharedPreferences("lumen", MODE_PRIVATE).getLong("sleep_at", 0L).takeIf { it > System.currentTimeMillis() }
        nav.finished = prefs.finished()
        nav.finishedAt = prefs.finishedAt()
        nav.discChoice = prefs.discChoice()
        nav.versionChoice = prefs.versionChoice()
        nav.sortMode = io.github.emotionalleaves.lumen.ui.SortMode.entries.firstOrNull { it.name == prefs.sortMode } ?: io.github.emotionalleaves.lumen.ui.SortMode.Name
        nav.androidTheme = prefs.androidTheme
    }

    /**
     * On a fresh install (nothing played, no favorites), brings back the copy of Lumen's data on shared storage
     * (see LumenData), so a reinstall loses nothing. Root reads it when Lumen can't yet see shared storage.
     */
    private fun restoreDataIfFresh() {
        if (prefs.flag("data_checked") || io.github.emotionalleaves.lumen.data.LumenData.hasHistory(prefs.all())) { prefs.setFlag("data_checked"); return }
        lifecycleScope.launch {
            val text = withContext(Dispatchers.IO) { readDataFile() }
            prefs.setFlag("data_checked")
            if (text != null && importData(text)) nav.toast = "Welcome back: your play time, favorites, notes and lists are restored"
        }
    }

    private fun readDataFile(): String? {
        val path = io.github.emotionalleaves.lumen.data.LumenData.PATH
        return runCatching { java.io.File(path).takeIf { it.isFile }?.readText() }.getOrNull()
            ?: if (Root.available()) Root.run("cat '$path' 2>/dev/null", 20).out.takeIf { it.trimStart().startsWith("{") } else null
    }

    /** Replaces Lumen's data with the file's and reloads it. False if the file isn't usable. */
    private fun importData(text: String): Boolean {
        val values = io.github.emotionalleaves.lumen.data.LumenData.import(text) ?: return false
        if (!io.github.emotionalleaves.lumen.data.LumenData.hasHistory(values)) return false
        prefs.replaceAll(values)
        loadSaved()
        nav.clampFocus()
        return true
    }

    /**
     * Writes the copy of Lumen's data to shared storage. Never on a fresh install (it would overwrite
     * the very file a reinstall restores from).
     */
    private fun writeDataFile(): Boolean {
        val all = prefs.all()
        if (!io.github.emotionalleaves.lumen.data.LumenData.hasHistory(all)) return false
        val text = io.github.emotionalleaves.lumen.data.LumenData.export(all, System.currentTimeMillis())
        val f = java.io.File(io.github.emotionalleaves.lumen.data.LumenData.PATH)
        val ok = runCatching { f.parentFile?.mkdirs(); java.io.File(f.path + ".tmp").apply { writeText(text) }.renameTo(f) }.getOrDefault(false)
        if (!ok && Root.available()) {
            val tmp = java.io.File(cacheDir, "lumen-data.json").apply { writeText(text) }
            Root.run("mkdir -p '${f.parent}' && cp '${tmp.path}' '${f.path}' && chmod 666 '${f.path}'", 20)
        }
        val now = System.currentTimeMillis()
        runOnUiThread { nav.dataSavedAt = now }
        return true
    }

    override fun saveLumenData() {
        lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { writeDataFile() }.getOrDefault(false) }
            nav.toast = if (ok) "Saved to Lumen/lumen-data.json" else "Nothing to save yet: play something first"
        }
    }

    private fun updateMusic() = fadeMusic(if (musicWanted()) musicMax else 0f, if (musicWanted()) 2500 else 400)

    override fun onPause() {
        super.onPause()
        lifecycleScope.launch(Dispatchers.IO) { runCatching { writeDataFile() } }
        fadeMusic(0f, 250)
        watchForeground()
    }

    /**
     * While a game or emulator is in front (often opened by ES-DE, not by Lumen), apply that app's own
     * performance mode. Only runs with root, only while Lumen is in the background, every few seconds.
     */
    private fun watchForeground() {
        watchJob?.cancel()
        if (!nav.rootAvailable || nav.perfModes.isEmpty()) return
        watchJob = lifecycleScope.launch(Dispatchers.IO) {
            var applied: String? = null
            while (isActive) {
                delay(3000)
                val pkg = Root.foregroundPackage() ?: continue
                if (pkg == packageName) break
                if (pkg == applied) continue
                applied = pkg
                val mode = nav.perfModes.entries.firstOrNull { it.key.startsWith("$pkg/") }?.value
                    ?: nav.settings.homePerf.takeIf { it != PerfMode.Default }
                if (mode != null && mode != PerfMode.Default) Root.applyPerf(mode)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Coming back (from a game, or the screen turning on) counts as activity: never wake up dimmed.
        nav.lastInput = System.currentTimeMillis(); nav.dimmed = false
        prefs.finished().let { if (it != nav.finished) { nav.finished = it; nav.finishedAt = prefs.finishedAt(); nav.checkMilestones() } } // the in-game menu can mark games finished
        loadCaptures() // new screenshots from the game you just left, for its menu's "Screenshots and clips"
        detectControllerStyle()
        watchJob?.cancel()
        goImmersive()
        nav.settleAfterLaunch()
        refreshEsDe()
        nav.isDefaultHome = isDefaultHome()
        // The game you're coming back from may have a new save ("Save and close", a quick save): look again,
        // so its Continue card is right there.
        session?.first?.let { key -> nav.games.firstOrNull { it.key == key } }?.let { if (nav.rootAvailable) findSaveState(it) }
        endSession()
        nav.launching = null
        gpuBefore?.let { g -> gpuBefore = null; lifecycleScope.launch(Dispatchers.IO) { Root.restoreGpu(g) } }
        quietBefore?.let { q -> quietBefore = null; lifecycleScope.launch(Dispatchers.IO) { Root.quietOff(q) } }
        governorBeforeGame?.let { g ->
            governorBeforeGame = null
            lifecycleScope.launch(Dispatchers.IO) { Root.run("for f in /sys/devices/system/cpu/cpufreq/policy*/scaling_governor; do echo $g > \"\$f\"; done; true") }
        }
        refreshSystemState()
        updateMusic()
        val access = library.hasFileAccess()
        if (access != nav.fileAccess || System.currentTimeMillis() - lastScanAt > 3 * 60_000) { nav.fileAccess = access; rescanGames(quiet = true) }
        else refreshPcGames()
        val perf = nav.settings.homePerf
        lifecycleScope.launch(Dispatchers.IO) {
            if (Root.available()) {
                if (perf != PerfMode.Default) Root.applyPerf(perf)
                val g = Root.currentGovernor()
                withContext(Dispatchers.Main) { nav.governor = g }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) goImmersive()
    }

    private fun isDefaultHome(): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val r = packageManager.resolveActivity(home, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)
        return r?.activityInfo?.packageName == packageName
    }

    private fun goImmersive() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private fun reloadApps() {
        loadJob?.cancel()
        loadJob = lifecycleScope.launch {
            val apps = withContext(Dispatchers.IO) { runCatching { repo.load() }.getOrDefault(emptyList()) }
            nav.apps = apps
            nav.clampFocus()
        }
    }

    private fun startRootServices() {
        lifecycleScope.launch(Dispatchers.IO) {
            val ok = Root.available()
            val s = nav.settings
            if (ok) {
                // Set-up that would otherwise need trips into Android settings, done once quietly with root.
                if (!library.hasFileAccess()) Root.grantAllFiles(packageName)
                if (!cleanup.hasUsageAccess()) Root.grantUsageAccess(packageName)
                if (!prefs.autoHomeDone) {
                    prefs.autoHomeDone = true
                    if (!isDefaultHome() && Root.setHome("$packageName/.MainActivity").ok) {
                        withContext(Dispatchers.Main) { nav.isDefaultHome = true; nav.toast = "Lumen is now your home screen" }
                    }
                }
                if (prefs.androidTheme) system.setAndroidTheme(true)
                if (s.snappy) Root.setAnimationScale(0.5f)
                if (s.chargeLimit > 0 && !Root.batteryCareRunning()) {
                    val how = Root.startBatteryCare(this@MainActivity, s.chargeLimit)
                    withContext(Dispatchers.Main) { nav.batteryCare = how }
                } else if (s.chargeLimit > 0) withContext(Dispatchers.Main) { nav.batteryCare = Root.run("cat ${Root.BATTERY_STATE}").out.trim().ifEmpty { null } }
                // Restarted on every start so an older watcher (from before an update) is replaced by the current one.
                if (s.combo != io.github.emotionalleaves.lumen.data.Combo.Off || s.captureButton || s.gameMenu) Root.startCombo(this@MainActivity, s.combo, s.captureButton, s.gameMenu)
                if (s.hideBarsEverywhere && Root.globalImmersiveSupported) Root.setImmersiveEverywhere(true)
            }
            val g = if (ok) Root.currentGovernor() else null
            withContext(Dispatchers.Main) {
                nav.rootAvailable = ok; nav.governor = g
                nav.fileAccess = library.hasFileAccess()
                nav.usageAccess = cleanup.hasUsageAccess()
            }
            rescanGames(quiet = true)
        }
    }

    // ---- Sessions: play time and "Return to game" ---------------------------------------------------

    private fun startSession(key: String, title: String, intent: Intent) {
        session = Triple(key, System.currentTimeMillis(), intent)
        nav.nowPlaying = title
        nav.nowPlayingRetroArch = (intent.component?.packageName ?: intent.`package`).orEmpty().startsWith("com.retroarch")
    }

    /** Back in Lumen: count the time since the launch as play time (up to 12 hours, at least a minute). */
    /** Records a finished session's play time; after a good long one, sometimes suggests leaving a note. */
    private fun afterPlay(key: String, ms: Long) {
        if (ms !in 60_000..12 * 3600_000L) return
        prefs.addPlayTime(key, ms); nav.playTime = prefs.playTime(); nav.playLog = prefs.playLog(); nav.playDays = prefs.playDays(); nav.playMonths = prefs.playMonths()
        val before = nav.toast
        nav.checkMilestones()
        if (nav.toast != before) return // a milestone just reached says more than the note tip
        val game = nav.games.firstOrNull { it.key == key } ?: return
        val shown = prefs.noteTipsShown()
        if (io.github.emotionalleaves.lumen.ui.noteTip(ms, game.key in nav.notes, shown)) {
            prefs.setNoteTipsShown(shown + 1)
            nav.toast = "Played ${io.github.emotionalleaves.lumen.ui.hours(ms)} of ${game.title}. Tip: ${io.github.emotionalleaves.lumen.ui.xGlyph()} on it, then Write a note, to remember where you stopped."
        }
    }

    private fun endSession() {
        val (key, at, _) = session ?: return
        val ms = System.currentTimeMillis() - at
        val sg = sessionGame
        sessionGame = null
        if (sg != null && ms < 6000) {
            // Back within seconds of pressing Play: the emulator didn't manage to start the game.
            val (game, player) = sg
            // A standalone app that couldn't open it: switch this system to RetroArch and try again, once.
            val ra = library.platforms[game.platform]?.let { p ->
                GameLauncher.options(p, game.fileName, installed()).firstOrNull { it.isRetroArch }
            }
            if (!player.isRetroArch && ra != null && game.platform !in autoSwitched) {
                autoSwitched += game.platform
                prefs.setPlayer(game.platform, ra.id)
                nav.toast = "${player.name} couldn't open it. Switched ${nav.systemName(game)} to RetroArch."
                lifecycleScope.launch { delay(900); launchGame(game) }
                return
            }
            if (player.isRetroArch && nav.rootAvailable) {
                // Leaving a game quickly on purpose isn't a failure: only a real crash starts the retries.
                lifecycleScope.launch {
                    val crash = withContext(Dispatchers.IO) { setup.recentCrash(player.pkg) }
                    if (crash != null) tryNext(game, player, crash)
                }
                afterPlay(key, ms)
                session = session?.copy(second = System.currentTimeMillis())
                return
            }
            val hint = when {
                player.isRetroArch && !nav.rootAvailable -> "RetroArch may be missing what ${nav.systemName(game)} needs, and Lumen needs root to add it."
                player.isRetroArch -> "Some systems also need BIOS files in RetroArch's system folder (PlayStation, Sega CD, PC Engine CD)."
                else -> "${player.name} may need its first-run setup (BIOS files or permissions). Open it once from the Library, then try again."
            }
            nav.lastLaunch = nav.lastLaunch + "  ·  closed after ${ms / 1000}s"
            lifecycleScope.launch {
                val err = withContext(Dispatchers.IO) { captureLaunchLog(game, player) }
                nav.launchFailed(game, player.name, if (err != null) "$hint\n\nWhat it said: $err" else hint)
            }
        }
        afterPlay(key, ms)
        session = session?.copy(second = System.currentTimeMillis())
    }

    override fun loadCaptures() {
        lifecycleScope.launch {
            nav.captures = withContext(Dispatchers.IO) {
                File(Root.CAPTURES).listFiles()?.filter { it.isFile && (it.extension.equals("png", true) || it.extension.equals("mp4", true)) && it.length() > 0 }?.sortedByDescending { it.lastModified() }?.map { it.absolutePath } ?: emptyList()
            }
        }
    }

    override fun playClip(path: String) {
        val uri = runCatching { FileProvider.getUriForFile(this, "$packageName.files", File(path)) }.getOrNull() ?: return
        open(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "video/mp4").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }

    override fun deleteCapture(path: String) { lifecycleScope.launch(Dispatchers.IO) { runCatching { File(path).delete() } } }

    private val captureLoading = ConcurrentHashMap.newKeySet<String>()

    override fun capture(path: String): ImageBitmap? {
        nav.captureThumbs[path]?.let { return it }
        if (captureLoading.add(path)) lifecycleScope.launch(Dispatchers.IO) {
            val bmp = runCatching {
                if (path.endsWith(".mp4", true)) {
                    val r = android.media.MediaMetadataRetriever()
                    try { r.setDataSource(path); r.getFrameAtTime(1_000_000)?.asImageBitmap() } finally { r.release() }
                } else {
                    val o = android.graphics.BitmapFactory.Options().apply { inSampleSize = 2 }
                    android.graphics.BitmapFactory.decodeFile(path, o)?.asImageBitmap()
                        // Screenshots taken with root can be unreadable to Lumen itself: read a copy made with root.
                        ?: if (Root.available()) {
                            val copy = File(cacheDir, "capture-view.png")
                            Root.run("cp '${path.replace("'", "")}' '${copy.absolutePath}' && chmod 644 '${copy.absolutePath}'", 15)
                            android.graphics.BitmapFactory.decodeFile(copy.absolutePath, o)?.asImageBitmap().also { copy.delete() }
                        } else null
                }
            }.getOrNull()
            withContext(Dispatchers.Main) {
                if (bmp != null) nav.captureThumbs[path] = bmp
                else captureLoading.remove(path) // maybe still being written: try again next time it's asked for
            }
        }
        return null
    }

    override fun favoritesChanged(keys: Set<String>) = prefs.setFavorites(keys)
    override fun notesChanged(notes: Map<String, String>) = prefs.setNotes(notes)
    override fun namesChanged(names: Map<String, String>) = prefs.setNames(names)
    override fun listsChanged(lists: Map<String, Set<String>>) = prefs.setLists(lists)
    override fun forgetRecent(key: String) = prefs.forgetUsed(key)
    override fun finishedChanged(keys: Set<String>) = prefs.setFinished(keys)
    override fun finishedAtChanged(at: Map<String, Long>) = prefs.setFinishedAt(at)
    override fun discChoiceChanged(choice: Map<String, Int>) = prefs.setDiscChoice(choice)
    override fun versionChoiceChanged(choice: Map<String, Int>) = prefs.setVersionChoice(choice)
    override fun sortChanged(mode: io.github.emotionalleaves.lumen.ui.SortMode) { prefs.sortMode = mode.name }

    /**
     * Back from GameNative (signed in, installed or removed a game): re-read its library, which is quick,
     * and swap Lumen's Steam/Epic/GOG entries without rescanning every ROM folder.
     */
    @Volatile private var pcRefreshedAt = 0L

    private fun refreshPcGames() {
        if ("app.gamenative" !in installed() || !nav.rootAvailable) return
        if (System.currentTimeMillis() - pcRefreshedAt < 30_000) return
        pcRefreshedAt = System.currentTimeMillis()
        lifecycleScope.launch {
            val pc = withContext(Dispatchers.IO) { runCatching { io.github.emotionalleaves.lumen.games.PcGames.read(this@MainActivity) }.getOrNull() } ?: return@launch
            val others = nav.games.filter { !io.github.emotionalleaves.lumen.games.PcGames.isPc(it) }
            val old = nav.games.filter { io.github.emotionalleaves.lumen.games.PcGames.isPc(it) }
            if (old.map { it.path to it.region } != pc.map { it.path to it.region }) {
                val newlyInstalled = pc.count { g -> g.region == null && old.any { it.path == g.path && it.region != null } }
                nav.games = (others + pc).sortedBy { it.title.lowercase() }
                if (newlyInstalled > 0) nav.toast = "$newlyInstalled PC game${if (newlyInstalled == 1) "" else "s"} ready to play"
                prefetchArt(nav.games)
            }
        }
    }

    /** Steam/Epic/GOG games run in GameNative: Lumen hands it the game (GameNative downloads it first if needed). */
    private fun launchPcGame(game: Game) {
        prefs.markUsed(game.key)
        nav.lastUsed = nav.lastUsed + (game.key to System.currentTimeMillis())
        if ("app.gamenative" !in installed()) { openSteam(); return }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(game.path)).setPackage("app.gamenative").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        nav.launchNote = if (game.region != null) "GameNative will download it first" else "Starting in GameNative"
        nav.launchTip = null
        nav.launching = game
        fadeMusic(0f, 350)
        lifecycleScope.launch {
            delay(420)
            try {
                startActivity(intent)
                startSession(game.key, game.title, intent)
                // The in-game menu and "Close game" act on GameNative now, not on an earlier game's emulator.
                NowPlaying.set(this@MainActivity, game.title, "app.gamenative", false)
                nav.lastLaunch = "${game.title} → GameNative" + if (game.region != null) " (not installed yet: GameNative will download it)" else ""
            } catch (e: Exception) { nav.toast = "GameNative couldn't open ${game.title}" }
            delay(1500); nav.launching = null
        }
    }

    override fun openSteam() {
        if ("app.gamenative" in installed()) {
            packageManager.getLaunchIntentForPackage("app.gamenative")?.let { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            nav.toast = "Sign in to Steam (or Epic, GOG) in GameNative. Your games then show up in Lumen."
            return
        }
        if (setupJob?.isActive == true) { nav.toast = nav.setupStatus ?: "Already working"; return }
        setupJob = lifecycleScope.launch {
            if (!withContext(Dispatchers.IO) { Root.available() }) {
                nav.toast = "Opening GameNative's download page"
                open(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/utkarshdalal/GameNative/releases/latest")))
                return@launch
            }
            nav.toast = "Getting GameNative (plays your Steam, Epic and GOG games)…"
            val ok = withContext(Dispatchers.IO) {
                io.github.emotionalleaves.lumen.games.PcGames.install(this@MainActivity) { p -> lifecycleScope.launch(Dispatchers.Main) { nav.toast = "Getting GameNative… $p%" } }
            }
            installedPkgs = emptySet()
            if (ok) {
                nav.toast = "GameNative is installed. Sign in to Steam there; your games then show up in Lumen."
                delay(1500)
                packageManager.getLaunchIntentForPackage("app.gamenative")?.let { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            } else nav.toast = "Couldn't get GameNative. Check the internet connection and try again."
        }
    }

    override fun openCloud(pkg: String) {
        packageManager.getLaunchIntentForPackage(pkg)?.let { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return }
        // Not installed: they come from the Play Store.
        nav.toast = "Opening the Play Store to install it"
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        catch (e: Exception) { open(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg"))) }
    }

    override fun reinstallEmulators() {
        if (setupJob?.isActive == true) { nav.toast = nav.setupStatus ?: "Already working"; return }
        val found = nav.games
        setupJob = lifecycleScope.launch {
            nav.setupStatus = "Getting ready…"
            val summary = withContext(Dispatchers.IO) {
                setup.reinstallAll(found, prefs.players(), romDirs()) { st -> lifecycleScope.launch(Dispatchers.Main) { nav.setupStatus = st; nav.toast = st } }
            }
            // Fresh installs: forget what Lumen knew about the old ones, safe settings included.
            listOf("com.retroarch.aarch64", "com.retroarch", "com.retroarch.ra32").forEach { prefs.clearWarmedUp(it); prefs.clearFlag("safe_$it") }
            installedPkgs = emptySet()
            library.forgetCores()
            nav.setupStatus = null
            nav.toast = summary
            prefs.lastReport = "Reinstall: $summary"
        }
    }

    override fun loadFileStats() {
        lifecycleScope.launch {
            val games = nav.games.filter { !io.github.emotionalleaves.lumen.games.PcGames.isPc(it) }
            val stats = withContext(Dispatchers.IO) { io.github.emotionalleaves.lumen.games.GameFiles.stats(games) { id -> nav.platformNames[id] ?: library.platforms[id]?.name ?: id } }
            nav.fileStats = stats
            nav.looseGames = library.loose.size
            nav.skippedFiles = library.skippedFiles
            nav.unknownFolders = library.unknownFolders
            // "12 of the 50 best-known": worked out after the sizes, since it reads the big picture list.
            refreshCoverage(games)
        }
    }

    override fun findMissing(platform: String, name: String) {
        lifecycleScope.launch {
            val list = withContext(Dispatchers.IO) {
                val system = library.platforms[platform]?.libretro ?: return@withContext null
                val names = library.art.knownGames(system) ?: return@withContext null
                io.github.emotionalleaves.lumen.games.MissingGames.find(names, nav.games.filter { it.platform == platform }) { k ->
                    io.github.emotionalleaves.lumen.games.Popularity.scoreFor(platform, k)
                }
            }
            if (list == null) nav.toast = "Lumen doesn't have a game list for $name yet"
            else nav.overlay = io.github.emotionalleaves.lumen.ui.Overlay.Missing(name, list)
        }
    }

    private var coverageFor: Set<String>? = null

    /** Each system's "N of the 50 best-known" count; only redone when the game list has changed. */
    private suspend fun refreshCoverage(games: List<io.github.emotionalleaves.lumen.games.Game>) {
        val keys = games.map { it.key }.toSet()
        if (keys == coverageFor && nav.coverage.isNotEmpty()) return
        nav.coverage = withContext(Dispatchers.IO) {
            val systems = games.map { it.platform }.distinct().mapNotNull { p -> library.platforms[p]?.libretro?.let { p to it } }
            val names = library.art.knownGames(systems.map { it.second }.toSet())
            systems.mapNotNull { (p, sys) ->
                val list = names[sys] ?: return@mapNotNull null
                io.github.emotionalleaves.lumen.games.MissingGames.coverage(list, games.filter { it.platform == p }) { k -> io.github.emotionalleaves.lumen.games.Popularity.scoreFor(p, k) }?.let { p to it }
            }.toMap()
        }
        coverageFor = keys
    }

    override fun sortLooseGames() {
        lifecycleScope.launch {
            val moved = withContext(Dispatchers.IO) {
                val gf = io.github.emotionalleaves.lumen.games.GameFiles
                val root = gf.pickRoot(library.folders, Environment.getExternalStorageDirectory())
                gf.apply(gf.planMoves(library.loose, library.folders, root))
            }
            nav.filesBusy = false
            nav.toast = if (moved > 0) "Moved $moved game${if (moved == 1) "" else "s"} into system folders" else "Couldn't move those games"
            rescanGames(quiet = true)
            delay(2500); loadFileStats()
        }
    }

    override fun deleteGame(game: Game) {
        lifecycleScope.launch(Dispatchers.IO) { io.github.emotionalleaves.lumen.games.GameFiles.delete(game) }
    }

    override fun loadBackups() {
        lifecycleScope.launch { nav.backups = withContext(Dispatchers.IO) { io.github.emotionalleaves.lumen.data.Backups.list() } }
    }

    private fun romDirs() = library.folders.map { it.dir.absolutePath }.filter { it.startsWith("/storage/emulated/0/") }.distinct()

    override fun backupNow() {
        lifecycleScope.launch {
            val (b, msg) = withContext(Dispatchers.IO) { runCatching { writeDataFile() }; io.github.emotionalleaves.lumen.data.Backups.backUp(romDirs()) }
            nav.backupBusy = false
            nav.toast = if (b != null) "Backed up (${io.github.emotionalleaves.lumen.ui.bytes(b.bytes)})" else msg
            if (b != null) prefs.lastBackup = System.currentTimeMillis()
            loadBackups()
        }
    }

    override fun restoreBackup(path: String) {
        lifecycleScope.launch {
            val fresh = !io.github.emotionalleaves.lumen.data.LumenData.hasHistory(prefs.all())
            val ok = withContext(Dispatchers.IO) { io.github.emotionalleaves.lumen.data.Backups.restore(path) }
            nav.backupBusy = false
            // Lumen's own data comes back too, but only onto a fresh install: an old backup shouldn't undo today's play time.
            val data = ok && fresh && withContext(Dispatchers.IO) { readDataFile() }?.let { importData(it) } == true
            nav.toast = if (!ok) "Couldn't restore that backup" else if (data) "Saves, play time, notes and lists restored" else "Saves restored"
        }
    }

    override fun deleteBackup(path: String) { lifecycleScope.launch(Dispatchers.IO) { io.github.emotionalleaves.lumen.data.Backups.delete(path) } }

    /** With root, put every core Lumen carries into each installed RetroArch (once per Lumen version, offline). */
    private fun installBundledCores() {
        if (library.bundledCores.isEmpty()) return
        lifecycleScope.launch(Dispatchers.IO) {
            if (!Root.available()) return@launch
            val installedPkgs = installed()
            for (pkg in listOf("com.retroarch.aarch64", "com.retroarch").filter { it in installedPkgs }) {
                val marker = "cores_${pkg}_${BuildConfig.VERSION_CODE}"
                if (prefs.flag(marker)) continue
                val have = library.cores(pkg).orEmpty()
                library.bundledCores.filter { "${it}_libretro_android.so" !in have }.forEach { library.installCore(pkg, it) }
                Root.run(prepareScript(pkg), 30)
                prefs.setFlag(marker)
            }
        }
    }

    /** The root script that lets an emulator read games (also run by CI on the test device). */
    private fun prepareScript(pkg: String): String =
        "set -- '$pkg'\n" + runCatching { assets.open("prepare-emulator.sh").bufferedReader().readText() }.getOrDefault("")

    /** Once a day (with root), back up saves quietly in the background. */
    private fun maybeAutoBackup() {
        if (!nav.settings.autoBackup || System.currentTimeMillis() - prefs.lastBackup < 24 * 3600_000L) return
        lifecycleScope.launch(Dispatchers.IO) {
            delay(20_000) // after start-up has settled
            if (!Root.available()) return@launch
            runCatching { writeDataFile() }
            val (b, _) = io.github.emotionalleaves.lumen.data.Backups.backUp(romDirs())
            if (b != null) prefs.lastBackup = System.currentTimeMillis()
        }
    }

    override fun loadBios() {
        lifecycleScope.launch {
            nav.bios = withContext(Dispatchers.IO) {
                setup.writeConfig() // makes sure Lumen's RetroArch settings point at the BIOS folder
                io.github.emotionalleaves.lumen.games.Bios.check(io.github.emotionalleaves.lumen.games.Bios.forSystems(nav.games.map { it.platform }.toSet()))
            }
        }
    }

    override fun findBios() {
        lifecycleScope.launch {
            val added = withContext(Dispatchers.IO) {
                val missing = nav.bios.filter { it.found == null }.map { it.req }
                io.github.emotionalleaves.lumen.games.Bios.findAndInstall(missing, library.storageRoots(), nav.rootAvailable)
            }
            nav.biosBusy = false
            nav.toast = if (added > 0) "Put $added BIOS file${if (added == 1) "" else "s"} in place" else "No missing BIOS files found on this device"
            loadBios()
        }
    }

    private var monitorJob: Job? = null

    override fun startMonitor() {
        monitorJob?.cancel()
        monitorJob = lifecycleScope.launch {
            while (isActive) {
                val v = withContext(Dispatchers.IO) { io.github.emotionalleaves.lumen.data.Monitor.read(nav.rootAvailable) }
                nav.vitals = (nav.vitals + v).takeLast(60)
                if (nav.screen != io.github.emotionalleaves.lumen.ui.Screen.Monitor) break
                delay(1000)
            }
        }
    }

    override fun stopMonitor() { monitorJob?.cancel() }

    override fun whatsNew(all: Boolean): List<Pair<String, String>> {
        val text = runCatching { assets.open("CHANGELOG.md").bufferedReader().readText() }.getOrDefault("")
        return Updater.whatsNew(text, if (all) "" else prefs.lastSeenVersion, BuildConfig.VERSION_NAME, if (all) 40 else 10)
    }

    /** After an update (not a fresh install), show what changed, once. */
    private fun maybeShowWhatsNew() {
        val seen = prefs.lastSeenVersion
        prefs.lastSeenVersion = BuildConfig.VERSION_NAME
        if (seen.isNotBlank() && seen != BuildConfig.VERSION_NAME) lifecycleScope.launch { delay(2500); nav.showWhatsNew(whatsNew(all = false)) }
    }

    private var launchDescription = ""

    private fun describe(spec: io.github.emotionalleaves.lumen.games.StartSpec) = buildString {
        append(spec.component?.let { "${it.first}/${it.second}" } ?: "?")
        spec.action?.let { append("\naction $it") }
        spec.data?.let { append("\ndata $it") }
        spec.extras.forEach { e -> append("\n${e.key} = ${(e as? io.github.emotionalleaves.lumen.games.StartSpec.Str)?.value ?: e}") }
    }

    /**
     * After a launch that failed: reads the system log (root) for the emulator's own error, keeps the most
     * telling line for the person, and saves the whole report to Lumen/last-launch.txt for troubleshooting.
     */
    /**
     * 12 seconds into a RetroArch game, read what RetroArch itself logged (root). Always saved to
     * Lumen/last-launch.txt and Settings → Last launch; if RetroArch reported an error, come back and say so
     * instead of leaving a black screen.
     */
    private fun watchRetroArch(game: Game, player: io.github.emotionalleaves.lumen.games.Player) {
        if (!nav.rootAvailable) return
        val started = session?.second
        lifecycleScope.launch {
            delay(10_000)
            if (session?.second != started) return@launch
            val log = withContext(Dispatchers.IO) {
                Root.run("logcat -d -v brief -s RetroArch:* libretro:* AndroidRuntime:E DEBUG:* libc:F 2>/dev/null | tail -120", 15).out
            }
            val pid = withContext(Dispatchers.IO) { Root.run("pidof ${player.pkg}").out.trim() }
            val crash = withContext(Dispatchers.IO) { setup.recentCrash(player.pkg) }
            var verdict = io.github.emotionalleaves.lumen.games.LaunchCheck.read(log, pid, player.pkg)
            if (crash != null) verdict = verdict.copy(failed = true, summary = crash)
            else if (pid.isBlank() && !verdict.failed) verdict = verdict.copy(failed = true, summary = "RetroArch closed by itself")
            saveLaunchReport(game, player, log, verdict.summary)
            nav.lastLaunch = "${game.title} → ${player.name}  ·  ${verdict.summary}"
            if (verdict.failed && session?.second == started) {
                withContext(Dispatchers.IO) { Root.forceStop(player.pkg) }
                session = null; sessionGame = null
                startActivity(Intent(this@MainActivity, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
                delay(400)
                tryNext(game, player, verdict.summary)
            } else if (!verdict.failed) attempts.remove(game.key)?.let { a ->
                // It runs: keep this emulator, core and settings for the system.
                prefs.setGamePlayer(game.key, player.id)
                if (game.platform !in prefs.players()) prefs.setPlayer(game.platform, player.id)
                prefs.lastReport = "Found a working setup after ${a.tried.size} tries:\n${a.log}✓ ${player.name}${if (prefs.flag("safe_${player.pkg}")) " (safe settings)" else ""}\n\n" + prefs.lastReport
                nav.toast = "Found a working setup: ${player.name}"
            }
        }
    }

    /**
     * A RetroArch start failed: try again by itself. First the same core with RetroArch's safe settings, then
     * every other core for the system (installed, built in or downloadable), until one runs or none are left.
     */
    private fun tryNext(game: Game, player: io.github.emotionalleaves.lumen.games.Player, why: String) {
        val a = attempts.getOrPut(game.key) { Attempts() }
        val safe = prefs.flag("safe_${player.pkg}")
        a.tried += player.id + if (safe) "+safe" else ""
        a.log.append("✗ ${player.name}${if (safe) " (safe settings)" else ""}: $why\n")
        lifecycleScope.launch {
            if (player.isRetroArch && !safe) {
                prefs.setFlag("safe_${player.pkg}")
                nav.toast = "RetroArch crashed. Trying again with safe settings…"
                withContext(Dispatchers.IO) { setup.writeConfig(player.pkg) }
                nextTry[game.key] = player
                delay(1200); launchGame(game); return@launch
            }
            val platform = library.platforms[game.platform]
            val triedIds = a.tried.map { it.removeSuffix("+safe") }.toSet()
            // Every other way to run it, in Lumen's usual order (best cores first). Cores that are already
            // installed or built in come first; others get downloaded when tried (a failed download just
            // counts as a failed try).
            val next = platform?.let { p ->
                val have = withContext(Dispatchers.IO) { GameLauncher.options(p, game.fileName, installed()).filter { it.isRetroArch }.map { it.pkg }.distinct().associateWith { library.cores(it).orEmpty() } }
                val candidates = GameLauncher.options(p, game.fileName, installed())
                    .filter { it.id !in triedIds }
                    .filter { o -> !o.isRetroArch || (o.pkg == "com.retroarch.aarch64" || "com.retroarch.aarch64" !in installed()) }
                fun ready(o: io.github.emotionalleaves.lumen.games.Player) = !o.isRetroArch || o.core == null ||
                    "${o.core}_libretro_android.so" in have[o.pkg].orEmpty() || (o.core in library.bundledCores && o.pkg != "com.retroarch.ra32")
                candidates.firstOrNull { ready(it) } ?: candidates.firstOrNull()
            }
            if (next != null && a.tried.size < 10) {
                nav.toast = "Trying ${next.name}…"
                nextTry[game.key] = next
                delay(1200); launchGame(game)
            } else {
                attempts.remove(game.key)
                prefs.lastReport = "Tried ${a.tried.size} setups, none ran:\n${a.log}\n" + prefs.lastReport
                nav.launchFailed(game, player.name, "Lumen tried ${a.tried.size} emulator setups and none started this game.\n\n${a.log.toString().trim().lines().takeLast(4).joinToString("\n")}")
            }
        }
    }

    private fun online(): Boolean = runCatching {
        val cm = getSystemService(android.net.ConnectivityManager::class.java)
        cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }.getOrDefault(false)

    /** On Wi-Fi with root: fetch every core for the systems you have games for, once a day, quietly. */
    private fun downloadBackupCores() {
        val systems = nav.games.map { it.platform }.toSet()
        if (systems.isEmpty()) return
        lifecycleScope.launch(Dispatchers.IO) {
            delay(30_000)
            if (!Root.available() || !online()) return@launch
            val marker = "backupcores_${java.time.LocalDate.now()}"
            if (prefs.flag(marker)) return@launch
            for (pkg in listOf("com.retroarch.aarch64", "com.retroarch").filter { it in installed() }) setup.downloadAllCores(pkg, systems)
            prefs.setFlag(marker)
        }
    }

    @Volatile internal var launchSteps = ""

    private fun saveLaunchReport(game: Game, player: io.github.emotionalleaves.lumen.games.Player, log: String, summary: String) = runCatching {
        File(Environment.getExternalStorageDirectory(), "Lumen").mkdirs()
        File(Environment.getExternalStorageDirectory(), "Lumen/last-launch.txt").writeText(
            "Lumen ${BuildConfig.VERSION_NAME}\nGame: ${game.path}\nEmulator: ${player.name} (${player.id})\nResult: $summary\n\nSteps:\n$launchSteps\nStarted:\n$launchDescription\n\nLog:\n$log\n",
        )
        prefs.lastReport = "Lumen ${BuildConfig.VERSION_NAME}  ·  ${game.title} → ${player.name}\nResult: $summary\n\nSteps:\n$launchSteps\nStarted: $launchDescription\n\n" +
            log.lines().map { it.substringAfter("): ").trim() }.filter { it.isNotBlank() }.takeLast(18).joinToString("\n")
    }

    override fun lastLaunchReport(): String = prefs.lastReport

    private fun captureLaunchLog(game: Game, player: io.github.emotionalleaves.lumen.games.Player): String? {
        if (!Root.available()) return null
        val log = Root.run("logcat -d -v brief -t 600 2>/dev/null | grep -iE 'retroarch|libretro|RetroActivity|AndroidRuntime|FATAL|dlopen|${player.pkg}|ActivityManager: (Start|Process|Force)' | tail -40", 15).out
        val best = log.lines().map { it.substringAfter("): ").trim() }
            .lastOrNull { l -> listOf("failed", "error", "cannot", "can't", "not found", "fatal", "exception", "denied").any { l.contains(it, true) } }
        runCatching {
            File(Environment.getExternalStorageDirectory(), "Lumen").mkdirs()
            File(Environment.getExternalStorageDirectory(), "Lumen/last-launch.txt").writeText(
                "Lumen ${BuildConfig.VERSION_NAME}\nGame: ${game.path}\nEmulator: ${player.name} (${player.id})\n\nStarted:\n$launchDescription\n\nLog:\n$log\n",
            )
        }
        best?.let { lifecycleScope.launch(Dispatchers.Main) { nav.lastLaunch = nav.lastLaunch + "  ·  " + it.take(140) } }
        return best?.take(200)
    }

    override fun openGameMenu() {
        resumeLast()
        lifecycleScope.launch {
            delay(700)
            startActivity(Intent(this@MainActivity, GameMenuActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    override fun closeLast() {
        NowPlaying.clear(this)
        val pkg = session?.third?.let { it.component?.packageName ?: it.`package` } ?: return
        session = null; sessionGame = null
        lifecycleScope.launch(Dispatchers.IO) { Root.forceStop(pkg) }
    }

    override fun saveAndCloseLast() {
        val pkg = session?.third?.let { it.component?.packageName ?: it.`package` } ?: return
        val key = session?.first
        resumeLast() // RetroArch takes the save key only while it's in front
        val app = applicationContext
        Thread {
            Thread.sleep(1500)
            if (!RetroArchKeys.press(app, "SAVE_STATE")) RetroArchCommand.send("SAVE_STATE")
            Thread.sleep(2500)
            Root.forceStop(pkg)
            runOnUiThread {
                NowPlaying.clear(this); session = null; sessionGame = null
                startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
                key?.let { k -> nav.games.firstOrNull { it.key == k } }?.let { findSaveState(it) }
            }
        }.start()
    }

    override fun resumeLast() {
        val (_, _, intent) = session ?: return
        val pkg = intent.component?.packageName ?: return
        // Bring the running emulator back to the front without restarting the game.
        val front = packageManager.getLaunchIntentForPackage(pkg)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        session = session?.copy(second = System.currentTimeMillis())
        try { startActivity(front ?: intent) } catch (e: Exception) { nav.toast = "Couldn't go back to ${nav.nowPlaying}" }
    }

    // ---- System controls --------------------------------------------------------------------------

    private fun refreshSystemState() {
        lifecycleScope.launch {
            val st = withContext(Dispatchers.IO) {
                listOf(system.volume(), system.brightness(), system.battery(), cleanup.storage(), system.bluetoothEnabled(), if (nav.rootAvailable) system.wifiEnabled() else true)
            }
            nav.volume = st[0] as Float; nav.brightness = st[1] as Float
            nav.battery = st[2] as io.github.emotionalleaves.lumen.data.BatteryInfo
            nav.storage = st[3] as io.github.emotionalleaves.lumen.data.Storage
            nav.btOn = st[4] as Boolean; nav.wifiOn = st[5] as Boolean
            nav.airplaneOn = runCatching { AndroidSettings.Global.getInt(contentResolver, AndroidSettings.Global.AIRPLANE_MODE_ON, 0) == 1 }.getOrDefault(false)
        }
    }

    override fun setVolume(f: Float) = system.setVolume(f)
    override fun setBrightness(f: Float) { lifecycleScope.launch(Dispatchers.IO) { system.setBrightness(f) } }
    override fun setAndroidTheme(on: Boolean) {
        prefs.androidTheme = on
        lifecycleScope.launch(Dispatchers.IO) {
            val r = system.setAndroidTheme(on)
            withContext(Dispatchers.Main) { nav.toast = if (r.ok) (if (on) "Android now matches Lumen" else "Android's own colors are back") else "Couldn't change Android's theme" }
        }
    }

    override fun loadWifi() {
        if (!nav.rootAvailable) { openWifi(); nav.screen = io.github.emotionalleaves.lumen.ui.Screen.Settings; return }
        lifecycleScope.launch {
            nav.wifiLoading = true
            val (on, list) = withContext(Dispatchers.IO) { system.wifiEnabled().let { it to if (it) system.wifiScan() else emptyList() } }
            nav.wifiOn = on; nav.wifiNetworks = list; nav.wifiLoading = false
        }
    }

    override fun setWifi(on: Boolean) {
        lifecycleScope.launch { withContext(Dispatchers.IO) { system.setWifi(on) }; delay(1500); loadWifi() }
    }

    override fun connectWifi(n: io.github.emotionalleaves.lumen.data.WifiNetwork, password: String?) {
        lifecycleScope.launch {
            val r = withContext(Dispatchers.IO) { system.connect(n, password) }
            delay(4000)
            loadWifi()
            if (!r.ok) nav.toast = "Couldn't connect to ${n.ssid}"
        }
    }

    override fun loadBluetooth() {
        lifecycleScope.launch {
            val (on, list) = withContext(Dispatchers.IO) { system.bluetoothEnabled() to system.pairedDevices() }
            nav.btOn = on; nav.btDevices = list
        }
    }

    override fun setBluetooth(on: Boolean) {
        lifecycleScope.launch {
            val r = withContext(Dispatchers.IO) { system.setBluetooth(on) }
            if (!r.ok) { nav.toast = "Opening Android's Bluetooth settings"; open(Intent(AndroidSettings.ACTION_BLUETOOTH_SETTINGS)) }
            delay(1500); loadBluetooth()
        }
    }

    override fun openBluetoothPairing() = open(Intent(AndroidSettings.ACTION_BLUETOOTH_SETTINGS))

    // ---- Games ------------------------------------------------------------------------------------

    private fun installed(): Set<String> {
        if (installedPkgs.isEmpty()) installedPkgs = library.installedPackages()
        return installedPkgs
    }

    /** Set while Lumen is working through cores for a game that keeps failing: the player to try next. */
    private val nextTry = java.util.concurrent.ConcurrentHashMap<String, io.github.emotionalleaves.lumen.games.Player>()

    private class Attempts { val tried = mutableListOf<String>(); val log = StringBuilder() }
    private val attempts = java.util.concurrent.ConcurrentHashMap<String, Attempts>()

    /**
     * The emulator a game will start with: Lumen's next retry if it's working through cores, then this game's
     * own choice, then the system's. [consume] uses up the retry (only the actual launch does that; menus
     * just look).
     */
    private fun playerFor(g: Game, consume: Boolean = true) = (if (consume) nextTry.remove(g.key) else nextTry[g.key]) ?: library.platforms[g.platform]?.let { p ->
        GameLauncher.choose(p, g.fileName, installed(), prefs.gamePlayers()[g.key] ?: prefs.players()[g.platform], { pkg -> library.cores(pkg) }) { pkg, core ->
            nav.rootAvailable && pkg != "com.retroarch.ra32" && core in library.bundledCores
        }
    }

    /** True on a 64-bit handheld that only has 32-bit RetroArch: worth getting the 64-bit one (root). */
    private fun wants64BitRetroArch(player: io.github.emotionalleaves.lumen.games.Player) =
        player.pkg == "com.retroarch.ra32" && nav.rootAvailable && android.os.Build.SUPPORTED_64_BIT_ABIS.isNotEmpty() &&
            "com.retroarch.aarch64" !in installed() && !tried64Bit

    @Volatile private var tried64Bit = false

    override fun rescanGames() = rescanGames(quiet = false)

    private fun rescanGames(quiet: Boolean) {
        if (scanJob?.isActive == true) return
        scanJob = lifecycleScope.launch {
            nav.gamesScanning = true
            val found = withContext(Dispatchers.IO) {
                // The same game in several files (regions, revisions, copies) shows once; see groupVersions.
                io.github.emotionalleaves.lumen.games.GameScanner.groupVersions(runCatching { library.scan() }.getOrDefault(emptyList()), nav.lastUsed) +
                    // Steam, Epic and GOG games from GameNative (with root).
                    (if ("app.gamenative" in installed()) runCatching { io.github.emotionalleaves.lumen.games.PcGames.read(this@MainActivity) }.getOrDefault(emptyList()) else emptyList())
            }
            lastScanAt = System.currentTimeMillis()
            val before = withContext(Dispatchers.IO) { prefs.firstSeen() }
            nav.firstSeen = withContext(Dispatchers.IO) { prefs.noteSeen(found.map { it.key }, System.currentTimeMillis()) }
            // Games that just appeared (not on Lumen's very first scan, when everything is "new").
            val fresh = if (before.isEmpty()) emptyList() else found.filter { it.key !in before && !io.github.emotionalleaves.lumen.ui.notDownloaded(it) }
            nav.games = found
            nav.searchedPlaces = library.searched
            nav.romFolders = library.folders.map { it.dir.absolutePath.removePrefix("/storage/emulated/0/") }.distinct()
            nav.fileAccess = library.hasFileAccess()
            nav.gamesScanning = false
            nav.clampFocus()
            if (!quiet) nav.toast = if (found.isEmpty()) "No games found yet" else "Found ${found.size} games" + if (fresh.isNotEmpty()) ", ${fresh.size} new" else ""
            else io.github.emotionalleaves.lumen.ui.newGamesText(fresh)?.let { nav.toast = it }
            prefetchArt(found)
            nav.checkMilestones() // takes note of what's already reached, so only new ones are announced
            launch {
                val local = found.filter { !io.github.emotionalleaves.lumen.games.PcGames.isPc(it) }
                val (space, sizes) = withContext(Dispatchers.IO) {
                    // Each file is measured once and both answers come from the same numbers.
                    val cache = HashMap<String, Long>()
                    val size = { p: String -> cache.getOrPut(p) { java.io.File(p).length() } }
                    io.github.emotionalleaves.lumen.games.GameSpace.bySystem(local, size, { nav.systemName(it) }) to io.github.emotionalleaves.lumen.games.GameSpace.sizes(local, size)
                }
                nav.gameSpace = space; nav.gameSizes = sizes
            }
            launch { if (nav.popularityReady) refreshCoverage(found.filter { !io.github.emotionalleaves.lumen.games.PcGames.isPc(it) }) }
            maybeAutoSetup(found)
            maybeAutoBackup()
            installBundledCores()
            downloadBackupCores()
            lifecycleScope.launch(Dispatchers.IO) { library.mirrorRetroArchThumbnails() }
        }
    }

    /** With root and on Wi-Fi, set up emulators for any system that hasn't been set up yet, without asking. */
    private fun maybeAutoSetup(found: List<Game>) {
        if (found.isEmpty() || setupJob?.isActive == true) return
        val systems = found.map { it.platform }.toSet()
        if ((systems - prefs.setupSystems()).isEmpty()) return
        lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) { Root.available() && setup.onWifi() }
            if (ok) setUpEmulators(null)
        }
    }

    override fun setUpEmulators(then: Game?) {
        if (setupJob?.isActive == true) { nav.toast = nav.setupStatus ?: "Already setting up"; return }
        val found = nav.games
        setupJob = lifecycleScope.launch {
            if (!withContext(Dispatchers.IO) { Root.available() }) { nav.toast = "Setting up emulators needs root"; return@launch }
            nav.setupStatus = "Setting up emulators…"
            val summary = withContext(Dispatchers.IO) {
                setup.setUp(found, prefs.players()) { st -> lifecycleScope.launch(Dispatchers.Main) { nav.setupStatus = st } }
            }
            installedPkgs = emptySet()
            library.forgetCores()
            prefs.addSetupSystems(found.map { it.platform })
            nav.setupStatus = null
            nav.toast = summary
            nav.artVersion++
            then?.let { delay(800); launchGame(it) }
        }
    }

    /** Downloads box art to disk in the background (recently played and newest first). Nothing is decoded until shown. */
    /**
     * Downloads the pictures for the whole library while there's internet, so they're on the device for good:
     * box art for every game first (recently played first), then screenshots. Pictures already there are skipped,
     * so running it again only fetches what's missing. Progress shows in Settings.
     */
    private fun prefetchArt(found: List<Game>, announce: Boolean = false) {
        prefetchJob?.cancel()
        if (found.isEmpty() || !nav.settings.boxArt) return
        val order = found.sortedWith(compareByDescending<Game> { nav.lastUsed[it.key] ?: 0L }.thenByDescending { it.added })
        prefetchJob = lifecycleScope.launch(Dispatchers.IO) {
            if (!library.art.online()) { if (announce) withContext(Dispatchers.Main) { nav.toast = "Connect to the internet to download pictures" }; return@launch }
            var have = 0
            for ((i, g) in order.withIndex()) {
                if (!isActive) return@launch
                if (library.art.ensure(g, library.platforms[g.platform], ArtKind.Box)) have++
                if (i % 10 == 9 || i == order.lastIndex) { val h = have; val n = i + 1; withContext(Dispatchers.Main) { nav.artProgress = Triple(h, n, order.size) } }
            }
            for (g in order) { if (!isActive) return@launch; library.art.ensure(g, library.platforms[g.platform], ArtKind.Snap) }
            withContext(Dispatchers.Main) {
                nav.artProgress = Triple(have, order.size, order.size)
                if (announce) nav.toast = "Pictures ready: $have of ${order.size} games have box art. The rest get drawn covers."
            }
        }
    }

    override fun downloadAllArt() = prefetchArt(nav.games, announce = true)

    private val artOrder = ArrayDeque<String>()

    override fun requestArt(game: Game, snap: Boolean) {
        val key = (if (snap) "S:" else "B:") + game.path
        if (!artLoading.add(key)) return
        lifecycleScope.launch(Dispatchers.IO) {
            val bmp = library.art.load(game, library.platforms[game.platform], if (snap) ArtKind.Snap else ArtKind.Box, if (snap) 720 else 320)
            val tint = if (bmp != null && !snap) runCatching {
                val small = android.graphics.Bitmap.createScaledBitmap(bmp.asAndroidBitmap(), 16, 16, true)
                val px = IntArray(256); small.getPixels(px, 0, 16, 0, 0, 16, 16)
                TintPicker.pick(px)
            }.getOrNull() else null
            withContext(Dispatchers.Main) {
                if (bmp != null) {
                    nav.artMap[key] = bmp
                    tint?.let { nav.tintMap[game.path] = it }
                    // Keep memory bounded: forget the oldest art once many are loaded (it reloads from disk if shown again).
                    artOrder.addLast(key)
                    while (artOrder.size > 160) artOrder.removeFirst().let { old -> nav.artMap.remove(old); artLoading.remove(old) }
                }
            }
            if (bmp == null) { delay(30_000); artLoading.remove(key) }
        }
    }

    override fun pickRomFolder() {
        if (!library.hasFileAccess()) { nav.toast = "Lumen needs file access first"; openAllFilesAccess(); return }
        runCatching { folderPicker.launch(null) }.onFailure { nav.toast = "This device has no folder picker" }
    }

    /** "primary:Download/roms" -> /storage/emulated/0/Download/roms; "1A2B-3C4D:roms" -> /storage/1A2B-3C4D/roms. */
    private fun treeToPath(uri: Uri): String? = runCatching {
        val id = android.provider.DocumentsContract.getTreeDocumentId(uri)
        val vol = id.substringBefore(':'); val rel = id.substringAfter(':', "")
        val base = if (vol.equals("primary", true)) "/storage/emulated/0" else "/storage/$vol"
        if (rel.isEmpty()) base else "$base/$rel"
    }.getOrNull()

    /** Picking an emulator in a game's options applies to that game only. */
    override fun setPreferredPlayer(game: Game, playerId: String) = prefs.setGamePlayer(game.key, playerId)

    override fun findSaveState(game: Game) {
        lifecycleScope.launch {
            val found = withContext(Dispatchers.IO) { io.github.emotionalleaves.lumen.games.SaveStates.find(game) }
            nav.saveStates = if (found != null) nav.saveStates + (game.key to found.time) else nav.saveStates - game.key
            val shot = found?.let { withContext(Dispatchers.IO) { io.github.emotionalleaves.lumen.games.SaveStates.thumbnail(it, cacheDir) } }
            nav.saveShots = if (shot != null) nav.saveShots + (game.key to shot) else nav.saveShots - game.key
        }
    }

    /** Games to load the save state of once they've started (see [continueGame]). */
    private val resumeNext = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    /** Starts the game, then (once RetroArch has loaded it) loads its save state with RetroArch's hotkey. */
    override fun continueGame(game: Game) {
        resumeNext += game.key
        launchGame(game)
    }

    private fun loadStateWhenReady(game: Game) {
        lifecycleScope.launch {
            // Wait for RetroArch to report the game running (its log is on; Lumen cleared the log before launch).
            var ready = false
            for (i in 0 until 25) {
                delay(1000)
                val log = withContext(Dispatchers.IO) { Root.run("logcat -d -s RetroArch:* 2>/dev/null | tail -60", 8).out }
                if (Regex("(?i)\\[Core\\] Geometry|Set video size|Loading content file").containsMatchIn(log)) { ready = true; break }
            }
            delay(if (ready) 1500 else 0)
            val ok = withContext(Dispatchers.IO) { RetroArchKeys.press(this@MainActivity, "LOAD_STATE") }
            if (!ok) nav.toast = "Couldn't load the save state (needs root)"
        }
    }

    /** Makes this game's emulator the one for every game of its system (and drops other games' own picks). */
    override fun usePlayerForSystem(game: Game) {
        val id = playerFor(game, consume = false)?.id ?: return
        prefs.setPlayer(game.platform, id)
        val others = nav.games.filter { it.platform == game.platform }.map { it.key }.toSet()
        prefs.gamePlayers().keys.filter { it in others }.forEach { prefs.setGamePlayer(it, null) }
        nav.toast = "Every ${nav.systemName(game)} game now uses ${playerFor(game, consume = false)?.name}"
    }

    override fun launchGame(game: Game) {
        if (io.github.emotionalleaves.lumen.games.PcGames.isPc(game)) { launchPcGame(game); return }
        // A launch the person started (not one of Lumen's own retries) begins a fresh round of tries.
        if (!nextTry.containsKey(game.key)) attempts.remove(game.key)
        prefs.markUsed(game.key)
        // Every way of starting a game (Play, Continue, Surprise me, a retry) moves it to the front of Home.
        nav.lastUsed = nav.lastUsed + (game.key to System.currentTimeMillis())
        val platform = library.platforms[game.platform]
        lifecycleScope.launch {
            // Each step is timed, so a slow start can be pinned down (shown in Settings → Games → Last launch).
            val steps = StringBuilder(); var t0 = System.currentTimeMillis()
            fun mark(name: String) { val now = System.currentTimeMillis(); steps.append("$name ${now - t0} ms\n"); android.util.Log.i("LUMEN", "LAUNCHSTEP $name ${now - t0} ms"); t0 = now }
            var player = withContext(Dispatchers.IO) { playerFor(game) }
            // 32-bit RetroArch on a 64-bit handheld crashes with some cores and can't use Lumen's built-in
            // ones: put 64-bit RetroArch in (once), with every core Lumen carries, then pick again.
            if (player != null && wants64BitRetroArch(player)) {
                tried64Bit = true
                nav.toast = "Setting up 64-bit RetroArch (one time)…"
                val ok = withContext(Dispatchers.IO) { setup.ensure64BitRetroArch { st -> lifecycleScope.launch(Dispatchers.Main) { nav.toast = st } } }
                installedPkgs = emptySet(); library.forgetCores()
                if (ok) player = withContext(Dispatchers.IO) { playerFor(game) }
                else nav.toast = "Couldn't get 64-bit RetroArch (connect to Wi-Fi, or put RetroArch_aarch64.apk in Download). Using 32-bit."
            }
            mark("pick emulator")
            if (platform == null || player == null) {
                if (platform?.players?.any { it.pkg == io.github.emotionalleaves.lumen.games.EmulatorSetup.RA } == true) nav.offerEmulator(game)
                else nav.toast = "No ${nav.systemName(game)} emulator installed yet. ${platform?.players?.firstOrNull()?.name ?: "One"} works well."
                return@launch
            }
            // RetroArch must have run its own first-time setup, or starting it into a game can hang. This
            // happens at most once per RetroArch install, never on every launch.
            if (player.isRetroArch && nav.rootAvailable && !prefs.warmedUp(player.pkg) && !withContext(Dispatchers.IO) { setup.retroArchReady(player.pkg) }) {
                nav.toast = "Preparing RetroArch for its first run…"
                withContext(Dispatchers.IO) { Root.grantAllFiles(player.pkg); setup.warmUpRetroArch(player.pkg) }
            }
            if (player.isRetroArch) prefs.setWarmedUp(player.pkg)
            mark("RetroArch first run check")
            // RetroArch without the needed core would just show an error: fetch the core first.
            val core = player.core
            if (player.isRetroArch && core != null) {
                val cores = withContext(Dispatchers.IO) { library.cores(player.pkg) }
                if (cores != null && "${core}_libretro_android.so" !in cores) {
                    nav.toast = "Getting the $core core for RetroArch…"
                    val ok = withContext(Dispatchers.IO) { library.installCore(player.pkg, core) }
                    if (!ok) {
                        // While working through cores for this game, a core that can't be had is just a failed try.
                        if (attempts.containsKey(game.key) && nav.rootAvailable) { tryNext(game, player, "couldn't get the $core core"); return@launch }
                        nav.toast = "Couldn't get the $core core. In RetroArch: Load Core → Download a Core."; return@launch
                    }
                }
            }
            mark("core check")
            // A multi-disc game starts from the disc picked in its menu (disc 1 unless you chose another).
            val path = nav.launchPath(game)
            val file = File(path)
            val uri = runCatching { FileProvider.getUriForFile(this@MainActivity, "$packageName.files", file) }.getOrNull()
            val spec = GameLauncher.expandCore(GameLauncher.parse(player.args, path, uri?.toString() ?: path))
            // RetroArch keeps its own settings file (Lumen's preferences are added to it during setup).
            if (player.isRetroArch && nav.rootAvailable) withContext(Dispatchers.IO) {
                // This game's stick sensitivity and dead zone (from the in-game menu, or Auto for its system).
                val (sens, dead) = io.github.emotionalleaves.lumen.input.Stick.effective(io.github.emotionalleaves.lumen.input.StickSetting.decode(prefs.stickFor(game.key)), game.platform)
                setup.writeConfig(player.pkg, io.github.emotionalleaves.lumen.input.Stick.retroArch(sens, dead)); setup.mirrorBios(player.pkg)
            }
            else if (nav.rootAvailable) withContext(Dispatchers.IO) {
                setup.applyStandaloneStick(player.pkg, io.github.emotionalleaves.lumen.input.StickSetting.decode(prefs.stickFor(game.key)), game.platform)
                setup.fixStandaloneControls(player.pkg)
            }?.let { launchSteps += "$it\n" }
            mark("RetroArch settings and BIOS")
            val intent = GameLauncher.toIntent(spec, if (player.args.contains("{file.uri}")) uri else null)
            withContext(Dispatchers.IO) {
                if (nav.rootAvailable) {
                    // Path-based emulators need to see the file; give them the access they already ask for.
                    // Path-based emulators (RetroArch and others) must be able to read the game file itself.
                    if (player.args.contains("{file.path}") || player.isRetroArch) {
                        Root.grantAllFiles(player.pkg)
                        Root.run(prepareScript(player.pkg), 30) // grants storage access and stops the app
                    }
                    // RetroArch is always closed first: a running copy ignores the new game (black screen).
                    if (player.kill || player.isRetroArch) Root.forceStop(player.pkg)
                } else if (player.kill || player.isRetroArch) {
                    runCatching { getSystemService(android.app.ActivityManager::class.java).killBackgroundProcesses(player.pkg) }
                }
                val mode = nav.perfModes.entries.firstOrNull { it.key.startsWith("${player.pkg}/") }?.value
                if (nav.rootAvailable && nav.settings.gameBoost) {
                    if (governorBeforeGame == null) governorBeforeGame = Root.currentGovernor()
                    Root.boostForGame()
                    if (gpuBefore == null) gpuBefore = Root.boostGpu()
                }
                if (nav.rootAvailable && nav.settings.quietGames && quietBefore == null) quietBefore = Root.quietOn()
                if (nav.rootAvailable && nav.settings.gameBoost) {
                    // Full speed for the game unless this emulator has its own mode.
                    Root.applyPerf(mode?.takeIf { it != PerfMode.Default } ?: PerfMode.Performance)
                } else if (mode != null && mode != PerfMode.Default && nav.rootAvailable) Root.applyPerf(mode)
            }
            mark("storage access, closing old copy, boost")
            if (nav.rootAvailable) withContext(Dispatchers.IO) { Root.run("logcat -c") }
            mark("clear log")
            launchSteps = steps.toString() + Root.slowCalls.joinToString("\n", prefix = if (Root.slowCalls.isEmpty()) "" else "Slow root commands:\n", postfix = "\n")
            Root.slowCalls.clear()
            launchDescription = describe(spec)
            // A moment of the game's art filling the screen, so starting a game feels like a console.
            nav.launchTip = io.github.emotionalleaves.lumen.ui.launchTip(nav.rootAvailable, nav.settings.gameMenu, player.isRetroArch, prefs.tipsShown())
                ?.also { prefs.noteTipShown() }
            val disc = if (game.discs.size > 1) "Disc ${(nav.discChoice[game.key] ?: 0) + 1}  ·  " else ""
            nav.launchNote = disc + if (game.key in resumeNext && player.isRetroArch && nav.rootAvailable) "Continuing from your save" else "Starting in ${player.name}"
            nav.launching = game
            fadeMusic(0f, 350)
            delay(420)
            try {
                startActivity(intent)
                lifecycleScope.launch { delay(1500); nav.launching = null }
                startSession(game.key, game.title, intent)
                sessionGame = game to player
                if (player.isRetroArch) watchRetroArch(game, player)
                if (resumeNext.remove(game.key) && player.isRetroArch && nav.rootAvailable) loadStateWhenReady(game)
                NowPlaying.set(this@MainActivity, game.title, player.pkg, player.isRetroArch, game.key, game.platform)
                nav.lastLaunch = "${game.title} → ${player.name}" + (player.core?.let { " ($it core)" } ?: "")
            } catch (e: Exception) {
                nav.launching = null
                nav.toast = "${player.name} couldn't open ${game.title}"
                updateMusic()
            }
        }
    }

    // ---- Retroid ----------------------------------------------------------------------------------

    /** Finds the device maker's handheld settings screen (Retroid has one), if there is one. */
    private fun findHandheldSettings() {
        lifecycleScope.launch(Dispatchers.IO) {
            val found = runCatching {
                @Suppress("DEPRECATION")
                packageManager.getInstalledPackages(android.content.pm.PackageManager.GET_ACTIVITIES).asSequence()
                    .filter { it.packageName.startsWith("com.retroid") || it.packageName.startsWith("com.android.settings") || it.packageName.contains("handheld") }
                    .flatMap { (it.activities ?: emptyArray()).asSequence() }
                    .firstOrNull { a -> a.exported && (a.name.contains("Handheld", true) || a.name.contains("GameSetting", true)) }
                    ?.let { android.content.ComponentName(it.packageName, it.name) }
            }.getOrNull()
            withContext(Dispatchers.Main) { handheldComponent = found; nav.handheldSettings = found != null }
        }
    }

    override fun openHandheldSettings() {
        val c = handheldComponent ?: run { nav.toast = "No handheld settings found on this device"; return }
        open(Intent().setComponent(c))
    }

    override fun askForRoot() {
        Root.recheck()
        startRootServices()
    }

    // ---- Clean up ---------------------------------------------------------------------------------

    override fun loadCleanup() {
        lifecycleScope.launch {
            nav.cleanupLoading = true
            val (items, st) = withContext(Dispatchers.IO) {
                if (Root.available() && !cleanup.hasUsageAccess()) Root.grantUsageAccess(packageName)
                cleanup.scan() to cleanup.storage()
            }
            nav.usageAccess = cleanup.hasUsageAccess()
            nav.cleanupItems = items
            nav.storage = st
            nav.cleanupLoading = false
        }
    }

    override fun clearCaches() {
        lifecycleScope.launch {
            val freed = withContext(Dispatchers.IO) {
                val before = cleanup.storage().free
                cleanup.clearCaches()
                cleanup.storage().free - before
            }
            nav.cleanupBusy = false
            nav.toast = if (freed > 0) "Freed ${io.github.emotionalleaves.lumen.ui.bytes(freed)}" else "Caches were already small"
            loadCleanup()
        }
    }

    override fun removeApp(item: CleanupItem) {
        if (!nav.rootAvailable) {
            nav.cleanupBusy = false
            if (item.system) open(Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", item.pkg, null)))
            else open(Intent(Intent.ACTION_DELETE, Uri.fromParts("package", item.pkg, null)))
            return
        }
        lifecycleScope.launch {
            val r = withContext(Dispatchers.IO) { if (item.system) cleanup.turnOff(item.pkg) else cleanup.uninstall(item.pkg) }
            nav.cleanupBusy = false
            nav.toast = when {
                !r.ok -> "Couldn't remove ${item.label}: ${r.out.take(60)}"
                item.system -> "${item.label} is off"
                else -> "${item.label} uninstalled"
            }
            loadCleanup()
        }
    }

    override fun turnOnApp(item: CleanupItem) {
        lifecycleScope.launch {
            val r = withContext(Dispatchers.IO) { cleanup.turnOn(item.pkg) }
            nav.cleanupBusy = false
            nav.toast = if (r.ok) "${item.label} is back on" else "Couldn't turn ${item.label} on"
            loadCleanup()
        }
    }

    private fun startUpdateChecks() {
        lifecycleScope.launch {
            delay(4000)
            while (isActive) {
                val info = withContext(Dispatchers.IO) { updater.check() }
                if (info != null) nav.update = info
                delay(6 * 60 * 60 * 1000L)
            }
        }
    }

    // ---- Input ------------------------------------------------------------------------------------

    /** Flipping the Retroid's Xbox/Retro switch swaps its controller for another one: re-check when that happens. */
    private val padListener = object : android.hardware.input.InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(id: Int) = detectControllerStyle()
        override fun onInputDeviceRemoved(id: Int) = detectControllerStyle()
        override fun onInputDeviceChanged(id: Int) = detectControllerStyle()
    }

    /**
     * Works out the Retroid's controller style (Xbox or Retro) from its built-in controller, or from Retroid's
     * own setting with root, and makes Lumen's buttons, hints and RetroArch's controls follow it.
     */
    private fun detectControllerStyle() {
        val fromDevice = InputDevice.getDeviceIds().asSequence().mapNotNull { InputDevice.getDevice(it) }
            .mapNotNull { d -> io.github.emotionalleaves.lumen.input.ControllerStyle.of(d.vendorId, d.productId, d.name) }.firstOrNull()
        if (fromDevice != null) { applyControllerStyle(fromDevice); return }
        if (!nav.rootAvailable) return
        lifecycleScope.launch {
            val v = withContext(Dispatchers.IO) {
                Root.run("for t in system global secure; do v=\$(settings get \$t temp_abxy_layout_mode 2>/dev/null); case \"\$v\" in 0|1) echo \$v; break;; esac; done", 5).out
            }
            io.github.emotionalleaves.lumen.input.ControllerStyle.fromSetting(v)?.let { applyControllerStyle(it) }
        }
    }

    private fun applyControllerStyle(style: io.github.emotionalleaves.lumen.input.ControllerStyle) {
        val before = io.github.emotionalleaves.lumen.input.ButtonLabels.style
        if (before == style && prefs.controllerStyle == style.name) return
        io.github.emotionalleaves.lumen.input.ButtonLabels.style = style
        nav.controllerStyle = style
        val known = prefs.controllerStyle != null
        prefs.controllerStyle = style.name
        if (style != io.github.emotionalleaves.lumen.input.ControllerStyle.Other && (!known || before != style))
            nav.toast = io.github.emotionalleaves.lumen.ui.buttonsValue(style, nav.settings.nintendoLayout).replace("  ·  ", ": ")
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // A key from the Retroid's controller tells its current style for free (no wait for a device callback).
        event.device?.let { d -> io.github.emotionalleaves.lumen.input.ControllerStyle.of(d.vendorId, d.productId, d.name) }
            ?.let { if (it != io.github.emotionalleaves.lumen.input.ButtonLabels.style) applyControllerStyle(it) }
        val pad = PadMapper.fromKey(event.keyCode, nav.settings.nintendoLayout)
        if (nav.screen == Screen.ControllerTest && event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            nav.testLog += "KEY  ${KeyEvent.keyCodeToString(event.keyCode).removePrefix("KEYCODE_")} (${event.keyCode})  ${event.device?.name ?: ""}  → ${pad?.name ?: "unused"}"
        }
        if (pad == null) return super.dispatchKeyEvent(event)
        if (event.keyCode in DPAD_KEYS) lastDpadKeyAt = SystemClock.uptimeMillis()
        if (event.action == KeyEvent.ACTION_DOWN) {
            if (event.repeatCount > 0) {
                if (!PadMapper.repeats(pad)) return true
                val now = SystemClock.uptimeMillis()
                // Holding a direction speeds up the longer it's held, down to about 16 moves a second.
                if (now - lastRepeatAt < repeatInterval(event.repeatCount)) return true
                lastRepeatAt = now
            }
            nav.handle(pad)
        }
        return true
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        val fromPad = ev.isFromSource(InputDevice.SOURCE_JOYSTICK) || ev.isFromSource(InputDevice.SOURCE_GAMEPAD)
        if (!fromPad || ev.action != MotionEvent.ACTION_MOVE) return super.dispatchGenericMotionEvent(ev)
        val hx = ev.getAxisValue(MotionEvent.AXIS_HAT_X)
        val hy = ev.getAxisValue(MotionEvent.AXIS_HAT_Y)
        val sx = ev.getAxisValue(MotionEvent.AXIS_X)
        val sy = ev.getAxisValue(MotionEvent.AXIS_Y)
        val useHat = hx != 0f || hy != 0f
        // Some devices send the d-pad as keys and as a hat at once; the keys win.
        if (useHat && SystemClock.uptimeMillis() - lastDpadKeyAt < 400) return true
        val x = if (useHat) hx else sx
        val y = if (useHat) hy else sy
        val pressed = stick.update(x, y)
        if (nav.screen == Screen.ControllerTest && pressed.isNotEmpty()) {
            nav.testLog += "AXIS ${if (useHat) "hat" else "stick"} x=%.2f y=%.2f  ${ev.device?.name ?: ""}  → ${pressed.joinToString()}".format(x, y)
        }
        pressed.forEach { nav.handle(it) }
        repeatJob?.cancel()
        if (stick.held() != null) {
            repeatJob = lifecycleScope.launch {
                delay(340)
                var n = 0
                while (isActive) {
                    stick.held()?.let { nav.handle(it) } ?: break
                    delay(repeatInterval(++n * 3))
                }
            }
        }
        return true
    }

    /** Time between repeated moves while a direction is held: starts calm, speeds up to about 60 ms. */
    private fun repeatInterval(repeatCount: Int): Long = (130 - repeatCount * 4).coerceAtLeast(60).toLong()

    // ---- Effects ----------------------------------------------------------------------------------

    private fun setupSounds() {
        val sp = SoundPool.Builder().setMaxStreams(4)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .build()
        soundIds[Sfx.Move] = sp.load(this, R.raw.move, 1)
        soundIds[Sfx.Select] = sp.load(this, R.raw.select, 1)
        soundIds[Sfx.Back] = sp.load(this, R.raw.back, 1)
        soundIds[Sfx.Open] = sp.load(this, R.raw.open, 1)
        startupSound = sp.load(this, R.raw.startup, 1)
        sounds = sp
    }

    override fun sound(s: Sfx) {
        if (nav.settings.haptics) window.decorView.performHapticFeedback(
            when (s) { Sfx.Move -> android.view.HapticFeedbackConstants.CLOCK_TICK; Sfx.Select -> android.view.HapticFeedbackConstants.CONFIRM; else -> android.view.HapticFeedbackConstants.KEYBOARD_TAP },
        )
        if (!nav.settings.sounds) return
        soundIds[s]?.let { sounds?.play(it, 0.55f, 0.55f, 1, 0, 1f) }
    }

    override fun launch(app: AppEntry) {
        prefs.markUsed(app.key)
        val mode = nav.perfModes[app.key]
        if (mode != null && mode != PerfMode.Default && nav.rootAvailable) {
            lifecycleScope.launch(Dispatchers.IO) { Root.applyPerf(mode) }
        }
        try {
            val intent = repo.launchIntent(app)
            startActivity(intent)
            if (app.kind != io.github.emotionalleaves.lumen.data.Kind.App) {
                startSession(app.key, app.label, intent)
                NowPlaying.set(this, app.label, app.pkg, app.pkg.startsWith("com.retroarch"))
            }
        } catch (e: Exception) {
            nav.toast = "Couldn't open ${app.label}"
            reloadApps()
        }
    }

    override fun sleepTimer(minutes: Int) {
        // Remembered so Lumen (after a restart) and the in-game menu can show the time left.
        getSharedPreferences("lumen", MODE_PRIVATE).edit().putLong("sleep_at", if (minutes > 0) System.currentTimeMillis() + minutes * 60_000L else 0L).apply()
        lifecycleScope.launch(Dispatchers.IO) { Root.sleepTimer(minutes) }
    }

    override fun power(a: PowerAction) {
        lifecycleScope.launch(Dispatchers.IO) {
            val r = when (a) {
                PowerAction.Sleep -> Root.sleep()
                PowerAction.Restart -> Root.reboot()
                PowerAction.PowerOff -> Root.powerOff()
            }
            if (!r.ok) withContext(Dispatchers.Main) { nav.toast = "${a.label} didn't work: ${r.out.take(60)}" }
        }
    }

    override fun applyPerfNow(mode: PerfMode) {
        lifecycleScope.launch(Dispatchers.IO) {
            val r = Root.applyPerf(mode)
            val g = Root.currentGovernor()
            withContext(Dispatchers.Main) {
                nav.governor = g
                nav.toast = if (r.ok) "${mode.label}${g?.let { " ($it)" } ?: ""}" else r.out.take(80)
            }
        }
    }

    private fun open(intent: Intent) {
        try { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: ActivityNotFoundException) { nav.toast = "That screen isn't available on this device" }
    }

    override fun openAppInfo(app: AppEntry) = open(Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", app.pkg, null)))
    override fun openAndroidSettings() = open(Intent(AndroidSettings.ACTION_SETTINGS))
    override fun openWifi() = open(Intent(AndroidSettings.ACTION_WIFI_SETTINGS))
    override fun openAirplaneSettings() = open(Intent(AndroidSettings.ACTION_AIRPLANE_MODE_SETTINGS))
    override fun setAirplane(on: Boolean) {
        lifecycleScope.launch(Dispatchers.IO) {
            // Android 13's own switch; the older broadcast way as a fallback.
            val r = Root.run("cmd connectivity airplane-mode ${if (on) "enable" else "disable"}", 15)
            if (!r.ok) Root.run("settings put global airplane_mode_on ${if (on) 1 else 0} && am broadcast -a android.intent.action.AIRPLANE_MODE --ez state $on", 15)
            delay(800)
            refreshSystemState()
        }
    }
    override fun openHomeSettings() {
        if (!nav.rootAvailable) { open(Intent(AndroidSettings.ACTION_HOME_SETTINGS)); return }
        lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) { Root.setHome("$packageName/.MainActivity").ok }
            nav.isDefaultHome = isDefaultHome()
            if (ok) nav.toast = "Lumen is now your home screen" else open(Intent(AndroidSettings.ACTION_HOME_SETTINGS))
        }
    }
    override fun openAllFilesAccess() {
        if (android.os.Build.VERSION.SDK_INT < 30) { nav.toast = "Not needed on this Android version"; return }
        try {
            startActivity(Intent(AndroidSettings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) { open(Intent(AndroidSettings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
    }

    private fun refreshEsDe() {
        esJob?.cancel()
        esJob = lifecycleScope.launch {
            val (access, games) = withContext(Dispatchers.IO) {
                val direct = esde.canReadDirectly()
                direct to runCatching { esde.recent(8, useRoot = !direct && Root.available()) }.getOrDefault(emptyList())
            }
            nav.esAccess = access
            nav.esRecent = games
        }
    }

    override fun installUpdate() {
        val info = nav.update ?: return
        lifecycleScope.launch {
            val viaRoot = withContext(Dispatchers.IO) {
                if (!Root.available()) return@withContext false
                val apk = info.localApk?.let { java.io.File(it) } ?: updater.download(info, cacheDir) ?: return@withContext false
                Root.install(apk).ok
            }
            if (!viaRoot && info.localApk != null) {
                nav.toast = "Open ${java.io.File(info.localApk).name} in Files to install it"
            } else if (!viaRoot) {
                nav.toast = "Opening the download in your browser"
                open(Intent(Intent.ACTION_VIEW, Uri.parse(info.apkUrl)))
            }
        }
    }

    override fun checkUpdates() {
        lifecycleScope.launch {
            val info = withContext(Dispatchers.IO) { updater.check() }
            nav.update = info
            nav.toast = if (info != null) "Version ${info.version} is ready. Install it from the Quick menu." else "Lumen is up to date"
        }
    }

    override fun settingsChanged(s: Settings) {
        val old = prefs.settings()
        prefs.save(s)
        if (s.homeMusic != old.homeMusic) fadeMusic(if (s.homeMusic) musicMax else 0f, 800)
        library.art.downloads = s.boxArt
        if (s.boxArt && !old.boxArt) prefetchArt(nav.games)
        lifecycleScope.launch(Dispatchers.IO) {
            if (s.hideBarsEverywhere != old.hideBarsEverywhere) {
                if (!Root.globalImmersiveSupported) {
                    withContext(Dispatchers.Main) { nav.toast = "Android 11+ removed this. Lumen itself stays full screen." }
                } else Root.setImmersiveEverywhere(s.hideBarsEverywhere)
            }
            if (s.combo != old.combo || s.captureButton != old.captureButton || s.gameMenu != old.gameMenu) {
                val r = Root.startCombo(this@MainActivity, s.combo, s.captureButton, s.gameMenu)
                withContext(Dispatchers.Main) {
                    nav.toast = when {
                        !r.ok -> "Couldn't start the button watcher: ${r.out.take(60)}"
                        s.gameMenu != old.gameMenu -> if (s.gameMenu) "L3 + R3 opens the in-game menu" else "In-game menu button off"
                        s.captureButton != old.captureButton -> if (s.captureButton) "Select + R1 now saves a capture in any game" else "Capture button off"
                        s.combo == io.github.emotionalleaves.lumen.data.Combo.Off -> "Combo off"
                        else -> "${s.combo.label} now brings you back here"
                    }
                }
            }
            if (s.snappy != old.snappy) Root.setAnimationScale(if (s.snappy) 0.5f else 1f)
            if (s.chargeLimit != old.chargeLimit) {
                val how = Root.startBatteryCare(this@MainActivity, s.chargeLimit)
                withContext(Dispatchers.Main) {
                    nav.batteryCare = if (s.chargeLimit > 0) how else null
                    nav.toast = when {
                        s.chargeLimit == 0 -> "Battery care off: charges to 100%"
                        how == "none" -> "This device doesn't allow charge control"
                        else -> "Charging stops at ${s.chargeLimit}%"
                    }
                }
            }
            if (s.homePerf != old.homePerf && s.homePerf != PerfMode.Default) {
                Root.applyPerf(s.homePerf)
                val g = Root.currentGovernor()
                withContext(Dispatchers.Main) { nav.governor = g }
            }
        }
    }

    override fun pinChanged(app: AppEntry, pinned: Boolean, unpinned: Boolean) {
        prefs.setPinned(app.key, pinned)
        prefs.setUnpinned(app.key, unpinned)
    }

    override fun hiddenChanged(keys: Set<String>) {
        (prefs.hidden() - keys).forEach { prefs.setHidden(it, false) }
        keys.forEach { prefs.setHidden(it, true) }
    }

    override fun appPerfChanged(app: AppEntry, mode: PerfMode) = prefs.setPerf(app.key, mode)

    companion object {
        const val EXTRA_NOTE_FOR = "io.github.emotionalleaves.lumen.NOTE_FOR"
        private val DPAD_KEYS = setOf(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT)
    }
}
