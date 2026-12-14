package io.github.shihabxpro.rootvoice.voice

/**
 * Extracts a command from a sentence that starts with the wake phrase.
 *
 * Recognisers write the same phrase in several ways ("হেই রুট", "হে রুট",
 * "hey root"), and punctuation is unreliable, so everything is compared after
 * lowercasing and stripping punctuation.
 */
object WakeWord {

    sealed interface Match {
        /** Wake phrase plus a request, e.g. "হেই রুট টর্চ জ্বালাও". */
        data class Command(val text: String) : Match

        /** Only the wake phrase was heard; listen for the next sentence. */
        data object OnlyWake : Match

        /** No wake phrase at all. */
        data object None : Match
    }

    private val englishVariants = listOf(
        "hey rootvoice",
        "hey root voice",
        "okay rootvoice",
        "ok rootvoice",
        "hey root",
        "okay root",
        "ok root",
    )

    private val bengaliVariants = listOf(
        "হেই রুটভয়েস",
        "হে রুটভয়েস",
        "হেই রুট ভয়েস",
        "হে রুট ভয়েস",
        "রুটভয়েস",
        "রুট ভয়েস",
        "হেই রুট",
        "হে রুট",
        "এই রুট",
    )

    fun match(raw: String, wakeWord: String): Match {
        // Compare on a lowercased copy but cut the command from the original
        // string, so English app names keep their capitalisation.
        val spoken = raw.lowercase().replace(Regex("[\\u200B-\\u200D]"), "")
        if (spoken.isBlank()) return Match.None

        val custom = normalize(wakeWord)
        val variants = buildList {
            if (custom.isNotEmpty()) add(custom)
            addAll(bengaliVariants.map(::normalize))
            addAll(englishVariants.map(::normalize))
        }.filter { it.isNotEmpty() }
            .sortedByDescending { it.length }

        for (variant in variants) {
            val index = spoken.indexOf(variant)
            if (index < 0) continue
            val rest = raw.substring(index + variant.length)
                .trim(' ', ',', '.', '।', '!', '?', '-', ':', ';')
            return if (rest.length >= 2) Match.Command(rest) else Match.OnlyWake
        }
        return Match.None
    }

    private fun normalize(raw: String): String = raw
        .lowercase()
        .replace(Regex("[\\u200B-\\u200D]"), "")
        .replace(Regex("\\s+"), " ")
        .trim()
}
