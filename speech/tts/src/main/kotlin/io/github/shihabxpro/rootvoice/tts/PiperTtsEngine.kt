package io.github.shihabxpro.rootvoice.tts

import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * On-device Piper/VITS synthesis through sherpa-onnx.
 *
 * The native engine is expensive to construct, so it is built once and reused;
 * `release()` exists because the UI lets the user switch voices at runtime.
 */
class PiperTtsEngine(
    private val files: PiperVoiceFiles,
    private val speed: Float,
) : SpeechEngine {

    override val id: String = "piper"

    private val player = FloatPcmPlayer()

    @Volatile
    private var engine: OfflineTts? = null

    override suspend fun speak(text: String): SpeakOutcome = withContext(Dispatchers.IO) {
        val chunks = PiperText.split(PiperText.plain(text))
        if (chunks.isEmpty()) return@withContext SpeakOutcome(id, false, "পড়ার মতো লেখা নেই")

        try {
            val tts = engine()
            for (chunk in chunks) {
                val audio = tts.generate(chunk, 0, speed.coerceIn(0.5f, 2.0f))
                if (audio.samples.isEmpty()) continue
                player.play(audio.samples, audio.sampleRate)
            }
            SpeakOutcome(id, true, null)
        } catch (t: Throwable) {
            SpeakOutcome(id, false, "Piper: ${t.message ?: t.javaClass.simpleName}")
        }
    }

    override fun stop() {
        player.stop()
    }

    override fun release() {
        player.stop()
        synchronized(this) {
            runCatching { engine?.release() }
            engine = null
        }
    }

    private fun engine(): OfflineTts = synchronized(this) {
        engine?.let { return it }
        val config = OfflineTtsConfig(
            model = OfflineTtsModelConfig(
                vits = OfflineTtsVitsModelConfig(
                    model = files.model.absolutePath,
                    tokens = files.tokens.absolutePath,
                    lexicon = files.lexicon?.absolutePath.orEmpty(),
                ),
                numThreads = 2,
                debug = false,
                provider = "cpu",
            ),
            maxNumSentences = 1,
            silenceScale = 0.2f,
        )
        val created = OfflineTts(config = config)
        engine = created
        created
    }
}
