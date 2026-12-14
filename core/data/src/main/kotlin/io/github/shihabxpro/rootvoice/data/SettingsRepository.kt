package io.github.shihabxpro.rootvoice.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "rootvoice_settings")

/**
 * Single source of truth for everything the UI can change.
 *
 * Values live in the app's private DataStore file. API keys are therefore
 * readable by anything with root on this device — that is inherent to running
 * as root, so the settings screen says so instead of pretending otherwise.
 */
class SettingsRepository(private val context: Context) {

    val settings: Flow<AppSettings> = context.settingsStore.data.map { prefs -> prefs.toSettings() }

    suspend fun current(): AppSettings = settings.first()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.settingsStore.edit { prefs ->
            val next = transform(prefs.toSettings())
            prefs[Keys.PROVIDER] = next.provider.wireName
            prefs[Keys.GROQ_KEY] = next.groqApiKey
            prefs[Keys.GEMINI_KEY] = next.geminiApiKey
            prefs[Keys.GROQ_MODEL] = next.groqModel
            prefs[Keys.GEMINI_MODEL] = next.geminiModel
            prefs[Keys.SYSTEM_PROMPT] = next.systemPrompt
            prefs[Keys.SPEAK_REPLIES] = next.speakReplies
            prefs[Keys.ALLOW_SHELL] = next.allowShell
            prefs[Keys.SAFE_MODE] = next.safeMode
            prefs[Keys.TTS_CHOICE] = next.ttsChoice.wireName
            prefs[Keys.TTS_VOICE] = next.ttsVoiceId
            prefs[Keys.PIPER_SPEED] = next.piperSpeed
            prefs[Keys.STT_URL] = next.sttModelUrl
        }
    }

    private fun Preferences.toSettings(): AppSettings = AppSettings(
        provider = LlmProvider.fromWire(this[Keys.PROVIDER]),
        groqApiKey = this[Keys.GROQ_KEY].orEmpty(),
        geminiApiKey = this[Keys.GEMINI_KEY].orEmpty(),
        groqModel = this[Keys.GROQ_MODEL] ?: LlmProvider.GROQ.defaultModel,
        geminiModel = retiredGemini(this[Keys.GEMINI_MODEL]),
        systemPrompt = this[Keys.SYSTEM_PROMPT] ?: Defaults.SYSTEM_PROMPT,
        speakReplies = this[Keys.SPEAK_REPLIES] ?: false,
        allowShell = this[Keys.ALLOW_SHELL] ?: true,
        safeMode = this[Keys.SAFE_MODE] ?: true,
        ttsChoice = TtsEngineChoice.fromWire(this[Keys.TTS_CHOICE]),
        ttsVoiceId = this[Keys.TTS_VOICE].orEmpty(),
        piperSpeed = this[Keys.PIPER_SPEED] ?: 1.0f,
        sttModelUrl = this[Keys.STT_URL] ?: Defaults.VOSK_MODEL_URL,
    )

    /**
     * Google answers a retired model with 404 and names the replacement, so a
     * stored value that no longer exists is worse than the current default.
     */
    private fun retiredGemini(stored: String?): String {
        if (stored.isNullOrBlank()) return LlmProvider.GEMINI.defaultModel
        val retired = stored in setOf(
            "gemini-2.0-flash",
            "gemini-2.0-flash-001",
            "gemini-1.5-flash",
            "gemini-1.5-flash-8b",
            "gemini-1.5-pro",
        )
        return if (retired) LlmProvider.GEMINI.defaultModel else stored
    }

    private object Keys {
        val PROVIDER = stringPreferencesKey("provider")
        val GROQ_KEY = stringPreferencesKey("groq_key")
        val GEMINI_KEY = stringPreferencesKey("gemini_key")
        val GROQ_MODEL = stringPreferencesKey("groq_model")
        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
        val SYSTEM_PROMPT = stringPreferencesKey("system_prompt")
        val SPEAK_REPLIES = booleanPreferencesKey("speak_replies")
        val ALLOW_SHELL = booleanPreferencesKey("allow_shell")
        val SAFE_MODE = booleanPreferencesKey("safe_mode")
        val TTS_CHOICE = stringPreferencesKey("tts_choice")
        val TTS_VOICE = stringPreferencesKey("tts_voice")
        val PIPER_SPEED = floatPreferencesKey("piper_speed")
        val STT_URL = stringPreferencesKey("stt_url")
    }
}
