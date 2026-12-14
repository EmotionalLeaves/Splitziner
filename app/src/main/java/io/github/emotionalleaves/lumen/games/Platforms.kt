package io.github.emotionalleaves.lumen.games

import org.json.JSONObject

/** One way to start games of a platform: an emulator plus the `am start` style arguments it needs. */
data class Player(
    val id: String,
    val name: String,
    val pkg: String,
    val args: String,
    val kill: Boolean,
    val files: Regex?,
) {
    val isRetroArch get() = args.contains("RetroActivityFuture")
    val core: String? get() = Regex("""-e\s+LIBRETRO\s+(\S+)""").find(args)?.groupValues?.get(1)
    fun accepts(fileName: String) = files?.matches(fileName) ?: true
}

data class Platform(val id: String, val name: String, val libretro: String?, val players: List<Player>) {
    /** A short name for chips and subtitles. */
    val shortName: String get() = SHORT[id] ?: name.substringAfter(" - ").removePrefix("Nintendo ").removePrefix("Sony ")
    fun accepts(fileName: String) = players.any { it.accepts(fileName) }

    companion object {
        private val SHORT = mapOf(
            "psx" to "PlayStation", "ps2" to "PS2", "psp" to "PSP", "vita" to "PS Vita", "gc" to "GameCube",
            "wii" to "Wii", "wiiu" to "Wii U", "3ds" to "3DS", "nds" to "DS", "switch" to "Switch", "n64" to "N64",
            "snes" to "SNES", "nes" to "NES", "gba" to "GBA", "gbc" to "Game Boy Color", "gb" to "Game Boy",
            "genesis" to "Genesis", "dreamcast" to "Dreamcast", "saturn" to "Saturn", "master" to "Master System",
            "gamegear" to "Game Gear", "segacd" to "Sega CD", "sega32x" to "32X", "mame" to "Arcade", "fbneo" to "Arcade (FBNeo)",
            "tg16" to "TurboGrafx-16", "tgcd" to "TurboGrafx-CD", "neogeo" to "Neo Geo", "ngp" to "Neo Geo Pocket",
            "ngpc" to "NGP Color", "ws" to "WonderSwan", "wsc" to "WonderSwan Color", "lynx" to "Lynx", "atari2600" to "Atari 2600",
        )
    }
}

/**
 * The bundled platform list (built from Daijishou's MIT-licensed definitions by tools/build_platforms.py),
 * plus the folder names that ES-DE, EmuDeck, Daijishou and RetroArch users give each system.
 */
class Platforms(json: String) {
    val all: List<Platform> = JSONObject(json).getJSONArray("platforms").let { arr ->
        (0 until arr.length()).map { i ->
            val p = arr.getJSONObject(i)
            val players = p.getJSONArray("players").let { pa ->
                (0 until pa.length()).map { j ->
                    val o = pa.getJSONObject(j)
                    Player(
                        id = o.getString("id"), name = o.getString("name"), pkg = o.getString("pkg"),
                        args = o.getString("args"), kill = o.optBoolean("kill"),
                        files = o.optString("files").takeIf { it.isNotBlank() }?.let { runCatching { Regex(it, RegexOption.IGNORE_CASE) }.getOrNull() },
                    )
                }
            }
            Platform(p.getString("id"), p.getString("name"), p.optString("libretro").takeIf { it.isNotBlank() && it != "null" }, players)
        }
    }
    private val byId = all.associateBy { it.id }

    operator fun get(id: String) = byId[id]

    /** Which platform a ROM folder belongs to, from its name. */
    private fun norm(s: String) = s.lowercase().replace(Regex("[^a-z0-9]"), "")

    /** Full names too ("Nintendo - Game Boy Advance", "Sony PlayStation 2"), as some ROM sets name folders. */
    private val byName: Map<String, Platform> = LinkedHashMap<String, Platform>().apply {
        // Own names first, then libretro names; the first platform to claim a name keeps it (SNES before SNES MSU-1).
        all.forEach { putIfAbsent(norm(it.name), it) }
        all.forEach { p -> p.libretro?.let { putIfAbsent(norm(it), p) } }
    }

    fun forFolder(folder: String): Platform? {
        val key = norm(folder)
        return byId[ALIASES[key] ?: key] ?: byName[key]
    }

