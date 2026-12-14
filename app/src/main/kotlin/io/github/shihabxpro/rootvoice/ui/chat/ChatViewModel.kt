package io.github.shihabxpro.rootvoice.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.shihabxpro.rootvoice.AppContainer
import io.github.shihabxpro.rootvoice.llm.ChatMessage
import io.github.shihabxpro.rootvoice.root.CommandGuard
import io.github.shihabxpro.rootvoice.root.RootState
import io.github.shihabxpro.rootvoice.llm.ReplyParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ChatViewModel(private val container: AppContainer) : ViewModel() {

    private val _ui = MutableStateFlow(ChatUiState())
    val ui: StateFlow<ChatUiState> = _ui.asStateFlow()

    private var nextId = 1L

    /** Kept so the error card can offer an exact re-send. */
    private var lastUserPrompt: String? = null

    init {
        viewModelScope.launch {
            container.settings.settings.collect { settings ->
                _ui.update {
                    it.copy(
                        settings = settings,
                        sttReady = container.voskModels.isReady(),
                        piperReady = container.tts.store.files(
                            settings.ttsVoiceId.ifBlank { io.github.shihabxpro.rootvoice.tts.PiperCatalog.default.id },
                        ) != null,
                    )
                }
            }
        }
        viewModelScope.launch {
            _ui.update { it.copy(rootState = container.root.probe()) }
        }
    }

    fun refreshEnvironment() {
        viewModelScope.launch { _ui.update { it.copy(rootState = container.root.state) } }
    }

    fun onInputChange(value: String) {
        _ui.update { it.copy(input = value) }
    }

    fun dismissBanner() {
        _ui.update { it.copy(banner = null) }
    }

    fun send() {
        val state = _ui.value
        val text = state.input.trim()
        if (text.isEmpty() || state.busy) return

        if (!state.settings.isConfigured()) {
            _ui.update { it.copy(banner = "API কী নেই — সেটিংসে গিয়ে কী যোগ করুন") }
            return
        }

        lastUserPrompt = text
        append(ChatMessageUi(id = nextId++, author = Author.USER, text = text))
        _ui.update { it.copy(input = "", busy = true) }
        requestReply()
    }

    /** Re-run the last question when the provider was busy or the network blipped. */
    fun retry() {
        val state = _ui.value
        if (state.busy || lastUserPrompt == null) return
        if (!state.settings.isConfigured()) {
            _ui.update { it.copy(banner = "API কী নেই — সেটিংসে গিয়ে কী যোগ করুন") }
            return
        }
        _ui.update { current ->
            val trimmed = current.messages.dropLastWhile { it.author == Author.SYSTEM }
            current.copy(
                messages = trimmed.ifEmpty { current.messages },
                busy = true,
                banner = null,
            )
        }
        requestReply()
    }

    private fun requestReply() {
        viewModelScope.launch {
            try {
                val client = container.llm(_ui.value.settings)
                val reply = client.complete(
                    messages = history(),
                    systemPrompt = _ui.value.settings.systemPrompt,
                )
                val parsed = ReplyParser.parse(reply)
                val allowShell = _ui.value.settings.allowShell
                val command = if (allowShell) {
                    parsed.scripts.firstOrNull()?.let { script ->
                        CommandUi(
                            script = script,
                            status = CommandStatus.PROPOSED,
                            risk = CommandGuard.classify(script),
                        )
                    }
                } else {
                    null
                }
                val prose = parsed.prose.ifBlank {
                    if (command != null) "এই কমান্ডটি চালাতে চাইলে অনুমতি দিন।" else reply.trim()
                }
                append(
                    ChatMessageUi(
                        id = nextId++,
                        author = Author.ASSISTANT,
                        text = prose,
                        command = command,
                    ),
                )
                lastUserPrompt = null
                if (_ui.value.settings.speakReplies) speak(prose)
            } catch (t: Throwable) {
                append(
                    ChatMessageUi(
                        id = nextId++,
                        author = Author.SYSTEM,
                        text = t.message ?: t.javaClass.simpleName,
                    ),
                )
            } finally {
                _ui.update { it.copy(busy = false) }
            }
        }
    }

    fun runCommand(messageId: Long) {
        val message = _ui.value.messages.firstOrNull { it.id == messageId } ?: return
        val command = message.command ?: return
        if (command.status != CommandStatus.PROPOSED) return

        val settings = _ui.value.settings
        if (settings.safeMode && !CommandGuard.allowedInSafeMode(command.script)) {
            patchCommand(
                messageId,
                command.copy(
                    status = CommandStatus.BLOCKED,
                    output = "শুধু-পাঠ্য মোড চালু আছে, তাই এই কমান্ড আটকে দেওয়া হলো।",
                ),
            )
            return
        }

        patchCommand(messageId, command.copy(status = CommandStatus.RUNNING))
        viewModelScope.launch {
            if (container.root.state != RootState.GRANTED) container.root.probe()
            val result = container.root.exec(command.script)
            _ui.update { it.copy(rootState = container.root.state) }
            patchCommand(
                messageId,
                command.copy(
                    status = if (result.isSuccess) CommandStatus.DONE else CommandStatus.FAILED,
                    output = result.displayOutput(),
                ),
            )
            if (settings.speakReplies) {
                speak(if (result.isSuccess) "কমান্ড শেষ হয়েছে।" else "কমান্ড ব্যর্থ হয়েছে।")
            }
        }
    }

    fun dismissCommand(messageId: Long) {
        val message = _ui.value.messages.firstOrNull { it.id == messageId } ?: return
        val command = message.command ?: return
        patchCommand(messageId, command.copy(status = CommandStatus.DISMISSED))
    }

    fun speak(text: String) {
        viewModelScope.launch {
            _ui.update { it.copy(speaking = true) }
            val outcome = container.tts.speak(text)
            _ui.update {
                it.copy(
                    speaking = false,
                    banner = if (!outcome.ok) outcome.message else it.banner,
                )
            }
        }
    }

    fun stopSpeech() {
        container.tts.stop()
        _ui.update { it.copy(speaking = false) }
    }

    fun startListening() {
        if (container.speech.isListening) return
        container.speech.start(
            scope = viewModelScope,
            onPartial = { partial ->
                _ui.update { it.copy(listening = true, partial = partial) }
            },
            onFinal = { text ->
                _ui.update { state ->
                    state.copy(
                        input = listOf(state.input.trim(), text.trim())
                            .filter { it.isNotEmpty() }
                            .joinToString(" "),
                        partial = "",
                    )
                }
            },
            onError = { error ->
                _ui.update { it.copy(banner = error, listening = false, partial = "") }
            },
        )
        _ui.update { it.copy(listening = true, partial = "") }
    }

    fun stopListening() {
        container.speech.stop()
        _ui.update { it.copy(listening = false, partial = "") }
    }

    fun clearConversation() {
        _ui.update { it.copy(messages = emptyList()) }
    }

    override fun onCleared() {
        container.speech.stop()
        container.tts.stop()
        super.onCleared()
    }

    private fun append(message: ChatMessageUi) {
        _ui.update { it.copy(messages = it.messages + message) }
    }

    private fun patchCommand(messageId: Long, command: CommandUi) {
        _ui.update { state ->
            state.copy(
                messages = state.messages.map { message ->
                    if (message.id == messageId) message.copy(command = command) else message
                },
            )
        }
    }

    /** Last few turns, with shell output folded in so the model can reason on it. */
    private fun history(): List<ChatMessage> = _ui.value.messages
        .takeLast(12)
        .mapNotNull { message ->
            when (message.author) {
                Author.USER -> ChatMessage(ChatMessage.Role.USER, message.text)
                Author.ASSISTANT -> {
                    val command = message.command
                    val output = command?.output?.takeIf {
                        command.status == CommandStatus.DONE || command.status == CommandStatus.FAILED
                    }
                    val content = buildString {
                        append(message.text)
                        if (output != null) {
                            append("\n\nশেল আউটপুট:\n```\n")
                            append(output.take(4_000))
                            append("\n```")
                        }
                    }
                    ChatMessage(ChatMessage.Role.ASSISTANT, content)
                }

                Author.SYSTEM -> null
            }
        }
}
