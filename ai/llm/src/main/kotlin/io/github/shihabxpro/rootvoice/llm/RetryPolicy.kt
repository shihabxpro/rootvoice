package io.github.shihabxpro.rootvoice.llm

import kotlinx.coroutines.delay

/**
 * Shared retry policy for the hosted providers.
 *
 * 429 and 5xx are the two answers that mean "try again", not "your request is
 * wrong", so they get a few attempts with a widening gap. Everything else is
 * surfaced immediately — retrying a bad key or a retired model just wastes the
 * user's data.
 */
internal object RetryPolicy {
    val attempts: Int = 3
    val delaysMillis: List<Long> = listOf(2_000L, 6_000L)

    fun isTransient(code: Int): Boolean =
        code == 408 || code == 425 || code == 429 || code in 500..599

    suspend fun pause(attempt: Int) {
        val index = (attempt - 1).coerceIn(0, delaysMillis.lastIndex)
        delay(delaysMillis[index])
    }
}

internal fun trimModelId(raw: String, fallback: String): String =
    raw.trim().removePrefix("models/").ifBlank { fallback }
