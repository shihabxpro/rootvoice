package io.github.shihabxpro.rootvoice.actions

import io.github.shihabxpro.rootvoice.data.AppSettings
import io.github.shihabxpro.rootvoice.data.Defaults

/**
 * Builds the system prompt for one turn: the user's editable instructions plus
 * live device facts, so the model never has to guess the time or battery.
 */
object AssistantPrompt {

    fun build(settings: AppSettings, deviceFacts: String): String = buildString {
        append(settings.systemPrompt.ifBlank { Defaults.SYSTEM_PROMPT }.trim())
        append("\n\nডিভাইস প্রসঙ্গ:\n")
        append(deviceFacts.trim())
        append("\n\nমনে রাখো: উত্তর শুধু একটি JSON অবজেক্ট, অন্য কোনো লেখা নয়।")
    }
}
