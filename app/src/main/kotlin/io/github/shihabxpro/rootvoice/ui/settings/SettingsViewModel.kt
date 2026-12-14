package io.github.shihabxpro.rootvoice.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.shihabxpro.rootvoice.AppContainer
import io.github.shihabxpro.rootvoice.data.LlmProvider
import io.github.shihabxpro.rootvoice.data.TtsEngineChoice
import io.github.shihabxpro.rootvoice.root.RootState
import io.github.shihabxpro.rootvoice.tts.PiperCatalog
import io.github.shihabxpro.rootvoice.tts.PiperVoice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DownloadStatus(
    val label: String,
    val fraction: Float,
    val note: String,
)

data class SettingsUiState(
    val loaded: Boolean = false,
    val provider: LlmProvider = LlmProvider.GROQ,
    val groqKey: String = "",
    val geminiKey: String = "",
    val groqModel: String = LlmProvider.GROQ.defaultModel,
    val geminiModel: String = LlmProvider.GEMINI.defaultModel,
    val systemPrompt: String = "",
    val speakReplies: Boolean = false,
    val allowShell: Boolean = true,
    val safeMode: Boolean = true,
    val ttsChoice: TtsEngineChoice = TtsEngineChoice.AUTO,
    val ttsVoiceId: String = "",
    val speed: Float = 1f,
    val sttModelUrl: String = "",
    val sttReady: Boolean = false,
    val installedVoices: List<String> = emptyList(),
    val rootState: RootState = RootState.UNKNOWN,
    val download: DownloadStatus? = null,
    val notice: String? = null,
    val busy: Boolean = false,
)

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    private val _ui = MutableStateFlow(SettingsUiState())
    val ui: StateFlow<SettingsUiState> = _ui.asStateFlow()

    val voices: List<PiperVoice> = PiperCatalog.voices

    init {
        viewModelScope.launch {
            container.settings.settings.collect { settings ->
                _ui.update { current ->
                    current.copy(
                        loaded = true,
                        provider = settings.provider,
                        groqKey = settings.groqApiKey,
                        geminiKey = settings.geminiApiKey,
                        groqModel = settings.groqModel,
                        geminiModel = settings.geminiModel,
                        systemPrompt = settings.systemPrompt,
                        speakReplies = settings.speakReplies,
                        allowShell = settings.allowShell,
                        safeMode = settings.safeMode,
                        ttsChoice = settings.ttsChoice,
                        ttsVoiceId = settings.ttsVoiceId,
                        speed = settings.piperSpeed,
                        sttModelUrl = settings.sttModelUrl,
                    )
                }
            }
        }
        refreshDeviceState()
    }

    fun refreshDeviceState() {
        viewModelScope.launch {
            _ui.update {
                it.copy(
                    sttReady = container.voskModels.isReady(),
                    installedVoices = container.tts.installedVoiceIds(),
                    rootState = container.root.state,
                )
            }
        }
    }

    fun checkRoot() {
        viewModelScope.launch {
            _ui.update { it.copy(busy = true) }
            val state = container.root.probe()
            _ui.update { it.copy(busy = false, rootState = state) }
        }
    }

    fun onProviderChange(provider: LlmProvider) {
        _ui.update { it.copy(provider = provider) }
        persist { it.copy(provider = provider) }
    }

    fun onGroqKeyChange(value: String) = _ui.update { it.copy(groqKey = value) }
    fun onGeminiKeyChange(value: String) = _ui.update { it.copy(geminiKey = value) }
    fun onGroqModelChange(value: String) = _ui.update { it.copy(groqModel = value) }
    fun onGeminiModelChange(value: String) = _ui.update { it.copy(geminiModel = value) }
    fun onSystemPromptChange(value: String) = _ui.update { it.copy(systemPrompt = value) }
    fun onSttUrlChange(value: String) = _ui.update { it.copy(sttModelUrl = value) }

    fun onSpeakRepliesChange(value: Boolean) {
        _ui.update { it.copy(speakReplies = value) }
        persist { it.copy(speakReplies = value) }
    }

    fun onAllowShellChange(value: Boolean) {
        _ui.update { it.copy(allowShell = value) }
        persist { it.copy(allowShell = value) }
    }

    fun onSafeModeChange(value: Boolean) {
        _ui.update { it.copy(safeMode = value) }
        persist { it.copy(safeMode = value) }
    }

    fun onTtsChoiceChange(choice: TtsEngineChoice) {
        _ui.update { it.copy(ttsChoice = choice) }
        persist { it.copy(ttsChoice = choice) }
    }

    fun onVoiceSelected(id: String) {
        _ui.update { it.copy(ttsVoiceId = id) }
        persist { it.copy(ttsVoiceId = id) }
    }

    fun onSpeedChange(value: Float) {
        _ui.update { it.copy(speed = value) }
    }

    fun onSpeedChangeFinished(value: Float) {
        persist { it.copy(piperSpeed = value) }
    }

    fun save() {
        val state = _ui.value
        viewModelScope.launch {
            container.settings.update {
                it.copy(
                    groqApiKey = state.groqKey.trim(),
                    geminiApiKey = state.geminiKey.trim(),
                    groqModel = state.groqModel.trim().ifBlank { LlmProvider.GROQ.defaultModel },
                    geminiModel = state.geminiModel.trim().ifBlank { LlmProvider.GEMINI.defaultModel },
                    systemPrompt = state.systemPrompt.ifBlank { it.systemPrompt },
                    sttModelUrl = state.sttModelUrl.trim().ifBlank { it.sttModelUrl },
                )
            }
            _ui.update { it.copy(notice = "সংরক্ষিত — পরের উত্তরে প্রযোজ্য") }
        }
    }

    fun downloadVoice(voice: PiperVoice) {
        if (_ui.value.download != null) return
        viewModelScope.launch {
            try {
                container.tts.installVoice(voice) { fraction, note ->
                    _ui.update {
                        it.copy(
                            download = DownloadStatus(
                                label = voice.label,
                                fraction = fraction,
                                note = note,
                            ),
                        )
                    }
                }
                persist { it.copy(ttsVoiceId = voice.id) }
                _ui.update {
                    it.copy(
                        download = null,
                        ttsVoiceId = voice.id,
                        installedVoices = container.tts.installedVoiceIds(),
                        notice = "ভয়েস প্রস্তুত",
                    )
                }
            } catch (t: Throwable) {
                _ui.update {
                    it.copy(
                        download = null,
                        notice = "ডাউনলোড ব্যর্থ: ${t.message ?: t.javaClass.simpleName}",
                    )
                }
            }
        }
    }

    fun removeVoice(id: String) {
        container.tts.removeVoice(id)
        _ui.update {
            it.copy(
                installedVoices = container.tts.installedVoiceIds(),
                notice = "ভয়েস মুছে ফেলা হয়েছে",
            )
        }
    }

    fun downloadSttModel() {
        if (_ui.value.download != null) return
        viewModelScope.launch {
            try {
                container.voskModels.ensureDownloaded(_ui.value.sttModelUrl) { fraction, note ->
                    _ui.update {
                        it.copy(
                            download = DownloadStatus(
                                label = "Vosk মডেল",
                                fraction = fraction,
                                note = note,
                            ),
                        )
                    }
                }
                _ui.update {
                    it.copy(
                        download = null,
                        sttReady = container.voskModels.isReady(),
                        notice = "STT মডেল প্রস্তুত",
                    )
                }
            } catch (t: Throwable) {
                _ui.update {
                    it.copy(
                        download = null,
                        notice = "ডাউনলোড ব্যর্থ: ${t.message ?: t.javaClass.simpleName}",
                    )
                }
            }
        }
    }

    fun testVoice() {
        viewModelScope.launch {
            _ui.update { it.copy(busy = true) }
            val outcome = container.tts.speak("রুটভয়েস প্রস্তুত। এখন কণ্ঠ শোনা যাচ্ছে।")
            _ui.update {
                it.copy(
                    busy = false,
                    notice = if (outcome.ok) "কণ্ঠ: ${outcome.engine}" else outcome.message,
                )
            }
        }
    }

    private fun persist(transform: (io.github.shihabxpro.rootvoice.data.AppSettings) -> io.github.shihabxpro.rootvoice.data.AppSettings) {
        viewModelScope.launch { container.settings.update(transform) }
    }
}
