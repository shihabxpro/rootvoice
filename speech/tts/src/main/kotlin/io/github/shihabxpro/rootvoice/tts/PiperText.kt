package io.github.shihabxpro.rootvoice.tts

/**
 * Prepares assistant prose for a speech model: markdown and code make a TTS
 * engine stumble, and very long inputs make Piper's first chunk slow.
 */
object PiperText {

    private val fence = Regex("```[\\s\\S]*?```")
    private val inlineCode = Regex("`([^`]*)`")
    private val bold = Regex("(\\*\\*|__)(.*?)\\1")
    private val italic = Regex("(?<!\\*)\\*(?!\\s)([^*]+)\\*")
    private val heading = Regex("(?m)^#{1,6}\\s*")
    private val bullet = Regex("(?m)^\\s*[-*+]\\s+")
    private val link = Regex("\\[([^\\]]+)]\\([^)]*\\)")

    fun plain(text: String): String = text
        .replace(fence, " ")
        .replace(inlineCode, "$1")
        .replace(link, "$1")
        .replace(bold, "$2")
        .replace(italic, "$1")
        .replace(heading, "")
        .replace(bullet, "")
        .replace(Regex("[ \\t]{2,}"), " ")
        .replace(Regex("\\n{2,}"), "\n")
        .trim()

    fun split(text: String, maxChars: Int = 240): List<String> {
        val sentences = mutableListOf<String>()
        val current = StringBuilder()

        fun flush() {
            val piece = current.toString().trim()
            if (piece.isNotEmpty()) sentences += piece
            current.clear()
        }

        for (index in text.indices) {
            val ch = text[index]
            current.append(ch)
            val dotBoundary = ch == '.' && current.length > 2 &&
                (index + 1 == text.length || text[index + 1].isWhitespace())
            if (ch == '।' || ch == '?' || ch == '!' || ch == '\n' || dotBoundary) flush()
            if (current.length >= maxChars * 2) flush()
        }
        flush()

        val chunks = mutableListOf<String>()
        var buffer = StringBuilder()
        for (sentence in sentences) {
            if (buffer.isEmpty()) {
                buffer.append(sentence)
            } else if (buffer.length + 1 + sentence.length <= maxChars) {
                buffer.append(' ').append(sentence)
            } else {
                chunks += buffer.toString()
                buffer = StringBuilder(sentence)
            }
        }
        if (buffer.isNotEmpty()) chunks += buffer.toString()

        return chunks.flatMap { chunk ->
            if (chunk.length <= maxChars * 2) {
                listOf(chunk)
            } else {
                chunk.chunked(maxChars)
            }
        }.filter { it.isNotBlank() }
    }
}
