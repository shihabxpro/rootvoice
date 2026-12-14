package io.github.shihabxpro.rootvoice.tts

import android.content.Context
import io.github.shihabxpro.rootvoice.data.SettingsRepository
import io.github.shihabxpro.rootvoice.data.TtsEngineChoice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Chooses who speaks. Rules, in order:
 *
 * - PIPER / ANDROID when the user pinned an engine.
 * - AUTO: Bengali text always goes to the system engine because Piper voices
 *   are Latin-script; everything else goes offline when a voice is installed.
 * - Any Piper failure in AUTO falls back to the system engine instead of
 *   leaving the reply silent.
 */
class TtsRouter(
    context: Context,
    private val settings: SettingsRepository,
    val store: PiperVoiceStore = PiperVoiceStore(context.applicationContext),
) {

    private val appContext = context.applicationContext
    private val androidEngine = AndroidTtsEngine(appContext)

    @Volatile
    private var piperEngine: PiperTtsEngine? = null

    @Volatile
    private var piperVoiceId: String? = null

    val voices: List<PiperVoice> get() = PiperCatalog.voices

    fun installedVoiceIds(): List<String> = store.installedIds()

    suspend fun speak(text: String): SpeakOutcome = withContext(Dispatchers.Default) {
        val spoken = PiperText.plain(text)
        if (spoken.isBlank()) return@withContext SpeakOutcome("none", false, null)

        val current = settings.current()
        return@withContext when (current.ttsChoice) {
            TtsEngineChoice.ANDROID -> androidEngine.speak(spoken)
            TtsEngineChoice.PIPER -> piper(spoken, current.ttsVoiceId, current.piperSpeed)
            TtsEngineChoice.AUTO -> {
                val voiceId = current.ttsVoiceId.ifBlank { PiperCatalog.default.id }
                val installed = store.files(voiceId) != null
                if (BENGALI.containsMatchIn(spoken) || !installed) {
                    androidEngine.speak(spoken)
                } else {
                    val outcome = piper(spoken, voiceId, current.piperSpeed)
                    if (outcome.ok) outcome else androidEngine.speak(spoken)
                }
            }
        }
    }

    fun stop() {
        runCatching { androidEngine.stop() }
        runCatching { piperEngine?.stop() }
    }

    suspend fun installVoice(
        voice: PiperVoice,
        onProgress: suspend (Float, String) -> Unit,
    ) = store.install(voice, onProgress)

    fun removeVoice(id: String) {
        store.remove(id)
        if (piperVoiceId == id) {
            piperEngine?.release()
            piperEngine = null
            piperVoiceId = null
        }
    }

    fun release() {
        runCatching { androidEngine.release() }
        runCatching { piperEngine?.release() }
        piperEngine = null
        piperVoiceId = null
    }

    private suspend fun piper(text: String, voiceId: String, speed: Float): SpeakOutcome {
        val files = store.files(voiceId)
            ?: return SpeakOutcome("piper", false, "Piper ভয়েস ইনস্টল করা নেই")
        val engine = synchronized(this) {
            val cached = piperEngine
            if (cached != null && piperVoiceId == voiceId) {
                cached
            } else {
                cached?.release()
                PiperTtsEngine(files, speed).also {
                    piperEngine = it
                    piperVoiceId = voiceId
                }
            }
        }
        return engine.speak(text)
    }

    private companion object {
        val BENGALI = Regex("[\\u0980-\\u09FF]")
    }
}
