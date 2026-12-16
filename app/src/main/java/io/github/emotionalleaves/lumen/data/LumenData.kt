package io.github.emotionalleaves.lumen.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * A copy of Lumen's own data (play time, favorites, notes, lists, names, finished games, settings) in a plain
 * file on shared storage. It goes into every saves backup, and it outlives Lumen itself: after a reinstall
 * (or a new signing key, or a wiped app), Lumen finds the file and puts everything back.
 */
object LumenData {
    const val PATH = "/storage/emulated/0/Lumen/lumen-data.json"
    /** The same file, as the saves backup lists it (relative to internal storage). */
    const val BACKUP_PATH = "Lumen/lumen-data.json"
    const val VERSION = 1

    /**
     * Left out: what only makes sense on this install right now (the running game, a sleep timer) and the
     * one-time "done" flags (cores installed, emulators set up), which should run again on a fresh install.
     */
    fun keep(key: String) = !key.startsWith("np_") && key != "sleep_at" && key != "dismissedUpdate" && !key.startsWith("flag_")

    /** Turns the preferences into the file's text. Only the kinds SharedPreferences can hold are written. */
    fun export(all: Map<String, *>, now: Long): String {
        val prefs = JSONObject()
        all.toSortedMap().forEach { (k, v) ->
            if (!keep(k)) return@forEach
            val e = when (v) {
                is String -> JSONObject().put("t", "s").put("v", v)
                is Boolean -> JSONObject().put("t", "b").put("v", v)
                is Int -> JSONObject().put("t", "i").put("v", v)
                is Long -> JSONObject().put("t", "l").put("v", v)
                is Float -> JSONObject().put("t", "f").put("v", v.toDouble())
                is Set<*> -> JSONObject().put("t", "set").put("v", JSONArray(v.filterIsInstance<String>().sorted()))
                else -> null
            }
            if (e != null) prefs.put(k, e)
        }
        return JSONObject().put("lumen", VERSION).put("saved", now).put("prefs", prefs).toString()
    }

    /** Reads the file's text back into typed values, or null if it isn't a Lumen data file. Bad entries are skipped. */
    fun import(text: String): Map<String, Any>? {
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return null
        if (root.optInt("lumen", 0) < 1) return null
        val prefs = root.optJSONObject("prefs") ?: return null
        val out = LinkedHashMap<String, Any>()
        prefs.keys().forEach { k ->
            if (!keep(k)) return@forEach
            val e = prefs.optJSONObject(k) ?: return@forEach
            val v: Any? = runCatching {
                when (e.getString("t")) {
                    "s" -> e.getString("v")
                    "b" -> e.getBoolean("v")
                    "i" -> e.getInt("v")
                    "l" -> e.getLong("v")
                    "f" -> e.getDouble("v").toFloat()
                    "set" -> e.getJSONArray("v").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }
                    else -> null
                }
            }.getOrNull()
            if (v != null) out[k] = v
        }
        return out
    }

    /** When the file was saved (0 if unknown), for "your data from 3 days ago". */
    fun savedAt(text: String): Long = runCatching { JSONObject(text).optLong("saved", 0L) }.getOrDefault(0L)

    /** Whether these preferences hold anything worth bringing back (a fresh install has none of it). */
    fun hasHistory(prefs: Map<String, *>) = listOf("playTime", "lastUsed", "favorites", "notes", "lists", "finished").any { k ->
        when (val v = prefs[k]) { is String -> v.length > 2; is Set<*> -> v.isNotEmpty(); null -> false; else -> true }
    }
}
