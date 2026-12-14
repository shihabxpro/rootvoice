package io.github.shihabxpro.rootvoice.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

enum class VoiceState { IDLE, LISTENING, PROCESSING, ERROR }

/**
 * Thin wrapper around Android's SpeechRecognizer.
 *
 * Every call is marshalled onto the main thread because the platform class is
 * not thread safe. In continuous mode it restarts itself after a result or a
 * harmless timeout, which is what makes a wake word possible without a second
 * always-on engine.
 */
class AndroidVoice(
    private val context: Context,
    private val onPartial: (String) -> Unit,
    private val onFinal: (String) -> Unit,
    private val onState: (VoiceState) -> Unit,
    private val onError: (String) -> Unit,
) {

    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var languageTag: String = "bn-BD"
    private var continuous: Boolean = true
    private var wantListening: Boolean = false
    private var destroyed: Boolean = false
    private var errorStreak: Int = 0

    private val restartTask = Runnable { startNow() }

    fun start(languageTag: String, continuous: Boolean = true) {
        this.languageTag = languageTag
        this.continuous = continuous
        this.wantListening = true
        this.errorStreak = 0
        main.removeCallbacks(restartTask)
        main.post { startNow() }
    }

    fun stop() {
        wantListening = false
        main.removeCallbacks(restartTask)
        main.post {
            runCatching { recognizer?.cancel() }
            onState(VoiceState.IDLE)
        }
    }

    fun destroy() {
        destroyed = true
        wantListening = false
        main.removeCallbacks(restartTask)
        main.post {
            runCatching { recognizer?.destroy() }
            recognizer = null
        }
    }

    private fun startNow() {
        if (destroyed || !wantListening) return

        val engine = recognizer ?: create()
        if (engine == null) {
            onState(VoiceState.ERROR)
            onError("এই ফোনে স্পিচ সার্ভিস নেই — Google অ্যাপ ইনস্টল বা আপডেট করো")
            return
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1_200L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1_200L)
        }

        try {
            engine.startListening(intent)
            onState(VoiceState.LISTENING)
        } catch (t: Throwable) {
            onState(VoiceState.ERROR)
            onError("মাইক চালু করা গেল না")
            main.postDelayed(restartTask, 1_500)
        }
    }

    private fun create(): SpeechRecognizer? {
        val engine = runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
            ?: return null
        engine.setRecognitionListener(listener)
        recognizer = engine
        return engine
    }

    private fun recreate() {
        runCatching { recognizer?.destroy() }
        recognizer = null
    }

    private fun scheduleRestart(delayMillis: Long = 350) {
        main.removeCallbacks(restartTask)
        if (wantListening) main.postDelayed(restartTask, delayMillis)
    }

    /**
     * A recognizer that keeps failing must not be restarted every second for
     * hours: each failure doubles the wait up to half a minute, so a phone in
     * a pocket with no microphone permission stops draining the battery.
     */
    private fun backoff(): Long =
        (600L * errorStreak * errorStreak).coerceIn(600L, 30_000L)

    private fun report(message: String) {
        if (errorStreak <= 1) onError(message)
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            errorStreak = 0
            onState(VoiceState.LISTENING)
        }

        override fun onBeginningOfSpeech() = Unit

        override fun onRmsChanged(rmsdB: Float) = Unit

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            onState(VoiceState.PROCESSING)
        }

        override fun onError(error: Int) {
            errorStreak++
            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                -> {
                    onState(VoiceState.IDLE)
                    if (wantListening && continuous) scheduleRestart(300) else stop()
                }

                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                    recreate()
                    scheduleRestart(backoff())
                }

                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    onState(VoiceState.ERROR)
                    report("মাইক অনুমতি দেওয়া হয়নি")
                    stop()
                }

                SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE,
                -> {
                    onState(VoiceState.ERROR)
                    report("এই ফোনে বাংলা কথা চেনা নেই — Google অ্যাপে বাংলা ভয়েস ডাউনলোড করো")
                    scheduleRestart(30_000L)
                }

                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                -> {
                    onState(VoiceState.ERROR)
                    report("কথা চিনতে ইন্টারনেট দরকার")
                    if (wantListening && continuous) scheduleRestart(backoff()) else stop()
                }

                SpeechRecognizer.ERROR_AUDIO -> {
                    onState(VoiceState.ERROR)
                    scheduleRestart(backoff())
                }

                else -> {
                    onState(VoiceState.ERROR)
                    if (wantListening && continuous) scheduleRestart(backoff()) else stop()
                }
            }
        }

        override fun onResults(results: Bundle?) {
            val text = best(results)
            errorStreak = 0
            onState(VoiceState.IDLE)
            if (!text.isNullOrBlank()) onFinal(text)
            if (wantListening && continuous) scheduleRestart(260)
        }

        override fun onPartialResults(partialResults: Bundle?) {
            best(partialResults)?.let(onPartial)
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun best(bundle: Bundle?): String? = bundle
        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
        ?.firstOrNull { it.isNotBlank() }
        ?.trim()
}
