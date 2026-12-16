package io.github.emotionalleaves.lumen.data

import android.content.Context
import org.json.JSONObject

enum class PerfMode(val label: String, val blurb: String) {
    Default("Don't change", "Leave the CPU as the system set it"),
    Battery("Battery saver", "Cooler and quieter, for 2D and older systems"),
    Balanced("Balanced", "Lets the system scale speed up and down"),
    Performance("Performance", "Full speed, for PS2, GameCube, Switch and 3DS"),
}

enum class Combo(val label: String) {
    Off("Off"),
    SelectStart("Select + Start"),
    HomeButton("Home / Guide button"),
}

/** All of the user's settings. Plain data so screens and tests can use it directly. */
data class Settings(
    val nintendoLayout: Boolean = false,
    val sounds: Boolean = true,
    val homeMusic: Boolean = true,
    val intro: Boolean = true,
    val hideBarsEverywhere: Boolean = false,
    val combo: Combo = Combo.Off,
    val homePerf: PerfMode = PerfMode.Default,
    val profileName: String = "Player 1",
    val boxArt: Boolean = true,
    /** RetroArch screen filters that look like the real handheld's LCD, for Game Boy, Game Boy Color and GBA. */
    val lcdFilters: Boolean = true,
    val haptics: Boolean = true,
    val snappy: Boolean = true,
    val gameBoost: Boolean = true,
    val quietGames: Boolean = true,
    val captureButton: Boolean = true,
    /** Stop charging at this battery %, or 0 for off. The owner asked for 95. */
    val chargeLimit: Int = 95,
    val gameMenu: Boolean = true,
    val autoBackup: Boolean = true,
)

