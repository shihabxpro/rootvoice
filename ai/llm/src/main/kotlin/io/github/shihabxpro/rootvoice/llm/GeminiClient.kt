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

class GeminiClient(
    apiKey: String,
    model: String,
    private val http: OkHttpClient,
) : LlmClient {

    private val apiKey: String = apiKey.trim()
    private val model: String = trimModelId(model, LlmProvider.GEMINI.defaultModel)

    override val label: String = "Gemini · $model"

    override suspend fun complete(
        messages: List<ChatMessage>,
        systemPrompt: String,
    ): String = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) throw LlmException("Gemini API কী সেট করা নেই")

        val body = buildJsonObject {
            putJsonObject("system_instruction") {
                putJsonArray("parts") { addJsonObject { put("text", systemPrompt) } }
            }
            putJsonArray("contents") {
                messages.forEach { message ->
                    addJsonObject {
                        put("role", if (message.role == ChatMessage.Role.ASSISTANT) "model" else "user")
                        putJsonArray("parts") { addJsonObject { put("text", message.content) } }
                    }
                }
            }
            putJsonObject("generationConfig") {
                put("temperature", 0.3)
                put("maxOutputTokens", 1024)
                // The assistant protocol is JSON-only; asking the API for it
                // removes the "model added a friendly sentence" failure mode.
                put("responseMimeType", "application/json")
            }
        }.toString()

        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
            .addHeader("x-goog-api-key", apiKey)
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
                    .getOrElse { throw LlmException("Gemini উত্তর পড়া যায়নি") }

                val text = root["candidates"]?.jsonArray?.firstOrNull()
                    ?.jsonObject?.get("content")?.jsonObject
                    ?.get("parts")?.jsonArray
                    ?.joinToString("") { part ->
                        part.jsonObject["text"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    }
                    ?.trim()

                if (text.isNullOrEmpty()) {
                    val blocked = root["promptFeedback"]?.jsonObject
                        ?.get("blockReason")?.jsonPrimitive?.contentOrNull
                    throw LlmException(
                        if (blocked != null) {
                            "Gemini অনুরোধ ব্লক করেছে ($blocked) — প্রশ্নটা অন্যভাবে লিখে দেখো"
                        } else {
                            "Gemini খালি উত্তর দিয়েছে — আবার চেষ্টা করো"
                        },
                    )
                }
                return@withContext text
            }
        }
        @Suppress("UNREACHABLE_CODE")
        throw LlmException("Gemini উত্তর দেয়নি")
    }

    /**
     * Turns an HTTP failure into something a Bengali reader can act on. The
     * provider's own text is kept, but only after a sentence that names the
     * fix; raw English API errors on their own say nothing useful.
     */
    private fun failure(code: Int, raw: String): LlmException {
        val detail = readError(raw)
        val hint = when (code) {
            400, 401, 403 -> "Gemini কী বা অনুরোধ ঠিক নয় ($code)"
            404 -> "মডেল '$model' পাওয়া যাচ্ছে না ($code) — সেটিংসে মডেলের নাম বদলাও"
            429 -> "Gemini রেট লিমিটে ($code) — এক মিনিট থেমে আবার চেষ্টা করো"
            in 500..599 -> "Gemini সার্ভার এখন ব্যস্ত ($code) — কয়েক সেকেন্ড পর আবার চেষ্টা করো"
            else -> "Gemini ত্রুটি ($code)"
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
