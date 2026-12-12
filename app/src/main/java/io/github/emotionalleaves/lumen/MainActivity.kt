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
import io.github.emotionalleaves.lumen.data.EsDe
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

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            i.data?.schemeSpecificPart?.let { repo.forget(it) }
            reloadApps()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        repo = AppRepository(this)
        esde = EsDe(this)
        nav = Nav(this)
        updater = Updater(BuildConfig.UPDATE_REPO, BuildConfig.VERSION_NAME)

        nav.settings = prefs.settings()
        nav.lastUsed = prefs.lastUsed()
        nav.pinned = prefs.pinned()
        nav.unpinned = prefs.unpinned()
        nav.hidden = prefs.hidden()
        nav.perfModes = prefs.perfModes()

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
        // Debug builds (the emulator test) carry no real version, so they don't look for updates.
        if (!BuildConfig.DEBUG) startUpdateChecks()
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(packageReceiver) }
        sounds?.release()
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Pressing Home (or the return-home combo) while Lumen is up goes back to the start of the row.
        if (intent.hasCategory(Intent.CATEGORY_HOME)) nav.goHome()
    }

    override fun onPause() {
        super.onPause()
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
        watchJob?.cancel()
        goImmersive()
        nav.settleAfterLaunch()
        refreshEsDe()
        nav.isDefaultHome = isDefaultHome()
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
                if (s.combo != io.github.emotionalleaves.lumen.data.Combo.Off && !Root.comboRunning()) Root.startCombo(this@MainActivity, s.combo)
                if (s.hideBarsEverywhere && Root.globalImmersiveSupported) Root.setImmersiveEverywhere(true)
            }
            val g = if (ok) Root.currentGovernor() else null
            withContext(Dispatchers.Main) { nav.rootAvailable = ok; nav.governor = g }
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

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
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
                if (now - lastRepeatAt < 110) return true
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
                delay(380)
                while (isActive) {
                    stick.held()?.let { nav.handle(it) } ?: break
                    delay(120)
                }
            }
        }
        return true
    }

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
            startActivity(repo.launchIntent(app))
        } catch (e: Exception) {
            nav.toast = "Couldn't open ${app.label}"
            reloadApps()
        }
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
    override fun openHomeSettings() = open(Intent(AndroidSettings.ACTION_HOME_SETTINGS))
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
                val apk = updater.download(info, cacheDir) ?: return@withContext false
                Root.install(apk).ok
            }
            if (!viaRoot) {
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
        lifecycleScope.launch(Dispatchers.IO) {
            if (s.hideBarsEverywhere != old.hideBarsEverywhere) {
                if (!Root.globalImmersiveSupported) {
                    withContext(Dispatchers.Main) { nav.toast = "Android 11+ removed this. Lumen itself stays full screen." }
                } else Root.setImmersiveEverywhere(s.hideBarsEverywhere)
            }
            if (s.combo != old.combo) {
                val r = Root.startCombo(this@MainActivity, s.combo)
                withContext(Dispatchers.Main) {
                    nav.toast = when {
                        s.combo == io.github.emotionalleaves.lumen.data.Combo.Off -> "Combo off"
                        r.ok -> "${s.combo.label} now brings you back here"
                        else -> "Couldn't start the combo: ${r.out.take(60)}"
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
        private val DPAD_KEYS = setOf(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT)
    }
}
