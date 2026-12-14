package io.github.shihabxpro.rootvoice.stt

import android.content.Context
import io.github.shihabxpro.rootvoice.data.Archives
import io.github.shihabxpro.rootvoice.data.HttpFiles
import org.vosk.Model
import java.io.File

/**
 * Owns the Vosk model on disk: one directory, downloaded on demand, replaced
 * atomically enough that a failed download never leaves a half-model behind.
 */
class VoskModelManager(private val context: Context) {

    private val root = File(context.filesDir, "vosk")
    val modelDir: File = File(root, "model")

    @Volatile
    private var cached: Model? = null

    fun isReady(): Boolean = looksLikeModel(modelDir)

    suspend fun ensureDownloaded(
        url: String,
        onProgress: suspend (fraction: Float, note: String) -> Unit,
    ) {
        if (isReady()) {
            onProgress(1f, "মডেল আগে থেকেই আছে")
            return
        }

        onProgress(0f, "ডাউনলোড শুরু")
        val archive = File(context.cacheDir, "vosk-model.zip")
        HttpFiles.download(url, archive) { fraction, note ->
            onProgress(if (fraction < 0f) -1f else fraction * 0.8f, note)
        }

        onProgress(0.82f, "আনজিপ হচ্ছে")
        val staging = File(root, "staging")
        Archives.deleteTree(staging)
        staging.mkdirs()
        try {
            Archives.unzip(archive, staging)
            val payload = Archives.collapseSingleDirectory(staging)
            if (!looksLikeModel(payload)) {
                throw IllegalStateException("আর্কাইভে Vosk মডেল পাওয়া যায়নি")
            }
            Archives.deleteTree(modelDir)
            modelDir.parentFile?.mkdirs()
            if (!payload.renameTo(modelDir)) {
                payload.copyRecursively(modelDir, overwrite = true)
            }
        } finally {
            Archives.deleteTree(staging)
            archive.delete()
        }

        onProgress(1f, "প্রস্তুত")
    }

    fun model(): Model = synchronized(this) {
        cached?.let { return it }
        check(isReady()) { "Vosk মডেল ডাউনলোড করা নেই" }
        val loaded = Model(modelDir.absolutePath)
        cached = loaded
        loaded
    }

    fun close() = synchronized(this) {
        runCatching { cached?.close() }
        cached = null
    }

    fun delete() {
        close()
        Archives.deleteTree(modelDir)
    }

    private fun looksLikeModel(dir: File): Boolean {
        if (!dir.isDirectory) return false
        val markers = listOf(
            File(dir, "conf/model.conf"),
            File(dir, "am/final.mdl"),
            File(dir, "final.mdl"),
            File(dir, "graph/HCLG.fst"),
        )
        return markers.any { it.exists() }
    }
}
