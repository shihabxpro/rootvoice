package io.github.shihabxpro.rootvoice.llm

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
    private val apiKey: String,
    private val model: String,
    private val http: OkHttpClient,
) : LlmClient {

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
                put("temperature", 0.4)
                put("maxOutputTokens", 2048)
            }
        }.toString()

        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
            .addHeader("x-goog-api-key", apiKey)
            .addHeader("Accept", "application/json")
            .post(body.toRequestBody(JSON))
            .build()

        http.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw LlmException("Gemini ${response.code}: ${readError(raw)}")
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
                    if (blocked != null) "Gemini অনুরোধ ব্লক করেছে: $blocked" else "Gemini খালি উত্তর দিয়েছে",
                )
            }
            text
        }
    }

    private fun readError(raw: String): String {
        if (raw.isBlank()) return "কোনো বিস্তারিত নেই"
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
