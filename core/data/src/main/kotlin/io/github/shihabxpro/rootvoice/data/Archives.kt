package io.github.shihabxpro.rootvoice.data

import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.util.zip.ZipInputStream

/**
 * Extraction helpers for the two archive shapes the model servers hand out:
 * a plain .zip (Vosk) and a .tar.bz2 (sherpa-onnx / Piper voices).
 *
 * Every entry is resolved against the destination and rejected if the result
 * escapes it, because model URLs are just strings in settings and nothing
 * guarantees a well-behaved archive.
 */
object Archives {

    fun unzip(archive: File, destination: File) {
        destination.mkdirs()
        val root = destination.canonicalFile
        ZipInputStream(BufferedInputStream(FileInputStream(archive))).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val target = resolve(root, entry.name)
                if (entry.isDirectory) {
                    target.mkdirs()
                } else {
                    target.parentFile?.mkdirs()
                    target.outputStream().use { output -> zip.copyTo(output, 128 * 1024) }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
    }

    fun untarBz2(archive: File, destination: File) {
        destination.mkdirs()
        val root = destination.canonicalFile
        BZip2CompressorInputStream(BufferedInputStream(FileInputStream(archive)), true).use { bz ->
            TarArchiveInputStream(bz).use { tar ->
                var entry = tar.nextEntry
                while (entry != null) {
                    val target = resolve(root, entry.name)
                    if (entry.isDirectory) {
                        target.mkdirs()
                    } else {
                        target.parentFile?.mkdirs()
                        target.outputStream().use { output -> tar.copyTo(output, 128 * 1024) }
                    }
                    tar.closeEntry()
                    entry = tar.nextEntry
                }
            }
        }
    }

    /**
     * Archives usually wrap everything in one directory. Returns the directory
     * that actually holds the payload.
     */
    fun collapseSingleDirectory(root: File): File {
        val children = root.listFiles()
            ?.filter { it.name != "__MACOSX" && !it.name.startsWith(".") }
            ?: return root
        val only = children.singleOrNull()
        return if (only != null && only.isDirectory) only else root
    }

    fun deleteTree(file: File) {
        if (!file.exists()) return
        if (file.isDirectory) file.listFiles()?.forEach { deleteTree(it) }
        file.delete()
    }

    private fun resolve(root: File, name: String): File {
        val clean = name.trimStart('/', '\\')
        val target = File(root, clean)
        val rootPath = root.path + File.separator
        if (!target.canonicalPath.startsWith(rootPath) && target.canonicalPath != root.path) {
            throw IOException("আর্কাইভে অনিরাপদ পাথ: $name")
        }
        return target
    }
}
