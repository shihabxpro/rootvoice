package io.github.shihabxpro.rootvoice.root

/**
 * Outcome of one shell round trip. [exitCode] 124 means the call hit our
 * timeout and the process was killed; 126/127 mean we never reached a shell.
 */
data class ShellResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String,
    val durationMillis: Long = 0L,
) {
    val isSuccess: Boolean get() = exitCode == 0
    val timedOut: Boolean get() = exitCode == TIMEOUT
    val isBlamelessFailure: Boolean get() = exitCode == NO_ROOT || exitCode == NO_SHELL

    fun displayOutput(): String {
        val merged = buildString {
            if (stdout.isNotBlank()) append(stdout.trim())
            if (stderr.isNotBlank()) {
                if (isNotEmpty()) append('\n')
                append(stderr.trim())
            }
        }
        return merged.ifBlank { "কোনো আউটপুট নেই" }
    }

    companion object {
        const val TIMEOUT = 124
        const val NO_ROOT = 126
        const val NO_SHELL = 127
    }
}

enum class RootState {
    UNKNOWN,
    GRANTED,
    DENIED,
    UNAVAILABLE,
}
