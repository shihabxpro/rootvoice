package io.github.shihabxpro.rootvoice.actions

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** One thing the assistant can do on the phone. */
data class AssistantAction(
    val name: String,
    val args: JsonObject = JsonObject(emptyMap()),
) {
    fun string(key: String): String? =
        (args[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }

    fun int(key: String): Int? = (args[key] as? JsonPrimitive)?.intOrNull

    fun bool(key: String): Boolean? = (args[key] as? JsonPrimitive)?.booleanOrNull
}

/** A model turn: what to say, plus at most one action to perform. */
data class AssistantReply(
    val say: String,
    val action: AssistantAction?,
)

/**
 * Models are asked for strict JSON, but they still wrap it in fences or add a
 * sentence before it. Parsing therefore looks for the first JSON object in the
 * reply and falls back to treating the whole text as a spoken answer.
 */
object ActionParser {

    private val fence = Regex(
        pattern = "```(?:json|JSON)?\\s*([\\s\\S]*?)```",
    )

    fun parse(raw: String): AssistantReply {
        val text = raw.trim()
        if (text.isEmpty()) return AssistantReply("", null)

        val json = extractObject(text)
        val root = json?.let { candidate ->
            runCatching { Json.parseToJsonElement(candidate).jsonObject }.getOrNull()
        } ?: return AssistantReply(prose(text), null)

        val say = sequenceOf("say", "reply", "text", "response", "message")
            .mapNotNull { root[it]?.jsonPrimitive?.contentOrNull }
            .firstOrNull { it.isNotBlank() }
            ?.trim()
            .orEmpty()

        val actionElement = root["action"]
        val action = when (actionElement) {
            null, is JsonNull -> null
            is JsonObject -> readAction(actionElement)
            is JsonPrimitive -> actionElement.contentOrNull
                ?.trim()
                ?.lowercase()
                ?.takeIf { it.isNotEmpty() && it != "null" }
                ?.let { AssistantAction(it) }

            else -> null
        }

        val spoken = say.ifBlank {
            if (action != null) "" else prose(text)
        }
        return AssistantReply(spoken, action)
    }

    private fun readAction(element: JsonObject): AssistantAction? {
        val name = element["name"]?.jsonPrimitive?.contentOrNull
            ?.trim()
            ?.lowercase()
            ?.takeIf { it.isNotEmpty() }
            ?: return null
        val args = element["args"] as? JsonObject ?: JsonObject(emptyMap())
        return AssistantAction(name, args)
    }

    private fun extractObject(text: String): String? {
        val fenced = fence.find(text)?.groupValues?.getOrNull(1)?.trim()
        val source = fenced?.takeIf { it.startsWith("{") } ?: text
        val start = source.indexOf('{')
        val end = source.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return source.substring(start, end + 1)
    }

    /** Strips markdown so a fallback answer still reads naturally aloud. */
    fun prose(text: String): String = fence
        .replace(text, " ")
        .replace(Regex("[*_`#>]+"), "")
        .replace(Regex("\\s+"), " ")
        .trim()
}
