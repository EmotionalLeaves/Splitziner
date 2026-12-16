package io.github.emotionalleaves.lumen.data

import io.github.emotionalleaves.lumen.root.Root
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class Backup(val path: String, val time: Long, val bytes: Long)

/**
 * Backs up every emulator's saves into one .tar.gz in Lumen/Backups, and restores them. Root, because
 * most emulators keep saves in their own Android/data folders that no other app can read.
 */
object Backups {
    const val DIR = "/storage/emulated/0/Lumen/Backups"
    /** How many backups to keep; older ones are removed after a new one is made. */
    const val KEEP = 5

    /** Where emulators keep saves and save states (folders that don't exist are skipped). */
    val LOCATIONS = listOf(
        "Android/data/com.retroarch.aarch64/files/saves", "Android/data/com.retroarch.aarch64/files/states",
        "Android/data/com.retroarch/files/saves", "Android/data/com.retroarch/files/states",
        "RetroArch/saves", "RetroArch/states",
        "Android/data/org.dolphinemu.dolphinemu/files/GC", "Android/data/org.dolphinemu.dolphinemu/files/Wii/title",
        "Android/data/org.dolphinemu.dolphinemu/files/StateSaves",
        "PSP/SAVEDATA", "PSP/PPSSPP_STATE", "Android/data/org.ppsspp.ppsspp/files/PSP/SAVEDATA", "Android/data/org.ppsspp.ppsspp/files/PSP/PPSSPP_STATE",
        "Android/data/com.github.stenzek.duckstation/files/memcards", "Android/data/com.github.stenzek.duckstation/files/savestates",
        "Android/data/xyz.aethersx2.android/files/memcards", "Android/data/xyz.aethersx2.android/files/sstates",
        "Android/data/org.azahar_emu.azahar/files/sdmc", "Android/data/org.azahar_emu.azahar/files/states",
        "Android/data/io.github.lime3ds.android/files/sdmc", "Android/data/io.github.lime3ds.android/files/states",
        "Android/data/dev.eden.eden_emulator/files/nand/user/save", "Android/data/me.magnum.melonds/files",
        // Lumen's own play time, notes, lists and settings (written just before each backup).
        LumenData.BACKUP_PATH,
    )

    /** Save files RetroArch and others keep next to the ROMs themselves. */
    val SAVE_PATTERNS = listOf("*.srm", "*.sav", "*.state", "*.state[0-9]*", "*.dsv", "*.mcr", "*.rtc")

    fun list(): List<Backup> = File(DIR).listFiles()?.filter { it.isFile && it.name.endsWith(".tar.gz") }
        ?.map { Backup(it.absolutePath, it.lastModified(), it.length()) }?.sortedByDescending { it.time } ?: emptyList()

    fun name(now: Long = System.currentTimeMillis()) = "saves-" + SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US).format(Date(now)) + ".tar.gz"

    /** The shell command that makes a backup. Paths are relative to internal storage's real location. */
    fun backupCommand(out: String, romDirs: List<String>): String {
        val base = "/data/media/0"
        val list = "$DIR/.files"
        val locs = LOCATIONS.joinToString(" ") { "'$it'" }
        val finds = if (romDirs.isEmpty()) "" else {
            val names = SAVE_PATTERNS.joinToString(" -o ") { "-iname '$it'" }
            // Folder names can contain quotes ("Jade's games"): escape them for the shell.
            romDirs.joinToString("; ") { d -> "find '${d.removePrefix("/storage/emulated/0/").replace("'", "'\\''")}' -type f \\( $names \\) 2>/dev/null" }
        }
        return "mkdir -p '$DIR' && cd $base && { for p in $locs; do [ -e \"\$p\" ] && echo \"\$p\"; done; $finds; } > '$list'; " +
            "[ -s '$list' ] || { rm -f '$list'; echo NOTHING; exit 3; }; tar -czf '$out' -T '$list' && rm -f '$list'"
    }

    /** Makes a backup now. Returns the new backup, or null with a reason. */
    fun backUp(romDirs: List<String>): Pair<Backup?, String> {
        if (!Root.available()) return null to "Needs root"
        val out = "$DIR/${name()}"
        val r = Root.run(backupCommand(out, romDirs), 300)
        if (r.out.contains("NOTHING")) return null to "No saves found yet"
        if (!r.ok) return null to "Backup failed: ${r.out.take(80)}"
        // Lumen must be able to see the file it made: hand it over to Lumen's own user.
        Root.run("chmod 666 '$out'")
        list().drop(KEEP).forEach { Root.run("rm -f '${it.path}'") }
        return list().firstOrNull { it.path == out } to "Backed up"
    }

    /** Puts the saves from a backup back where they came from, replacing what's there now. */
    fun restore(path: String): Boolean = Root.available() && Root.run(restoreCommand(path), 300).ok

    /**
     * Extracts as root, then gives every restored file back to the owner of the folder it belongs to
     * (each emulator's own Android/data folder, or shared storage), so the emulators can read their saves.
     */
    fun restoreCommand(path: String) = "cd /data/media/0 && tar -xzf '$path' && tar -tzf '$path' | cut -d/ -f1-3 | sort -u | while read p; do " +
        "case \"\$p\" in Android/data/*) d=\$(echo \"\$p\" | cut -d/ -f1-3) ;; *) d=. ;; esac; " +
        "u=\$(stat -c %u \"\$d\"); g=\$(stat -c %g \"\$d\"); " +
        // A folder the restore itself created belongs to root: give it to the app that owns it instead.
        "if [ \"\$u\" = 0 ] && [ \"\$d\" != . ]; then k=\$(stat -c %u \"/data/data/\${d##*/}\" 2>/dev/null) && [ -n \"\$k\" ] && u=\$k && g=\$k; fi; " +
        "chown -R \$u:\$g \"\$p\" 2>/dev/null; done; " +
        "restorecon -R /data/media/0/Android/data 2>/dev/null; true"

    fun delete(path: String) { if (!File(path).delete()) Root.run("rm -f '$path'") }
}