    companion object {
        /** Folder names (lowercase, letters and digits only) used by other frontends, mapped to platform ids. */
        val ALIASES = mapOf(
            "n3ds" to "3ds", "nintendo3ds" to "3ds", "3ds" to "3ds",
            "megadrive" to "genesis", "md" to "genesis", "segagenesis" to "genesis", "genesis" to "genesis",
            "mastersystem" to "master", "sms" to "master", "megacd" to "segacd", "segacd" to "segacd", "32x" to "sega32x",
            "pcengine" to "tg16", "pce" to "tg16", "turbografx16" to "tg16", "pcenginecd" to "tgcd", "turbografxcd" to "tgcd",
            "psvita" to "vita", "playstation" to "psx", "ps1" to "psx", "playstation1" to "psx", "playstation2" to "ps2",
            "playstationportable" to "psp", "gamecube" to "gc", "ngc" to "gc", "nintendogamecube" to "gc", "nintendowii" to "wii",
            "nintendods" to "nds", "ds" to "nds", "nintendo64" to "n64", "supernintendo" to "snes", "sfc" to "snes",
            "superfamicom" to "snes", "famicom" to "nes", "fc" to "nes", "gameboy" to "gb", "gameboycolor" to "gbc",
            "gameboyadvance" to "gba", "nintendoswitch" to "switch", "ns" to "switch", "yuzu" to "switch",
            "arcade" to "mame", "mame2003" to "mame", "mameplus" to "mame", "finalburnneo" to "fbneo", "fba" to "fbneo",
            "dc" to "dreamcast", "segadreamcast" to "dreamcast", "segasaturn" to "saturn", "atarilynx" to "lynx",
            "wonderswan" to "ws", "wonderswancolor" to "wsc", "wswan" to "ws", "wswanc" to "wsc", "colecovision" to "coleco",
            "sg1000" to "sg1000", "neogeopocket" to "ngp", "neogeopocketcolor" to "ngpc", "virtualboy" to "virtualboy",
            "vb" to "virtualboy", "gameandwatch" to "gw", "pokemonmini" to "pokemini", "amstradcpc" to "cpc",
            "zxspectrum" to "zxspectrum", "c64" to "c64", "commodore64" to "c64", "msx" to "msx", "msx2" to "msx",
            // Names used by No-Intro/Redump sets, RetroArch playlists and other frontends.
            "segamegadrive" to "genesis", "segamegadrivegenesis" to "genesis", "megadrivegenesis" to "genesis", "segamastersystem" to "master",
            "segamastersystemmarkiii" to "master", "segagamegear" to "gamegear", "gg" to "gamegear", "segamegacd" to "segacd",
            "segamegacdsegacd" to "segacd", "sega32x" to "sega32x", "segasg1000" to "sg1000",
            "nintendoentertainmentsystem" to "nes", "supernintendoentertainmentsystem" to "snes", "snesna" to "snes",
            "nintendogameboy" to "gb", "nintendogameboycolor" to "gbc", "nintendogameboyadvance" to "gba", "sgb" to "gb",
            "nintendonintendo64" to "n64", "n64dd" to "n64", "nintendonintendods" to "nds", "nintendonintendo3ds" to "3ds",
            "nintendowiiu" to "wiiu", "nintendofamilycomputerdisksystem" to "fds", "famicomdisksystem" to "fds",
            "sonyplaystation" to "psx", "sonyplaystation2" to "ps2", "sonyplaystationportable" to "psp", "sonypsp" to "psp",
            "psx1" to "psx", "psone" to "psx", "playstationvita" to "vita", "sonyplaystation3" to "ps3", "playstation3" to "ps3",
            "turbografx" to "tg16", "tg16" to "tg16", "tgcd" to "tgcd", "pcenginesupergrafx" to "supergrafx", "necpcengineturbografx16" to "tg16",
            "neogeoaes" to "neogeo", "neogeomvs" to "neogeo", "snkneogeo" to "neogeo", "snkneogeocd" to "neogeocd",
            "snkneogeopocket" to "ngp", "snkneogeopocketcolor" to "ngpc", "atarijaguar" to "jaguar", "2600" to "atari2600",
            "7800" to "atari7800", "5200" to "atari5200", "bandaiwonderswan" to "ws", "bandaiwonderswancolor" to "wsc",
            "segasaturn" to "saturn", "segadreamcast" to "dreamcast", "the3docompany3do" to "3do", "3do" to "3do",
        )
    }
}
