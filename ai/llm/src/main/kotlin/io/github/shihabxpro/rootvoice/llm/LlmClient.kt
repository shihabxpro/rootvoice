package io.github.shihabxpro.rootvoice.llm

data class ChatMessage(
    val role: Role,
    val content: String,
) {
    enum class Role(val wire: String) {
        USER("user"),
        ASSISTANT("assistant"),
    }
}

interface LlmClient {
    /** Short human label for the status strip, e.g. "Groq · llama-3.3-70b". */
    val label: String

    suspend fun complete(messages: List<ChatMessage>, systemPrompt: String): String
}

class LlmException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
