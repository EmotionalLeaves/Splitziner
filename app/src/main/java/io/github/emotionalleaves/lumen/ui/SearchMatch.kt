package io.github.emotionalleaves.lumen.ui

import java.text.Normalizer

/**
 * Forgiving search: words in any order, partial words, no punctuation or accents needed, and initials
 * ("smw" finds Super Mario World). Higher scores rank first; 0 means no match.
 */
object SearchMatch {
    private val SMALL = setOf("the", "of", "a", "an", "and", "to", "in", "on")

    fun norm(s: String): String = Normalizer.normalize(s, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")      // é -> e (Pokémon -> pokemon)
        .lowercase()
        .replace("&", " and ")
        .replace(Regex("[^a-z0-9]+"), " ")
        .trim()

    private fun words(s: String) = norm(s).split(' ').filter { it.isNotEmpty() }

    /** How well [query] matches [text] (and, more weakly, [extra] such as a description or synonyms). */
    fun score(query: String, text: String, extra: String = ""): Int {
        val q = norm(query)
        if (q.isEmpty()) return 0
        val t = norm(text)
        val tw = words(text)
        val qw = q.split(' ').filter { it.isNotEmpty() }
        var best = 0
        if (t == q) best = 1000
        else if (t.startsWith(q)) best = 900
        else if (tw.any { it.startsWith(q) }) best = 800
        // every query word starts some word of the name, in any order ("zelda link")
        if (qw.size > 1 && qw.all { w -> tw.any { it.startsWith(w) } }) best = maxOf(best, 760)
        if (t.contains(q)) best = maxOf(best, 600)
        // initials: "smw" -> Super Mario World, "loz" -> Legend of Zelda
        if (q.length >= 2 && !q.contains(' ')) {
            val all = tw.mapNotNull { it.firstOrNull() }.joinToString("")
            val big = tw.filter { it !in SMALL }.mapNotNull { it.firstOrNull() }.joinToString("")
            if (all.startsWith(q) || big.startsWith(q)) best = maxOf(best, 700)
        }
        if (best == 0 && extra.isNotBlank()) {
            val e = norm(extra); val ew = words(extra)
            if (qw.all { w -> ew.any { it.startsWith(w) } }) best = 400
            else if (e.contains(q)) best = 300
        }
        // a little bonus for short names, so "Wi-Fi" beats "Wi-Fi calling settings help"
        return if (best == 0) 0 else best + (40 - t.length.coerceAtMost(40))
    }
}
