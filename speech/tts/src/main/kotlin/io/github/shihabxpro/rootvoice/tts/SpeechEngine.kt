package io.github.shihabxpro.rootvoice.tts

interface SpeechEngine {
    val id: String
    suspend fun speak(text: String): SpeakOutcome
    fun stop()
    fun release()
}

data class SpeakOutcome(
    val engine: String,
    val ok: Boolean,
    val message: String? = null,
)
