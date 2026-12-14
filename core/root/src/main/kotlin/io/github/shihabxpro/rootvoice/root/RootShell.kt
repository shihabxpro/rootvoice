package io.github.shihabxpro.rootvoice.root

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * Runs commands through the device's superuser binary.
 *
 * Different root managers accept different argument forms, so the first call
 * probes a short list and remembers whichever one actually returns `uid=0`.
 * Every command then goes through that form. Nothing here silently falls back
 * to a normal user shell: if root is not available the caller gets exit code
 * 126 and the UI can say so.
 */
class RootShell(
    private val defaultTimeoutMillis: Long = 20_000L,
) {
    @Volatile
    private var invocation: List<String>? = null

    @Volatile
    var state: RootState = RootState.UNKNOWN
        private set

    suspend fun probe(): RootState = withContext(Dispatchers.IO) {
        invocation?.let {
            state = RootState.GRANTED
            return@withContext state
        }

        for (candidate in CANDIDATES) {
            val result = runOnce(candidate, "id")
            if (result.exitCode == 0 && result.stdout.contains("uid=0")) {
                invocation = candidate
                state = RootState.GRANTED
                return@withContext state
            }
        }

        state = when {
            superuserBinaryExists() -> RootState.DENIED
            else -> RootState.UNAVAILABLE
        }
        state
    }

    suspend fun exec(
        command: String,
        timeoutMillis: Long = defaultTimeoutMillis,
    ): ShellResult = withContext(Dispatchers.IO) {
        val trimmed = command.trim()
        if (trimmed.isEmpty()) {
            return@withContext ShellResult(2, "", "খালি কমান্ড")
        }
        val active = invocation ?: run {
            probe()
            invocation
        } ?: return@withContext ShellResult(
            ShellResult.NO_ROOT,
            "",
            "সুপারইউজার অনুমতি পাওয়া যায়নি",
        )
        runOnce(active, trimmed, timeoutMillis)
    }

    /** Convenience for one-off reads where a failure should just mean "empty". */
    suspend fun readProperty(name: String): String =
        exec("getprop $name", 5_000).stdout.trim()

    private fun superuserBinaryExists(): Boolean {
        val candidates = listOf("/system/bin/su", "/system/xbin/su", "/sbin/su", "/su/bin/su")
        if (candidates.any { File(it).exists() }) return true
        val path = System.getenv("PATH").orEmpty()
        return path.split(':').any { File(it, "su").canExecute() }
    }

    private fun runOnce(
        prefix: List<String>,
        command: String,
        timeoutMillis: Long = defaultTimeoutMillis,
    ): ShellResult {
        val startedAt = System.currentTimeMillis()
        return try {
            val process = ProcessBuilder(prefix + command)
                .redirectErrorStream(false)
                .start()

            runCatching { process.outputStream.close() }

            val stdout = StringBuilder()
            val stderr = StringBuilder()
            val drainOut = thread(isDaemon = true, name = "su-out") {
                process.inputStream.bufferedReader().useLines { lines ->
                    lines.forEach { line -> stdout.append(line).append('\n') }
                }
            }
            val drainErr = thread(isDaemon = true, name = "su-err") {
                process.errorStream.bufferedReader().useLines { lines ->
                    lines.forEach { line -> stderr.append(line).append('\n') }
                }
            }

            val finished = process.waitFor(timeoutMillis, TimeUnit.MILLISECONDS)
            if (!finished) {
                process.destroy()
                process.destroyForcibly()
            }
            drainOut.join(1_500)
            drainErr.join(1_500)

            val exit = if (finished) process.exitValue() else ShellResult.TIMEOUT
            ShellResult(
                exitCode = exit,
                stdout = stdout.toString().trim(),
                stderr = if (finished) stderr.toString().trim() else "সময় শেষ, প্রসেস বন্ধ করা হয়েছে",
                durationMillis = System.currentTimeMillis() - startedAt,
            )
        } catch (t: Throwable) {
            ShellResult(
                exitCode = ShellResult.NO_SHELL,
                stdout = "",
                stderr = t.message ?: t.javaClass.simpleName,
                durationMillis = System.currentTimeMillis() - startedAt,
            )
        }
    }

    companion object {
        private val CANDIDATES: List<List<String>> = listOf(
            listOf("su", "-c"),
            listOf("su", "0", "sh", "-c"),
            listOf("su", "root", "sh", "-c"),
            listOf("su", "-s", "/system/bin/sh", "-c"),
        )
    }
}
