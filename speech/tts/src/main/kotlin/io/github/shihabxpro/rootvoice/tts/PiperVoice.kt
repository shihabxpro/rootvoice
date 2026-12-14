package io.github.shihabxpro.rootvoice.tts

import android.content.Context
import io.github.shihabxpro.rootvoice.data.Archives
import io.github.shihabxpro.rootvoice.data.HttpFiles
import java.io.File
import java.io.IOException

/**
 * A Piper voice that sherpa-onnx can run on device.
 *
 * Piper itself has no Android build; sherpa-onnx plays the same VITS models
 * with its own runtime, which is why the artifacts below are sherpa-onnx
 * release assets rather than raw Piper model files. Each voice needs its own
 * lexicon because current sherpa-onnx no longer phonemizes with espeak-ng.
 */
data class PiperVoice(
    val id: String,
    val label: String,
    val tarballUrl: String,
    val lexiconUrl: String?,
    val sizeMb: Int,
)

object PiperCatalog {
    private const val BASE = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models"

    val voices: List<PiperVoice> = listOf(
        PiperVoice(
            id = "en_US-amy-low",
            label = "Amy · English (low)",
            tarballUrl = "$BASE/vits-piper-en_US-amy-low.tar.bz2",
            lexiconUrl = "$BASE/lexicon-en-us.txt",
            sizeMb = 63,
        ),
        PiperVoice(
            id = "en_US-ryan-high",
            label = "Ryan · English (high)",
            tarballUrl = "$BASE/vits-piper-en_US-ryan-high.tar.bz2",
            lexiconUrl = "$BASE/lexicon-en-us.txt",
            sizeMb = 115,
        ),
    )

    val default: PiperVoice = voices.first()

    fun byId(id: String?): PiperVoice? = voices.firstOrNull { it.id == id }
}

data class PiperVoiceFiles(
    val model: File,
    val tokens: File,
    val lexicon: File?,
)

class PiperVoiceStore(private val context: Context) {

    private val root = File(context.filesDir, "piper")

    fun dirFor(id: String): File = File(root, id)

    fun files(id: String?): PiperVoiceFiles? {
        if (id.isNullOrBlank()) return null
        val dir = dirFor(id)
        if (!dir.isDirectory) return null
        val model = dir.listFiles()
            ?.filter { it.isFile && it.extension.equals("onnx", ignoreCase = true) && it.length() > 1_000_000 }
            ?.maxByOrNull { it.length() }
        val tokens = dir.listFiles()?.firstOrNull { it.name.equals("tokens.txt", ignoreCase = true) }
        val lexicon = dir.listFiles()?.firstOrNull {
            it.name.startsWith("lexicon", ignoreCase = true) && it.name.endsWith(".txt", ignoreCase = true)
        }
        if (model == null || tokens == null || lexicon == null) return null
        return PiperVoiceFiles(model = model, tokens = tokens, lexicon = lexicon)
    }

    fun installedIds(): List<String> = PiperCatalog.voices
        .filter { files(it.id) != null }
        .map { it.id }

    suspend fun install(
        voice: PiperVoice,
        onProgress: suspend (fraction: Float, note: String) -> Unit,
    ) {
        val target = dirFor(voice.id)
        val archive = File(context.cacheDir, "${voice.id}.tar.bz2")
        val staging = File(root, "staging-${voice.id}")

        onProgress(0f, "ডাউনলোড শুরু (${voice.sizeMb} MB)")
        HttpFiles.download(voice.tarballUrl, archive) { fraction, note ->
            val span = if (voice.lexiconUrl != null) 0.8f else 1f
            onProgress(if (fraction < 0f) -1f else fraction * span, note)
        }

        onProgress(0.82f, "খোলা হচ্ছে")
        Archives.deleteTree(staging)
        staging.mkdirs()
        try {
            Archives.untarBz2(archive, staging)
            val payload = Archives.collapseSingleDirectory(staging)
            Archives.deleteTree(target)
            target.parentFile?.mkdirs()
            if (!payload.renameTo(target)) {
                payload.copyRecursively(target, overwrite = true)
            }
        } finally {
            Archives.deleteTree(staging)
            archive.delete()
        }

        val lexiconUrl = voice.lexiconUrl
        if (lexiconUrl != null) {
            onProgress(0.85f, "লেক্সিকন")
            val lexicon = File(context.cacheDir, "lexicon-${voice.id}.txt")
            HttpFiles.download(lexiconUrl, lexicon) { fraction, _ ->
                onProgress(if (fraction < 0f) 0.9f else 0.85f + fraction * 0.13f, "লেক্সিকন")
            }
            val destination = File(target, "lexicon.txt")
            try {
                lexicon.copyTo(destination, overwrite = true)
            } catch (t: IOException) {
                throw IOException("লেক্সিকন সংরক্ষণ ব্যর্থ: ${t.message}", t)
            } finally {
                lexicon.delete()
            }
        }

        if (files(voice.id) == null) {
            Archives.deleteTree(target)
            throw IllegalStateException("ভয়েস ফাইল অসম্পূর্ণ — আবার চেষ্টা করুন")
        }
        onProgress(1f, "প্রস্তুত")
    }

    fun remove(id: String) {
        Archives.deleteTree(dirFor(id))
    }
}