/** Saves settings plus per-app choices: pins, hidden apps, performance modes and when each app was last opened. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("lumen", Context.MODE_PRIVATE)

    fun settings() = Settings(
        nintendoLayout = sp.getBoolean("nintendo", false),
        sounds = sp.getBoolean("sounds", true),
        intro = sp.getBoolean("intro", true),
        hideBarsEverywhere = sp.getBoolean("hideBars", false),
        combo = runCatching { Combo.valueOf(sp.getString("combo", "Off")!!) }.getOrDefault(Combo.Off),
        homePerf = runCatching { PerfMode.valueOf(sp.getString("homePerf", "Default")!!) }.getOrDefault(PerfMode.Default),
        profileName = sp.getString("profile", "Player 1")!!,
        boxArt = sp.getBoolean("boxArt", true),
        lcdFilters = sp.getBoolean("lcdFilters", true),
        haptics = sp.getBoolean("haptics", true),
        snappy = sp.getBoolean("snappy", true),
        gameBoost = sp.getBoolean("gameBoost", true),
        quietGames = sp.getBoolean("quietGames", true),
        captureButton = sp.getBoolean("captureButton", true),
        chargeLimit = sp.getInt("chargeLimit", 95),
        gameMenu = sp.getBoolean("gameMenu", true),
        autoBackup = sp.getBoolean("autoBackup", true),
        homeMusic = sp.getBoolean("homeMusic", true),
    )

    fun save(s: Settings) {
        sp.edit()
            .putBoolean("nintendo", s.nintendoLayout)
            .putBoolean("sounds", s.sounds)
            .putBoolean("intro", s.intro)
            .putBoolean("hideBars", s.hideBarsEverywhere)
            .putString("combo", s.combo.name)
            .putString("homePerf", s.homePerf.name)
            .putString("profile", s.profileName)
            .putBoolean("boxArt", s.boxArt)
            .putBoolean("lcdFilters", s.lcdFilters)
            .putBoolean("haptics", s.haptics)
            .putBoolean("snappy", s.snappy)
            .putBoolean("gameBoost", s.gameBoost)
            .putBoolean("quietGames", s.quietGames)
            .putBoolean("captureButton", s.captureButton)
            .putInt("chargeLimit", s.chargeLimit)
            .putBoolean("gameMenu", s.gameMenu)
            .putBoolean("autoBackup", s.autoBackup)
            .putBoolean("homeMusic", s.homeMusic)
            .apply()
    }

    fun lastUsed(): Map<String, Long> = readMap("lastUsed") { it.toString().toLongOrNull() ?: 0L }
    fun markUsed(key: String, at: Long = System.currentTimeMillis()) = writeMap("lastUsed", lastUsed() + (key to at))
    fun forgetUsed(key: String) = writeMap("lastUsed", lastUsed() - key)

    fun pinned(): Set<String> = sp.getStringSet("pinned", emptySet())!!.toSet()
    fun setPinned(key: String, on: Boolean) =
        sp.edit().putStringSet("pinned", if (on) pinned() + key else pinned() - key).apply()

    fun unpinned(): Set<String> = sp.getStringSet("unpinned", emptySet())!!.toSet()
    fun setUnpinned(key: String, on: Boolean) =
        sp.edit().putStringSet("unpinned", if (on) unpinned() + key else unpinned() - key).apply()

    fun hidden(): Set<String> = sp.getStringSet("hidden", emptySet())!!.toSet()
    fun setHidden(key: String, on: Boolean) =
        sp.edit().putStringSet("hidden", if (on) hidden() + key else hidden() - key).apply()

    fun perfModes(): Map<String, PerfMode> =
        readMap("perf") { runCatching { PerfMode.valueOf(it.toString()) }.getOrDefault(PerfMode.Default) }

    fun setPerf(key: String, mode: PerfMode) =
        writeMap("perf", if (mode == PerfMode.Default) perfModes() - key else perfModes() + (key to mode))

    /** The emulator picked for each platform, only when the person changed it from the automatic choice. */
    fun players(): Map<String, String> = readMap("players") { it.toString() }
    fun setPlayer(platform: String, playerId: String) = writeMap("players", players() + (platform to playerId))

    /**
     * When Lumen first saw each game ("game:/path" -> time). Games found on the very first scan are stored as
     * 0, so only games added later count as new.
     */
    fun firstSeen(): Map<String, Long> = readMap("firstSeen") { it.toString().toLongOrNull() ?: 0L }
    fun noteSeen(keys: Collection<String>, now: Long): Map<String, Long> {
        val seen = firstSeen()
        val fresh = keys.filter { it !in seen }
        if (fresh.isEmpty()) return seen
        val stamp = if (seen.isEmpty()) 0L else now
        return (seen + fresh.associateWith { stamp }).also { writeMap("firstSeen", it) }
    }

    /** Emulator chosen for one game, which beats the system's choice ("game:/path" -> player id). */
    fun gamePlayers(): Map<String, String> = readMap("gamePlayers") { it.toString() }
    fun setGamePlayer(gameKey: String, playerId: String?) =
        writeMap("gamePlayers", if (playerId == null) gamePlayers() - gameKey else gamePlayers() + (gameKey to playerId))

    fun playTime(): Map<String, Long> = readMap("playTime") { it.toString().toLongOrNull() ?: 0L }
    fun addPlayTime(key: String, ms: Long) {
        writeMap("playTime", playTime().let { it + (key to (it[key] ?: 0L) + ms) })
        writeMap("playLog", PlayLog.add(playLog(), key, ms, java.time.LocalDate.now()))
        writeMap("playMonths", YearRecap.addMonth(playMonths(), key, ms, java.time.LocalDate.now()))
        sp.edit().putStringSet("playDays", (playDays() + java.time.LocalDate.now()).map { it.toString() }.sorted().takeLast(800).toSet()).apply()
    }

    /** Every day you've played on (kept for about two years), for the play streak. Includes the two-week log's days. */
    fun playDays(): Set<java.time.LocalDate> =
        sp.getStringSet("playDays", emptySet())!!.mapNotNull { runCatching { java.time.LocalDate.parse(it) }.getOrNull() }.toSet() + PlayLog.days(playLog())

    /** Play time per day and game for the last two weeks (see [PlayLog]). */
    fun playLog(): Map<String, Long> = readMap("playLog") { it.toString().toLongOrNull() ?: 0L }

    /** Play time per month and game for about two years (see [YearRecap]). */
    fun playMonths(): Map<String, Long> = readMap("playMonths") { it.toString().toLongOrNull() ?: 0L }

    var androidTheme: Boolean
        get() = sp.getBoolean("androidTheme", false)
        set(v) = sp.edit().putBoolean("androidTheme", v).apply()

    fun romFolders(): List<String> = sp.getStringSet("romFolders", emptySet())!!.toList().sorted()
    fun addRomFolder(path: String) = sp.edit().putStringSet("romFolders", romFolders().toSet() + path).apply()

    /** Systems Lumen has already set emulators up for, so automatic setup only runs for new ones. */
    fun setupSystems(): Set<String> = sp.getStringSet("setupSystems", emptySet())!!.toSet()
    fun addSetupSystems(ids: Collection<String>) = sp.edit().putStringSet("setupSystems", setupSystems() + ids).apply()

    /** The disc each multi-disc game starts from (0 = disc 1); only games where another disc was picked. */
    fun discChoice(): Map<String, Int> = readMap("discChoice") { it.toString().toIntOrNull() ?: 0 }
    fun setDiscChoice(m: Map<String, Int>) = writeMap("discChoice", m.filterValues { it > 0 })

    /** The Retroid controller style Lumen last saw (Xbox / Retro / Other), so hints are right from the first frame. */
    var controllerStyle: String?
        get() = sp.getString("controllerStyle", null)
        set(v) = sp.edit().putString("controllerStyle", v).apply()

    /** Each game's stick sensitivity and dead zone from the in-game menu (see StickSetting.encode); unset = Auto. */
    fun stickFor(gameKey: String): String? = readMap("stick") { it.toString() }[gameKey]
    fun setStickFor(gameKey: String, value: String) {
        val m = readMap("stick") { it.toString() }.toMutableMap()
        if (value == "a,a") m.remove(gameKey) else m[gameKey] = value
        writeMap("stick", m)
    }

    /** The Library's sort order, kept across restarts (Name when unset or unknown). */
    var sortMode: String
        get() = sp.getString("sortMode", "Name") ?: "Name"
        set(v) = sp.edit().putString("sortMode", v).apply()

    /** Which version each game with several (regions, revisions, copies) starts with (0 = the one shown). */
    fun versionChoice(): Map<String, Int> = readMap("versionChoice") { it.toString().toIntOrNull() ?: 0 }
    fun setVersionChoice(m: Map<String, Int>) = writeMap("versionChoice", m.filterValues { it > 0 })

    fun notes(): Map<String, String> = readMap("notes") { it.toString() }
    fun setNotes(notes: Map<String, String>) = writeMap("notes", notes)

    /** Names you've given games, by game key. */
    fun names(): Map<String, String> = readMap("names") { it.toString() }
    fun setNames(names: Map<String, String>) = writeMap("names", names)

    /** Your own lists of games: name to game keys (stored one key per line). */
    fun lists(): Map<String, Set<String>> = readMap("lists") { it.toString().split('\n').filter { k -> k.isNotEmpty() }.toSet() }.filterValues { it.isNotEmpty() }
    fun setLists(lists: Map<String, Set<String>>) = writeMap("lists", lists.mapValues { it.value.joinToString("\n") })

    fun finished(): Set<String> = sp.getStringSet("finished", emptySet())!!.toSet()
    /** When each game was marked finished (games finished before this was kept have no date). */
    fun finishedAt(): Map<String, Long> = readMap("finishedAt") { it.toString().toLongOrNull() ?: 0L }
    fun setFinishedAt(m: Map<String, Long>) = writeMap("finishedAt", m)
    /** Marks a game finished or not, keeping the date (used by the in-game menu, outside Lumen's screens). */
    fun setFinishedOne(key: String, on: Boolean, now: Long = System.currentTimeMillis()) {
        setFinished(if (on) finished() + key else finished() - key)
        setFinishedAt(if (on) finishedAt() + (key to now) else finishedAt() - key)
    }
    fun setFinished(keys: Set<String>) = sp.edit().putStringSet("finished", keys).apply()

    fun favorites(): Set<String> = sp.getStringSet("favorites", emptySet())!!.toSet()
    fun setFavorites(keys: Set<String>) = sp.edit().putStringSet("favorites", keys).apply()

    /** How many times the launch-screen tip has been shown (it stops after [LAUNCH_TIPS]). */
    fun tipsShown() = sp.getInt("tipsShown", 0)
    fun noteTipsShown() = sp.getInt("noteTips", 0)
    fun setNoteTipsShown(n: Int) = sp.edit().putInt("noteTips", n).apply()
    fun noteTipShown() = sp.edit().putInt("tipsShown", tipsShown() + 1).apply()

    /** Everything stored, for the copy on shared storage (see LumenData). */
    fun all(): Map<String, *> = sp.all

    /** Replaces what LumenData keeps with [values] (from the copy on shared storage); flags are left alone. */
    fun replaceAll(values: Map<String, Any>) {
        val e = sp.edit()
        sp.all.keys.filter { LumenData.keep(it) }.forEach { e.remove(it) }
        values.forEach { (k, v) ->
            when (v) {
                is String -> e.putString(k, v); is Boolean -> e.putBoolean(k, v); is Int -> e.putInt(k, v)
                is Long -> e.putLong(k, v); is Float -> e.putFloat(k, v)
                is Set<*> -> e.putStringSet(k, v.filterIsInstance<String>().toSet())
            }
        }
        e.commit()
    }

    fun flag(name: String) = sp.getBoolean("flag_$name", false)
    fun setFlag(name: String) = sp.edit().putBoolean("flag_$name", true).apply()
    fun clearFlag(name: String) = sp.edit().remove("flag_$name").apply()

    fun warmedUp(pkg: String) = sp.getBoolean("warm_$pkg", false)
    fun clearWarmedUp(pkg: String) = sp.edit().remove("warm_$pkg").apply()
    fun setWarmedUp(pkg: String) = sp.edit().putBoolean("warm_$pkg", true).apply()

    var lastReport: String
        get() = sp.getString("lastReport", "") ?: ""
        set(v) = sp.edit().putString("lastReport", v).apply()

    var lastBackup: Long
        get() = sp.getLong("lastBackup", 0L)
        set(v) = sp.edit().putLong("lastBackup", v).apply()

    var lastSeenVersion: String
        get() = sp.getString("lastSeenVersion", "")!!
        set(v) = sp.edit().putString("lastSeenVersion", v).apply()

    var autoHomeDone: Boolean
        get() = sp.getBoolean("autoHomeDone", false)
        set(v) = sp.edit().putBoolean("autoHomeDone", v).apply()

    var dismissedUpdate: String
        get() = sp.getString("dismissedUpdate", "")!!
        set(v) = sp.edit().putString("dismissedUpdate", v).apply()

    private fun <T> readMap(name: String, conv: (Any) -> T): Map<String, T> {
        val json = runCatching { JSONObject(sp.getString(name, "{}")!!) }.getOrElse { JSONObject() }
        return json.keys().asSequence().associateWith { conv(json.get(it)) }
    }

    private fun <T : Any> writeMap(name: String, map: Map<String, T>) {
        val json = JSONObject()
        map.forEach { (k, v) -> json.put(k, if (v is Enum<*>) v.name else v) }
        sp.edit().putString(name, json.toString()).apply()
    }
}
