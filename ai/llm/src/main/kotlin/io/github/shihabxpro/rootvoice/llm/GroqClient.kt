package io.github.shihabxpro.rootvoice.llm

import io.github.shihabxpro.rootvoice.data.LlmProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Groq exposes an OpenAI-compatible chat completions endpoint, so this client
 * is also the template for any other OpenAI-shaped provider.
 */
class GroqClient(
    apiKey: String,
    model: String,
    private val http: OkHttpClient,
) : LlmClient {

    private val apiKey: String = apiKey.trim()
    private val model: String = trimModelId(model, LlmProvider.GROQ.defaultModel)

    override val label: String = "Groq · $model"

    override suspend fun complete(
        messages: List<ChatMessage>,
        systemPrompt: String,
    ): String = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) throw LlmException("Groq API কী সেট করা নেই")

        val body = buildJsonObject {
            put("model", model)
            put("temperature", 0.3)
            put("max_tokens", 1024)
            putJsonObject("response_format") { put("type", "json_object") }
            putJsonArray("messages") {
                addJsonObject {
                    put("role", "system")
                    put("content", systemPrompt)
                }
                messages.forEach { message ->
                    addJsonObject {
                        put("role", message.role.wire)
                        put("content", message.content)
                    }
                }
            }
        }.toString()

        val request = Request.Builder()
            .url("https://api.groq.com/openai/v1/chat/completions")
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Accept", "application/json")
            .post(body.toRequestBody(JSON))
            .build()

        var attempt = 1
        while (true) {
            http.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()

                if (!response.isSuccessful) {
                    val failure = failure(response.code, raw)
                    if (RetryPolicy.isTransient(response.code) && attempt < RetryPolicy.attempts) {
                        RetryPolicy.pause(attempt)
                        attempt++
                        return@use
                    }
                    throw failure
                }

                val root = runCatching { Json.parseToJsonElement(raw).jsonObject }
                    .getOrElse { throw LlmException("Groq উত্তর পড়া যায়নি") }
                val text = root["choices"]?.jsonArray?.firstOrNull()
                    ?.jsonObject?.get("message")?.jsonObject
                    ?.get("content")?.jsonPrimitive?.contentOrNull
                    ?.trim()
                return@withContext text?.takeIf { it.isNotEmpty() }
                    ?: throw LlmException("Groq খালি উত্তর দিয়েছে — আবার চেষ্টা করো")
            }
        }
        @Suppress("UNREACHABLE_CODE")
        throw LlmException("Groq উত্তর দেয়নি")
    }

    private fun failure(code: Int, raw: String): LlmException {
        val detail = readError(raw)
        val hint = when (code) {
            400, 401, 403 -> "Groq কী বা অনুরোধ ঠিক নয় ($code)"
            404 -> "মডেল '$model' পাওয়া যাচ্ছে না ($code) — সেটিংসে মডেলের নাম বদলাও"
            429 -> "Groq রেট লিমিটে ($code) — এক মিনিট থেমে আবার চেষ্টা করো"
            in 500..599 -> "Groq সার্ভার এখন ব্যস্ত ($code) — কয়েক সেকেন্ড পর আবার চেষ্টা করো"
            else -> "Groq ত্রুটি ($code)"
        }
        return LlmException("$hint\n$detail")
    }

    private fun readError(raw: String): String {
        if (raw.isBlank()) return "কোনো বিস্তারিত পাঠায়নি"
        val message = runCatching {
            Json.parseToJsonElement(raw).jsonObject["error"]?.jsonObject
                ?.get("message")?.jsonPrimitive?.contentOrNull
        }.getOrNull()
        return message ?: raw.take(240)
    }

    private companion object {
        val JSON = "application/json; charset=utf-8".toMediaType()
    }
}
