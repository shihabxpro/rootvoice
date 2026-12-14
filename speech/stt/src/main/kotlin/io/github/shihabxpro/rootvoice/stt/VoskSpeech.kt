package io.github.shihabxpro.rootvoice.stt

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.vosk.LibVosk
import org.vosk.LogLevel
import org.vosk.Recognizer

/**
 * Microphone to text, entirely on device.
 *
 * Audio is read as 16 kHz mono PCM, fed to Vosk in small blocks, and both
 * partial and final hypotheses are surfaced so the composer can show live
 * text instead of a spinner.
 */
class VoskSpeech(
    private val context: Context,
    private val models: VoskModelManager,
) {

    @Volatile
    private var job: Job? = null

    val isListening: Boolean
        get() = job?.isActive == true

    fun hasPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun start(
        scope: CoroutineScope,
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onError: (String) -> Unit,
    ) {
        if (isListening) return
        if (!hasPermission()) {
            onError("মাইক্রোফোনের অনুমতি নেই")
            return
        }

        job = scope.launch(Dispatchers.IO) {
            var recorder: AudioRecord? = null
            var recognizer: Recognizer? = null
            try {
                val model = models.model()
                LibVosk.setLogLevel(LogLevel.WARNINGS)
                recognizer = Recognizer(model, SAMPLE_RATE.toFloat())

                val minBuffer = AudioRecord.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                )
                if (minBuffer <= 0) throw IllegalStateException("অডিও বাফার তৈরি হয়নি")

                recorder = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuffer * 4,
                )
                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    throw IllegalStateException("মাইক্রোফোন খোলা যায়নি")
                }

                recorder.startRecording()
                val block = ShortArray(SAMPLE_RATE / 10)

                while (isActive) {
                    val read = recorder.read(block, 0, block.size)
                    if (read <= 0) continue
                    if (recognizer.acceptWaveForm(block, read)) {
                        val text = field(recognizer.result, "text")
                        if (text.isNotBlank()) onFinal(text)
                    } else {
                        val partial = field(recognizer.partialResult, "partial")
                        if (partial.isNotBlank()) onPartial(partial)
                    }
                }

                if (isActive) {
                    val tail = field(recognizer.finalResult, "text")
                    if (tail.isNotBlank()) onFinal(tail)
                }
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                onError(t.message ?: "শোনা যায়নি")
            } finally {
                runCatching { recorder?.stop() }
                runCatching { recorder?.release() }
                runCatching { recognizer?.close() }
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }

    private fun field(json: String, name: String): String =
        runCatching { JSONObject(json).optString(name, "").trim() }.getOrDefault("")

    private companion object {
        const val SAMPLE_RATE = 16_000
    }
}
