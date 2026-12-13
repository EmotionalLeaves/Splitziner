package io.github.emotionalleaves.lumen.data

import androidx.compose.ui.graphics.ImageBitmap

/** What kind of thing an app is, which decides where it shows up. */
enum class Kind(val label: String) {
    Frontend("Game library"),
    Emulator("Emulator"),
    Game("Game"),
    Cloud("Cloud gaming"),
    Media("Media"),
    App("App"),
}

data class AppEntry(
    val pkg: String,
    val activity: String,
    val label: String,
    val kind: Kind,
    val icon: ImageBitmap?,
    /** A rich color taken from the icon, used to tint the background when this app is focused. */
    val tint: Int,
) {
    val key get() = "$pkg/$activity"
}

/** Recognizes frontends, emulators and media apps by package name. */
object Classifier {
    private val frontends = listOf(
        "org.es_de.frontend", "org.pegasus_frontend", "com.magneticchen.daijishou", "com.retroid.launcher",
        "com.emudeck", "com.dragoonaethis.emudeck",
    )
    private val emulators = listOf(
        "com.retroarch", "org.dolphinemu", "org.ppsspp", "xyz.aethersx2", "com.github.stenzek.duckstation",
        "org.citra", "io.github.lime3ds", "io.github.borked3ds", "org.azahar_emu", "org.yuzu", "dev.suyu",
        "org.sudachi", "dev.eden", "io.github.eden", "com.antutu.citron", "org.citron", "dev.legacy.eden",
        "org.vita3k", "me.magnum.melonds", "com.dsemu.drastic", "com.flycast", "io.recompiled.redream",
        "org.mupen64plusae", "com.swordfish.lemuroid", "io.mgba", "com.winlator", "app.gamenative",
        "com.explusalpha", "com.seleuco.mame4droid", "org.scummvm", "com.fms.", "com.virtualapplications.play",
        "info.cemu", "com.rpcs3", "skyline.emu", "org.strato", "com.panda3ds", "org.xemu",
    )
    /** Cloud gaming: games streamed from a server (need internet). */
    val cloud = listOf("com.nvidia.geforcenow", "com.boosteroid.streaming", "com.boosteroidtv.streaming")
    private val media = listOf(
        "com.google.android.youtube", "app.revanced.android.youtube", "com.netflix", "com.spotify",
        "com.plexapp", "org.jellyfin", "org.xbmc.kodi", "tv.twitch", "com.disney", "com.hbo", "com.amazon.avod",
        "com.crunchyroll", "org.videolan.vlc", "is.xyz.mpv", "com.google.android.apps.youtube.music",
        "com.apple.android.music", "com.soundcloud", "com.pandora", "com.hulu", "com.google.android.videos",
    )

    fun classify(pkg: String, label: String, isGame: Boolean, category: Int): Kind = when {
        cloud.any { pkg == it } -> Kind.Cloud
        frontends.any { pkg.startsWith(it) } || label.contains("EmuDeck", ignoreCase = true) -> Kind.Frontend
        emulators.any { pkg.startsWith(it) } || label.contains("emulator", ignoreCase = true) -> Kind.Emulator
        isGame -> Kind.Game
        media.any { pkg.startsWith(it) } || category == CATEGORY_AUDIO || category == CATEGORY_VIDEO -> Kind.Media
        else -> Kind.App
    }

    // ApplicationInfo.CATEGORY_* values, copied so this stays testable without Android.
    const val CATEGORY_GAME = 0
    const val CATEGORY_AUDIO = 1
    const val CATEGORY_VIDEO = 2
}
