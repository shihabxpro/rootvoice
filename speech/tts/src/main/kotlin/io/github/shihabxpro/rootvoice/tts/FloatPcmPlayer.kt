package io.github.shihabxpro.rootvoice.tts

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack

/**
 * Streams float PCM (the format sherpa-onnx emits) to the speaker without
 * buffering the whole sentence first, so long replies start fast and "stop"
 * takes effect within one chunk.
 */
class FloatPcmPlayer {

    @Volatile
    private var cancelled = false

    @Volatile
    private var track: AudioTrack? = null

    fun play(samples: FloatArray, sampleRate: Int) {
        cancelled = false
        if (samples.isEmpty() || sampleRate <= 0) return

        val minBuffer = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_FLOAT,
        )
        val bufferSize = maxOf(minBuffer, 32 * 1024)

        val player = AudioTrack(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
            AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build(),
            bufferSize,
            AudioTrack.MODE_STREAM,
            AudioManager.AUDIO_SESSION_ID_GENERATE,
        )

        track = player
        try {
            player.play()
            var offset = 0
            val chunk = 4096
            while (offset < samples.size && !cancelled) {
                val count = minOf(chunk, samples.size - offset)
                val written = player.write(samples, offset, count, AudioTrack.WRITE_BLOCKING)
                if (written <= 0) break
                offset += written
            }
        } finally {
            runCatching { player.stop() }
            runCatching { player.release() }
            track = null
        }
    }

    fun stop() {
        cancelled = true
        track?.let { player ->
            runCatching { player.pause() }
            runCatching { player.flush() }
        }
    }
}
