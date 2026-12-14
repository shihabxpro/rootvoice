package io.github.shihabxpro.rootvoice.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.shihabxpro.rootvoice.AppContainer
import io.github.shihabxpro.rootvoice.data.AppSettings
import io.github.shihabxpro.rootvoice.data.Defaults
import io.github.shihabxpro.rootvoice.data.LlmProvider
import io.github.shihabxpro.rootvoice.data.SpeechLanguage
import io.github.shihabxpro.rootvoice.root.RootState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUi(
    val draft: AppSettings = AppSettings(),
    val loaded: Boolean = false,
    val micGranted: Boolean = false,
    val notificationsGranted: Boolean = false,
    val accessibility: Boolean = false,
    val overlay: Boolean = false,
    val rootState: RootState = RootState.UNKNOWN,
    val message: String? = null,
)

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    private val _ui = MutableStateFlow(SettingsUi())
    val ui: StateFlow<SettingsUi> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            val stored = container.settings.current()
            _ui.update { it.copy(draft = stored, loaded = true) }
            refreshPermissions()
        }
        viewModelScope.launch {
            container.engine.state.collect { state ->
                _ui.update {
                    it.copy(
                        rootState = state.rootState,
                        accessibility = state.accessibility,
                        overlay = state.overlay,
                    )
                }
            }
        }
    }

    fun refreshPermissions() {
        val context = container.appContext
        val mic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        val notifications = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

        container.engine.refreshUiPermissions()
        _ui.update { it.copy(micGranted = mic, notificationsGranted = notifications) }
    }

    fun setProvider(provider: LlmProvider) {
        _ui.update { it.copy(draft = it.draft.copy(provider = provider)) }
    }

    fun setKey(value: String) {
        _ui.update { state ->
            val draft = state.draft
            state.copy(
                draft = if (draft.provider == LlmProvider.GROQ) {
                    draft.copy(groqApiKey = value.trim())
                } else {
                    draft.copy(geminiApiKey = value.trim())
                },
            )
        }
    }

    fun setModel(value: String) {
        _ui.update { state ->
            val draft = state.draft
            state.copy(
                draft = if (draft.provider == LlmProvider.GROQ) {
                    draft.copy(groqModel = value)
                } else {
                    draft.copy(geminiModel = value)
                },
            )
        }
    }

    fun save() {
        val draft = _ui.value.draft
        viewModelScope.launch {
            container.settings.update { draft }
            _ui.update {
                it.copy(
                    message = if (draft.isConfigured()) {
                        "সংরক্ষিত"
                    } else {
                        "API কী ছাড়া উত্তর আসবে না"
                    },
                )
            }
        }
    }

    fun setSpeakReplies(enabled: Boolean) {
        _ui.update { it.copy(draft = it.draft.copy(speakReplies = enabled)) }
        viewModelScope.launch { container.settings.update { it.copy(speakReplies = enabled) } }
    }

    fun setAlwaysListening(enabled: Boolean) {
        _ui.update { it.copy(draft = it.draft.copy(alwaysListening = enabled)) }
        container.engine.setAlwaysListening(enabled)
    }

    fun setLanguage(language: SpeechLanguage) {
        _ui.update { it.copy(draft = it.draft.copy(speechLanguage = language)) }
        viewModelScope.launch { container.settings.update { it.copy(speechLanguage = language) } }
    }

    fun setWakeWord(value: String) {
        _ui.update { it.copy(draft = it.draft.copy(wakeWord = value)) }
    }

    fun setSafeMode(enabled: Boolean) {
        _ui.update { it.copy(draft = it.draft.copy(safeMode = enabled)) }
        viewModelScope.launch { container.settings.update { it.copy(safeMode = enabled) } }
    }

    fun setPrompt(value: String) {
        _ui.update { it.copy(draft = it.draft.copy(systemPrompt = value)) }
    }

    fun resetPrompt() {
        _ui.update { it.copy(draft = it.draft.copy(systemPrompt = Defaults.SYSTEM_PROMPT)) }
    }

    fun testVoice() = container.engine.testVoice()

    fun probeRoot() {
        _ui.update { it.copy(message = "রুট যাচাই করছি…") }
        container.engine.probeRoot()
    }

    fun consumeMessage() {
        _ui.update { it.copy(message = null) }
    }
}
