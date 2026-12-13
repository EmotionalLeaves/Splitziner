package io.github.emotionalleaves.lumen.games

import io.github.emotionalleaves.lumen.root.Root
import java.io.File

/**
 * A BIOS a system needs. Any one of [files] is enough (they're regional or alternative dumps).
 * [required] false means the emulator works without it but it helps (accuracy, boot animation).
 */
data class BiosReq(val platform: String, val label: String, val files: List<String>, val required: Boolean = true)

data class BiosStatus(val req: BiosReq, val found: String?)

/** The common BIOS files RetroArch's cores look for, by the exact names they expect. */
object Bios {
    /** Lumen's RetroArch looks here (set in Lumen's RetroArch settings), so Lumen can manage it without root. */
    const val SYSTEM_DIR = "/storage/emulated/0/Lumen/system"

    val REQUIREMENTS = listOf(
        BiosReq("psx", "PlayStation BIOS", listOf("scph5501.bin", "scph5500.bin", "scph5502.bin", "scph1001.bin", "scph7001.bin", "scph101.bin", "psxonpsp660.bin")),
        BiosReq("segacd", "Sega CD BIOS", listOf("bios_CD_U.bin", "bios_CD_E.bin", "bios_CD_J.bin")),
        BiosReq("saturn", "Saturn BIOS", listOf("sega_101.bin", "mpr-17933.bin", "saturn_bios.bin")),
        BiosReq("dreamcast", "Dreamcast BIOS", listOf("dc/dc_boot.bin"), required = false),
        BiosReq("dreamcast", "Dreamcast flash", listOf("dc/dc_flash.bin"), required = false),
        BiosReq("tgcd", "TurboGrafx-CD system card", listOf("syscard3.pce", "syscard2.pce", "syscard1.pce")),
        BiosReq("3do", "3DO BIOS", listOf("panafz10.bin", "panafz1.bin", "goldstar.bin", "sanyotry.bin")),
        BiosReq("fds", "Famicom Disk System BIOS", listOf("disksys.rom")),
        BiosReq("lynx", "Lynx boot ROM", listOf("lynxboot.img")),
        BiosReq("pcfx", "PC-FX BIOS", listOf("pcfx.rom")),
        BiosReq("atari5200", "Atari 5200 BIOS", listOf("5200.rom")),
        BiosReq("coleco", "ColecoVision BIOS", listOf("colecovision.rom")),
        BiosReq("intellivision", "Intellivision Exec", listOf("exec.bin")),
        BiosReq("intellivision", "Intellivision GROM", listOf("grom.bin")),
        BiosReq("neogeo", "Neo Geo BIOS", listOf("neogeo.zip")),
        BiosReq("gba", "Game Boy Advance BIOS", listOf("gba_bios.bin"), required = false),
        BiosReq("nds", "DS ARM7 BIOS", listOf("bios7.bin"), required = false),
        BiosReq("nds", "DS ARM9 BIOS", listOf("bios9.bin"), required = false),
        BiosReq("nds", "DS firmware", listOf("firmware.bin"), required = false),
    )

    fun forSystems(systems: Set<String>) = REQUIREMENTS.filter { it.platform in systems }

    /** Which requirements are already in the system folder. */
    fun check(reqs: List<BiosReq>, systemDir: File = File(SYSTEM_DIR)): List<BiosStatus> = reqs.map { r ->
        BiosStatus(r, r.files.firstOrNull { name -> File(systemDir, name).isFile || caseInsensitive(systemDir, name) != null })
    }

    private fun caseInsensitive(dir: File, rel: String): File? {
        val parent = File(dir, rel).parentFile ?: return null
        return parent.listFiles()?.firstOrNull { it.name.equals(rel.substringAfterLast('/'), true) && it.isFile }
    }

    /**
     * Looks everywhere for missing BIOS files by name: all storage (and, with root, emulators' own folders
     * that are otherwise hidden) and copies each one into the system folder. Returns how many were added.
     */
    fun findAndInstall(missing: List<BiosReq>, roots: List<File>, useRoot: Boolean, systemDir: File = File(SYSTEM_DIR)): Int {
        val wanted = missing.flatMap { it.files }.associateBy { it.substringAfterLast('/').lowercase() }
        if (wanted.isEmpty()) return 0
        val found = HashMap<String, File>()
        // Plain search of shared storage (Lumen has file access).
        val queue = ArrayDeque(roots.map { it to 0 }); var visited = 0
        while (queue.isNotEmpty() && visited < 12000 && found.size < wanted.size) {
            val (dir, depth) = queue.removeFirst(); visited++
            val entries = dir.listFiles() ?: continue
            for (f in entries) {
                if (f.isFile) wanted[f.name.lowercase()]?.let { rel -> if (rel !in found && f.length() > 0) found[rel] = f }
                else if (depth < 7 && !f.name.startsWith(".") && f.name != "Android" && !f.absolutePath.startsWith(systemDir.absolutePath)) queue.addLast(f to depth + 1)
            }
        }
        // Emulator folders under Android/data need root to see.
        if (useRoot && found.size < wanted.size) {
            val names = wanted.keys.filter { k -> found.keys.none { it.substringAfterLast('/').lowercase() == k } }
            if (names.isNotEmpty()) {
                val expr = names.joinToString(" -o ") { "-iname '${it}'" }
                val hits = Root.run("find /storage/emulated/0/Android/data /data/media/0/Android/data -maxdepth 6 -type f \\( $expr \\) 2>/dev/null | head -50", 30).out.lines().filter { it.isNotBlank() }
                val tmp = File(systemDir, ".incoming").apply { mkdirs() }
                for (h in hits) {
                    val rel = wanted[h.substringAfterLast('/').lowercase()] ?: continue
                    if (rel in found) continue
                    val dest = File(tmp, rel.substringAfterLast('/'))
                    dest.writeBytes(ByteArray(0)) // created by Lumen so it keeps Lumen's ownership; root fills it
                    if (Root.run("cat '$h' > '${dest.absolutePath}'").ok && dest.length() > 0) found[rel] = dest
                }
            }
        }
        var added = 0
        for ((rel, src) in found) {
            val dest = File(systemDir, rel)
            if (dest.isFile) continue
            runCatching { dest.parentFile?.mkdirs(); src.copyTo(dest, overwrite = false); added++ }
        }
        File(systemDir, ".incoming").deleteRecursively()
        return added
    }
}
