package io.github.shihabxpro.rootvoice.tts

import android.content.Context
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

/**
 * The always-present engine: whatever TTS the phone ships with. Used for
 * Bengali (Piper has no Bengali voice) and as the fallback whenever the
 * offline engine is not installed or fails to load.
 */
class AndroidTtsEngine(context: Context) : SpeechEngine {

    override val id: String = "android"

    private val appContext = context.applicationContext
    private var engine: TextToSpeech? = null
    private val ready = CompletableDeferred<Boolean>()

    init {
        engine = TextToSpeech(appContext) { status ->
            if (!ready.isCompleted) ready.complete(status == TextToSpeech.SUCCESS)
        }
    }

    override suspend fun speak(text: String): SpeakOutcome {
        val ok = withTimeoutOrNull(8_000) { ready.await() } ?: false
        val tts = engine
        if (!ok || tts == null) {
            return SpeakOutcome(id, false, "এই ফোনে Android TTS চালু হয়নি")
        }

        val bengali = BENGALI.containsMatchIn(text)
        val preferred = if (bengali) Locale.forLanguageTag("bn-BD") else Locale.US

        val availability = tts.isLanguageAvailable(preferred)
        if (availability == TextToSpeech.LANG_MISSING_DATA || availability == TextToSpeech.LANG_NOT_SUPPORTED) {
            val fallback = if (bengali) Locale.forLanguageTag("bn-IN") else Locale.UK
            val second = tts.isLanguageAvailable(fallback)
            if (second == TextToSpeech.LANG_MISSING_DATA || second == TextToSpeech.LANG_NOT_SUPPORTED) {
                return SpeakOutcome(id, false, "ফোনে ${preferred.displayLanguage} কণ্ঠ নেই")
            }
            tts.language = fallback
        } else {
            tts.language = preferred
        }

        tts.setSpeechRate(1.0f)
        val queued = tts.speak(
            text.take(3_000),
            TextToSpeech.QUEUE_FLUSH,
            null,
            "rootvoice-${System.currentTimeMillis()}",
        )
        return if (queued == TextToSpeech.SUCCESS) {
            SpeakOutcome(id, true, null)
        } else {
            SpeakOutcome(id, false, "TTS অনুরোধ গ্রহণ করেনি")
        }
    }

    override fun stop() {
        runCatching { engine?.stop() }
    }

    override fun release() {
        runCatching { engine?.stop() }
        runCatching { engine?.shutdown() }
        engine = null
    }

    private companion object {
        val BENGALI = Regex("[\\u0980-\\u09FF]")
    }
}
