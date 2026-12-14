package io.github.shihabxpro.rootvoice.llm

/**
 * Turns a model reply into something the UI can render: prose plus zero or
 * more shell snippets the user may approve.
 *
 * Only fenced blocks tagged as shell are treated as executable; a bare fence
 * with no language stays plain text, which keeps documentation replies safe.
 */
object ReplyParser {

    private val fence = Regex(
        pattern = "```(?:sh|bash|shell|console|zsh)\\s*\\r?\\n([\\s\\S]*?)```",
        option = RegexOption.IGNORE_CASE,
    )

    /** Detects any shell fence, including one the model never closed. */
    private val unterminatedFence = Regex(
        pattern = "```(?:sh|bash|shell|console|zsh)\\s*\\r?\\n([\\s\\S]*)$",
        option = RegexOption.IGNORE_CASE,
    )

    data class Parsed(
        val prose: String,
        val scripts: List<String>,
    )

    fun parse(raw: String): Parsed {
        val scripts = fence.findAll(raw)
            .mapNotNull { it.groupValues.getOrNull(1)?.trim() }
            .filter { it.isNotEmpty() }
            .toMutableList()

        var prose = fence.replace(raw, " ")

        if (scripts.isEmpty()) {
            val dangling = unterminatedFence.find(prose)
            if (dangling != null) {
                val script = dangling.groupValues[1].trim()
                if (script.isNotEmpty()) scripts += script
                prose = prose.substring(0, dangling.range.first)
            }
        }

        prose = prose
            .replace(Regex("[ \\t]+\\n"), "\n")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()

        return Parsed(prose = prose, scripts = scripts)
    }
}
