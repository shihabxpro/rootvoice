package io.github.shihabxpro.rootvoice.data

/** Which remote model provider answers the chat. */
enum class LlmProvider(val wireName: String, val defaultModel: String) {
    GROQ("groq", "llama-3.3-70b-versatile"),
    // google retires flash models with ~6 months of notice; this is the model
    // their 404 message currently points at.
    GEMINI("gemini", "gemini-3.8-flash"),
    ;

    companion object {
        fun fromWire(value: String?): LlmProvider =
            entries.firstOrNull { it.wireName == value } ?: GROQ
    }
}

/** Where spoken replies come from. */
enum class TtsEngineChoice(val wireName: String) {
    AUTO("auto"),
    ANDROID("android"),
    PIPER("piper"),
    ;

    companion object {
        fun fromWire(value: String?): TtsEngineChoice =
            entries.firstOrNull { it.wireName == value } ?: AUTO
    }
}

object Defaults {
    const val VOSK_MODEL_URL =
        "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip"

    val SYSTEM_PROMPT = """
        তুমি "রুটভয়েস" — Android ফোনে চলা একটি সহকারী। ব্যবহারকারীর ডিভাইসে রুট (su) আছে,
        তাই তুমি চাইলে শেল কমান্ড প্রস্তাব করতে পারো।

        নিয়ম:
        - সব উত্তর বাংলায়, সংক্ষেপে এবং স্পষ্ট ভাষায়।
        - ডিভাইসের বাস্তব তথ্য দরকার হলে ঠিক একটি fenced shell ব্লক দাও, যেমন:

        ```sh
        free -h
        ```

        - ব্লকের আগে এক লাইনে বলো কমান্ডটি কী করবে। ব্লকের পরে অতিরিক্ত ব্যাখ্যা দরকার নেই।
        - এক উত্তরেই একাধিক ব্লক দিও না; ব্যবহারকারীর ফলাফল দেখে পরের ধাপ ঠিক করো।
        - কমান্ডের আউটপুট অনুমান করে বানিয়ে বোলো না। না চালানো হলে বলো যে ফলাফল এখনো পাওয়া যায়নি।
        - rm -rf, dd, mkfs, pm uninstall, wipe — এসব ধ্বংসাত্মক কাজ কেবল ব্যবহারকারী স্পষ্টভাবে চাইলে,
          এবং তুমি আগে ঝুঁকি জানিয়ে বলবে।
        - শুধু কথা বলার দরকার হলে কোনো shell ব্লক দিও না।
    """.trimIndent()
}

data class AppSettings(
    val provider: LlmProvider = LlmProvider.GROQ,
    val groqApiKey: String = "",
    val geminiApiKey: String = "",
    val groqModel: String = LlmProvider.GROQ.defaultModel,
    val geminiModel: String = LlmProvider.GEMINI.defaultModel,
    val systemPrompt: String = Defaults.SYSTEM_PROMPT,
    val speakReplies: Boolean = false,
    val allowShell: Boolean = true,
    val safeMode: Boolean = true,
    val ttsChoice: TtsEngineChoice = TtsEngineChoice.AUTO,
    val ttsVoiceId: String = "",
    val piperSpeed: Float = 1.0f,
    val sttModelUrl: String = Defaults.VOSK_MODEL_URL,
) {
    val activeApiKey: String
        get() = when (provider) {
            LlmProvider.GROQ -> groqApiKey
            LlmProvider.GEMINI -> geminiApiKey
        }

    val activeModel: String
        get() = when (provider) {
            LlmProvider.GROQ -> groqModel.ifBlank { LlmProvider.GROQ.defaultModel }
            LlmProvider.GEMINI -> geminiModel.ifBlank { LlmProvider.GEMINI.defaultModel }
        }

    fun isConfigured(): Boolean = activeApiKey.isNotBlank()
}
