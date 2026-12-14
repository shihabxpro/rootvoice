package io.github.shihabxpro.rootvoice.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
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
            prefs[Keys.PROMPT_VERSION] = CURRENT_PROMPT_VERSION
            prefs[Keys.SPEAK_REPLIES] = next.speakReplies
            prefs[Keys.ALWAYS_LISTENING] = next.alwaysListening
            prefs[Keys.SPEECH_LANGUAGE] = next.speechLanguage.tag
            prefs[Keys.WAKE_WORD] = next.wakeWord
            prefs[Keys.SAFE_MODE] = next.safeMode
        }
    }

    /**
     * Runs once on the first launch of 2.x.
     *
     * Version 1 stored the language it spoke ("en-US"), the model it used
     * ("gemini-3.8-flash") and a prompt that asked for {"response", "command"}.
     * All three are wrong for the new assistant: the English voice reads
     * Bengali replies as gibberish, the big flash model takes half a minute per
     * command, and the old reply shape never reaches an action. The redesign
     * moves them to their new defaults exactly once, then respects whatever the
     * user picks afterwards.
     */
    suspend fun migrateV2() {
        context.settingsStore.edit { prefs ->
            if (prefs[Keys.MIGRATED_V2] == true) return@edit
            if (prefs[Keys.SPEECH_LANGUAGE] != null) {
                prefs[Keys.SPEECH_LANGUAGE] = SpeechLanguage.BANGLA.tag
            }
            if (prefs[Keys.GEMINI_MODEL] in SLOW_GEMINI) {
                prefs[Keys.GEMINI_MODEL] = LlmProvider.GEMINI.defaultModel
            }
            if ((prefs[Keys.PROMPT_VERSION] ?: 1) < CURRENT_PROMPT_VERSION) {
                prefs[Keys.SYSTEM_PROMPT] = Defaults.SYSTEM_PROMPT
                prefs[Keys.PROMPT_VERSION] = CURRENT_PROMPT_VERSION
            }
            prefs[Keys.MIGRATED_V2] = true
        }
    }

    private fun Preferences.toSettings(): AppSettings = AppSettings(
        provider = LlmProvider.fromWire(this[Keys.PROVIDER]),
        groqApiKey = this[Keys.GROQ_KEY].orEmpty(),
        geminiApiKey = this[Keys.GEMINI_KEY].orEmpty(),
        groqModel = this[Keys.GROQ_MODEL] ?: LlmProvider.GROQ.defaultModel,
        geminiModel = retiredGemini(this[Keys.GEMINI_MODEL]),
        systemPrompt = prompt(this[Keys.SYSTEM_PROMPT], this[Keys.PROMPT_VERSION]),
        speakReplies = this[Keys.SPEAK_REPLIES] ?: true,
        alwaysListening = this[Keys.ALWAYS_LISTENING] ?: false,
        speechLanguage = SpeechLanguage.fromTag(this[Keys.SPEECH_LANGUAGE]),
        wakeWord = this[Keys.WAKE_WORD]?.takeIf { it.isNotBlank() } ?: Defaults.WAKE_WORD,
        safeMode = this[Keys.SAFE_MODE] ?: true,
    )

    /**
     * A prompt saved before the action protocol existed asks for a different
     * reply shape, which silently disables every action. Those are replaced by
     * the current default; anything saved by 2.x is kept word for word.
     */
    private fun prompt(stored: String?, version: Int?): String {
        if (version == null || version < CURRENT_PROMPT_VERSION) return Defaults.SYSTEM_PROMPT
        return stored ?: Defaults.SYSTEM_PROMPT
    }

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

    /** Models that exist but are too slow to answer a spoken command. */
    private val SLOW_GEMINI = setOf(
        "gemini-3.8-flash",
        "gemini-3.7-flash",
        "gemini-3.6-flash",
        "gemini-3.5-flash",
        "gemini-flash-latest",
        "gemini-pro-latest",
    )

    private companion object {
        /** Bump when the reply shape the prompt asks for changes. */
        const val CURRENT_PROMPT_VERSION = 3
    }

    private object Keys {
        val PROVIDER = stringPreferencesKey("provider")
        val GROQ_KEY = stringPreferencesKey("groq_key")
        val GEMINI_KEY = stringPreferencesKey("gemini_key")
        val GROQ_MODEL = stringPreferencesKey("groq_model")
        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
        val SYSTEM_PROMPT = stringPreferencesKey("system_prompt")
        val SPEAK_REPLIES = booleanPreferencesKey("speak_replies")
        val ALWAYS_LISTENING = booleanPreferencesKey("always_listening")
        val SPEECH_LANGUAGE = stringPreferencesKey("speech_language")
        val WAKE_WORD = stringPreferencesKey("wake_word")
        val SAFE_MODE = booleanPreferencesKey("safe_mode")
        val MIGRATED_V2 = booleanPreferencesKey("migrated_v2")
        val PROMPT_VERSION = intPreferencesKey("prompt_version")
    }
}
