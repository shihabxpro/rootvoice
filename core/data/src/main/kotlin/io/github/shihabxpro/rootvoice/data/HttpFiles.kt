package io.github.shihabxpro.rootvoice.data

import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Bare-bones downloader with a progress callback. Kept on HttpURLConnection so
 * the model layers do not drag OkHttp into the APK twice.
 */
object HttpFiles {

    suspend fun download(
        url: String,
        target: File,
        onProgress: suspend (fraction: Float, note: String) -> Unit = { _, _ -> },
    ): File = withContext(Dispatchers.IO) {
        target.parentFile?.mkdirs()
        val partial = File(target.parentFile, "${target.name}.part")
        if (partial.exists()) partial.delete()

        var connection: HttpURLConnection? = null
        try {
            connection = open(url)
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")

            val total = connection.contentLengthLong
            connection.inputStream.use { input ->
                partial.outputStream().use { output ->
                    val buffer = ByteArray(128 * 1024)
                    var read = 0L
                    var lastReport = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        read += count
                        val now = System.currentTimeMillis()
                        if (now - lastReport > 200) {
                            lastReport = now
                            val fraction = if (total > 0) (read.toFloat() / total) else -1f
                            onProgress(fraction, humanSize(read))
                        }
                    }
                }
            }
            if (target.exists() && !target.delete()) throw IOException("পুরোনো ফাইল মুছতে পারিনি")
            if (!partial.renameTo(target)) {
                partial.copyTo(target, overwrite = true)
                partial.delete()
            }
            target
        } catch (t: Throwable) {
            partial.delete()
            throw t
        } finally {
            connection?.disconnect()
        }
    }

    private fun open(url: String): HttpURLConnection {
        var current = URL(url)
        var hops = 0
        while (true) {
            val connection = (current.openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 60_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "RootVoice/1.0 (Android)")
                setRequestProperty("Accept", "*/*")
            }
            val code = connection.responseCode
            if (code in 300..399) {
                val location = connection.getHeaderField("Location") ?: return connection
                connection.disconnect()
                current = URL(current, location)
                hops++
                if (hops > 6) throw IOException("অতিরিক্ত রিডাইরেক্ট")
                continue
            }
            return connection
        }
    }

    fun humanSize(bytes: Long): String = when {
        bytes >= 1_048_576 -> "%.1f MB".format(bytes / 1_048_576.0)
        bytes >= 1_024 -> "%d KB".format(bytes / 1_024)
        else -> "$bytes B"
    }
}
