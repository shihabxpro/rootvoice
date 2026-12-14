package io.github.shihabxpro.rootvoice.assistant

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import io.github.shihabxpro.rootvoice.data.SpeechLanguage
import java.util.Locale

/**
 * Speaks replies with the phone's own TTS. Bengali is preferred; if the device
 * has no Bengali voice the default voice is used rather than staying silent,
 * and the settings screen explains how to install one.
 */
class SpeechOutput(context: Context) {

    private val appContext = context.applicationContext
    private var engine: TextToSpeech? = null
    private var ready = false
    private var failed = false
    private var queued: Pair<String, SpeechLanguage>? = null

    var onSpeaking: (Boolean) -> Unit = {}

    fun speak(text: String, language: SpeechLanguage) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        if (failed) {
            onSpeaking(false)
            return
        }
        if (!ready) {
            queued = clean to language
            ensure()
            return
        }

        val tts = engine ?: run {
            onSpeaking(false)
            return
        }
        applyLanguage(tts, language)
        onSpeaking(true)
        val result = tts.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "rv-${System.nanoTime()}")
        if (result != TextToSpeech.SUCCESS) onSpeaking(false)
    }

    fun stop() {
        engine?.stop()
        onSpeaking(false)
    }

    fun release() {
        engine?.stop()
        engine?.shutdown()
        engine = null
        ready = false
    }

    private fun ensure() {
        if (engine != null) return
        engine = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ready = true
                engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = onSpeaking(true)

                    override fun onDone(utteranceId: String?) = onSpeaking(false)

                    @Deprecated("Deprecated by the platform, still called on older engines")
                    override fun onError(utteranceId: String?) = onSpeaking(false)

                    override fun onError(utteranceId: String?, errorCode: Int) = onSpeaking(false)
                })
                queued?.let { (text, language) ->
                    queued = null
                    speak(text, language)
                }
            } else {
                failed = true
                queued = null
                onSpeaking(false)
            }
        }
    }

    private fun applyLanguage(tts: TextToSpeech, language: SpeechLanguage) {
        val candidates = when (language) {
            SpeechLanguage.BANGLA -> listOf(
                Locale("bn", "BD"),
                Locale("bn", "IN"),
                Locale("bn"),
            )

            SpeechLanguage.ENGLISH -> listOf(Locale.US, Locale.UK)
        }
        val supported = candidates.firstOrNull {
            tts.isLanguageAvailable(it) >= TextToSpeech.LANG_AVAILABLE
        }
        tts.language = supported ?: Locale.getDefault()
    }
}
