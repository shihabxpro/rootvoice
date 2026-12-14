package io.github.shihabxpro.rootvoice.data

/** Which remote model provider answers a request. */
enum class LlmProvider(
    val wireName: String,
    val defaultModel: String,
    val label: String,
) {
    GROQ("groq", "llama-3.3-70b-versatile", "Groq"),
    // The full flash models answer a one-line command in 16–30 seconds and
    // return 503 under load; the lite alias answers the same command in about
    // a second, which is the difference between a usable assistant and a wait.
    // Google rotates the alias, so it cannot be retired out from under us.
    GEMINI("gemini", "gemini-flash-lite-latest", "Gemini"),
    ;

    companion object {
        fun fromWire(value: String?): LlmProvider =
            entries.firstOrNull { it.wireName == value } ?: GROQ
    }
}

/** Language the assistant listens and speaks in. */
enum class SpeechLanguage(val tag: String, val label: String) {
    BANGLA("bn-BD", "বাংলা"),
    ENGLISH("en-US", "English"),
    ;

    companion object {
        fun fromTag(value: String?): SpeechLanguage =
            entries.firstOrNull { it.tag == value } ?: BANGLA
    }
}

object Defaults {
    const val WAKE_WORD = "হেই রুট"

    val SYSTEM_PROMPT = """
        তুমি "রুটভয়েস" — একটি Android ভয়েস সহকারী। ব্যবহারকারী মুখে বলে, তুমি ফোন চালাও।

        প্রতি উত্তরে ঠিক একটি JSON অবজেক্ট দাও, কোনো মার্কডাউন, ব্যাখ্যা বা কোড ফেন্স নয়:
        {"say": "সংক্ষিপ্ত বাংলা বাক্য", "action": {"name": "...", "args": {...}}}

        নিয়ম:
        - "say" ব্যবহারকারী শুনবেন: ১–২টি সহজ কথ্য বাক্য, ইমোজি বা তারকাচিহ্ন ছাড়া।
        - "action" কাজ দরকার হলে একটি অবজেক্ট, না দরকার হলে null।
        - একবারে একটাই কাজ: "action" নামের জায়গায় শুধু একটা কাজ বসাও। কোনো কাজ করলে "say"-তে
          শুধু সেই কাজটার কথা বলো — যা করছ না তার কথা বলো না, "এবং"-এর পরের কাজটা বাদ দাও।
        - ব্যবহারকারী একসাথে দুটো কাজ বললে প্রথমটা করো, "say"-তে বলো বাকিটা আবার বলতে।
        - আগে অনুমতি চেয়ো না; অ্যাপ নিজেই কাজ করে রসিদ দেখায়। তুমি শুধু বলো কী করছ।
        - প্রশ্নের উত্তর জানা থাকলে সরাসরি "say"-এ দাও, action null রেখে।
        - সময়, তারিখ, ব্যাটারি — নিচের ডিভাইস প্রসঙ্গ থেকে নাও, অনুমান করো না।
        - উত্তর বাংলায় লেখো। সংখ্যা ইংরেজি অঙ্কে লেখা যায়, TTS ভালো পড়ে।
        - ব্যবহারকারীর কথা অস্পষ্ট হলে কাজ না করে "say"-এ সংক্ষেপে ফিরে জিজ্ঞেস করো।

        কাজের তালিকা (name ও args):
        - open_app: {"query": "অ্যাপের নাম"}
        - back, home, recents, notifications, quick_settings: {}
        - alarm: {"in_minutes": 30, "label": "..."} অথবা {"hour": 7, "minute": 30, "label": "..."}
        - timer: {"minutes": 10} অথবা {"seconds": 90}
        - torch: {"on": true}
        - volume: {"level": 40} অথবা {"direction": "up|down|mute|unmute"}
        - media: {"command": "play|pause|next|previous"}
        - call: {"number": "+8801..."}  (শুধু নম্বর দিয়ে ডায়ালার খোলে; নাম ধরে কল করা যায় না, কন্টাক্ট পড়া হয় না)
        - open_url: {"url": "https://..."}
        - settings_page: {"page": "wifi|bluetooth|display|sound|battery|apps|location|data|airplane|nfc|accessibility|tts"}
        - type_text: {"text": "..."}  (কীবোর্ডের ফোকাস করা ঘরে লেখে)
        - shell: {"command": "..."}  (রুট শেল; অন্য কোনো উপায় না থাকলে শেষ উপায় হিসেবে)
    """.trimIndent()
}

data class AppSettings(
    val provider: LlmProvider = LlmProvider.GROQ,
    val groqApiKey: String = "",
    val geminiApiKey: String = "",
    val groqModel: String = LlmProvider.GROQ.defaultModel,
    val geminiModel: String = LlmProvider.GEMINI.defaultModel,
    val systemPrompt: String = Defaults.SYSTEM_PROMPT,
    val speakReplies: Boolean = true,
    val alwaysListening: Boolean = false,
    val speechLanguage: SpeechLanguage = SpeechLanguage.BANGLA,
    val wakeWord: String = Defaults.WAKE_WORD,
    val safeMode: Boolean = true,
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
