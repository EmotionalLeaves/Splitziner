package io.github.emotionalleaves.lumen.games

import java.text.Normalizer

/**
 * Which well-known series a game belongs to ("Pokémon", "Mario", "Zelda"…), worked out from its title alone,
 * so it works offline and on any ROM set. The list is hand-made on purpose: guessing series from shared words
 * puts "Super Mario World" next to "Super Metroid" and "Final Fight" next to "Final Fantasy".
 *
 * Order matters: the first match wins, so spin-offs that carry another hero's name come first
 * ("Yoshi's Island: Super Mario World 2" is a Yoshi game, "Mario vs. Donkey Kong" a Mario one).
 */
object Series {
    private val LIST: List<Pair<String, Regex>> = listOf(
        "Super Smash Bros." to "smash bros",
        "Yoshi" to "yoshi",
        "Wario" to "wario",
        "Mario" to "mario|luigi",
        "Donkey Kong" to "donkey kong|diddy kong",
        "Pokémon" to "pokemon|pikachu",
        "Zelda" to "zelda",
        "Metroid" to "metroid",
        "Kirby" to "kirby",
        "Star Fox" to "star ?fox",
        "F-Zero" to "f ?zero",
        "Fire Emblem" to "fire emblem",
        "Pikmin" to "pikmin",
        "Animal Crossing" to "animal crossing|doubutsu no mori",
        "Golden Sun" to "golden sun",
        "Advance Wars" to "advance wars|famicom wars",
        "Mother" to "earthbound|mother [123]",
        "Kid Icarus" to "kid icarus",
        "Mega Man" to "mega ?man|rockman",
        "Castlevania" to "castlevania|akumajou dracula",
        "Contra" to "contra",
        "Metal Gear" to "metal gear",
        "Silent Hill" to "silent hill",
        "Sonic" to "sonic",
        "Streets of Rage" to "streets of rage|bare knuckle",
        "Phantasy Star" to "phantasy star",
        "Shinobi" to "shinobi",
        "Final Fantasy" to "final fantasy",
        "Dragon Quest" to "dragon quest|dragon warrior",
        "Kingdom Hearts" to "kingdom hearts",
        "Chrono" to "chrono trigger|chrono cross",
        "Mana" to "seiken densetsu|(secret|trials|legend|sword|children|dawn|heroes) of mana",
        "Star Ocean" to "star ocean",
        "Breath of Fire" to "breath of fire",
        "Suikoden" to "suikoden|genso suikoden",
        "Wild Arms" to "wild arms",
        "Tales of" to "tales of (the abyss|the world|symphonia|phantasia|destiny|eternia|legendia|vesperia|graces|xillia|berseria|zestiria|arise|hearts|innocence|rebirth|the tempest|vs)",
        "Megami Tensei" to "megami tensei|persona",
        "Xeno" to "xenogears|xenosaga|xenoblade",
        "Monster Hunter" to "monster hunter",
        "Ace Attorney" to "ace attorney|phoenix wright|gyakuten saiban|apollo justice",
        "Professor Layton" to "layton",
        "Harvest Moon" to "harvest moon|story of seasons|bokujou monogatari",
        "Street Fighter" to "street fighter",
        "Final Fight" to "final fight",
        "Darkstalkers" to "darkstalkers|vampire savior|vampire hunter",
        "Mortal Kombat" to "mortal kombat",
        "Tekken" to "tekken",
        "King of Fighters" to "king of fighters",
        "Metal Slug" to "metal slug",
        "Samurai Shodown" to "samurai shodown|samurai spirits",
        "Fatal Fury" to "fatal fury|garou densetsu",
        "Resident Evil" to "resident evil|biohazard",
        "Crash Bandicoot" to "crash (bandicoot|team|bash|nitro|twinsanity|of the titans|tag team|boom bang|purple)",
        "Spyro" to "spyro",
        "Ratchet & Clank" to "ratchet",
        "Jak and Daxter" to "jak (and|ii|3|x)|daxter",
        "Sly Cooper" to "sly (cooper|2|3|raccoon)",
        "Ape Escape" to "ape escape|saru get",
        "God of War" to "god of war",
        "Gran Turismo" to "gran turismo",
        "Ridge Racer" to "ridge racer",
        "Twisted Metal" to "twisted metal",
        "Wipeout" to "wipe ?out",
        "Tony Hawk" to "tony hawk",
        "Grand Theft Auto" to "grand theft auto",
        "Need for Speed" to "need for speed",
        "Tomb Raider" to "tomb raider|lara croft",
        "Prince of Persia" to "prince of persia",
        "Splinter Cell" to "splinter cell",
        "Spider-Man" to "spider ?man",
        "Batman" to "batman",
        "Star Wars" to "star wars",
        "Teenage Mutant Ninja Turtles" to "teenage mutant|tmnt",
        "LEGO" to "lego",
        "Dragon Ball" to "dragon ?ball",
        "Naruto" to "naruto",
        "Digimon" to "digimon",
        "Yu-Gi-Oh!" to "yu ?gi ?oh",
        "Banjo-Kazooie" to "banjo",
        "Rayman" to "rayman",
        "Klonoa" to "klonoa",
        "Bomberman" to "bomberman",
        "Pac-Man" to "pac ?man",
        "Tetris" to "tetris",
        "Bubble Bobble" to "bubble bobble|puzzle bobble|bust a move",
        "Double Dragon" to "double dragon",
        "Ninja Gaiden" to "ninja gaiden|ninja ryukenden",
        "Doom" to "doom",
        "Shining" to "shining (force|in the darkness|tears|soul|wind|hearts|ark)",
        "Disgaea" to "disgaea",
        "Atelier" to "atelier",
        "FIFA" to "fifa",
        "Madden NFL" to "madden",
    ).map { (name, words) -> name to Regex("(?:^| )(?:$words)s?(?:$| )") }

    /** The series a title belongs to, or null. Bracketed tags like "(USA)" are ignored. */
    fun of(title: String): String? {
        val t = normalize(title)
        if (t.isEmpty()) return null
        return LIST.firstOrNull { it.second.containsMatchIn(t) }?.first
    }

    /** Lowercase words with accents, punctuation and bracketed tags dropped: "Pokémon - FireRed (USA)" → "pokemon firered". */
    fun normalize(title: String): String {
        val noTags = title.replace(Regex("[(\\[][^)\\]]*[)\\]]"), " ")
        return Normalizer.normalize(noTags, Normalizer.Form.NFKD).replace(Regex("\\p{M}+"), "").lowercase()
            .replace("&", " and ").replace("'", "").replace(Regex("[^a-z0-9]+"), " ").trim()
    }

    /** Series shown as their own Library tabs: the biggest ones, so the tab row stays short. */
    const val TAB_LIMIT = 6

    /** A series needs this many games before it earns a tab; smaller ones are still found by search. */
    const val TAB_MIN_GAMES = 4

    /** The series worth a tab, biggest first (ties by name), from each game's series. */
    fun tabs(seriesOfGames: List<String?>): List<Pair<String, Int>> =
        seriesOfGames.filterNotNull().groupingBy { it }.eachCount()
            .filter { it.value >= TAB_MIN_GAMES }
            .entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(TAB_LIMIT).map { it.key to it.value }
}
