package io.github.shihabxpro.rootvoice.assistant

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import io.github.shihabxpro.rootvoice.access.RootVoiceAccessibility
import io.github.shihabxpro.rootvoice.actions.ActionExecutor
import io.github.shihabxpro.rootvoice.actions.ActionParser
import io.github.shihabxpro.rootvoice.actions.ActionResult
import io.github.shihabxpro.rootvoice.actions.AssistantAction
import io.github.shihabxpro.rootvoice.actions.AssistantPrompt
import io.github.shihabxpro.rootvoice.data.AppSettings
import io.github.shihabxpro.rootvoice.data.SettingsRepository
import io.github.shihabxpro.rootvoice.data.SpeechLanguage
import io.github.shihabxpro.rootvoice.llm.ChatMessage
import io.github.shihabxpro.rootvoice.llm.LlmClient
import io.github.shihabxpro.rootvoice.llm.LlmException
import io.github.shihabxpro.rootvoice.root.CommandGuard
import io.github.shihabxpro.rootvoice.root.RootShell
import io.github.shihabxpro.rootvoice.root.RootState
import io.github.shihabxpro.rootvoice.voice.VoiceState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * The assistant itself: turns speech or typed text into a model turn, performs
 * at most one action, keeps a small conversational memory and reports receipts.
 *
 * It is owned by the Application, not an Activity, so the listening service can
 * complete a request while the user is in another app.
 */
class AssistantEngine(
    private val context: Context,
    private val settingsRepo: SettingsRepository,
    private val root: RootShell,
    private val executor: ActionExecutor,
    private val speech: SpeechOutput,
    private val llmFactory: (AppSettings) -> LlmClient,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(AssistantState())
    val state: StateFlow<AssistantState> = _state.asStateFlow()

    private val history = ArrayDeque<ChatMessage>()
    private val undoActions = mutableMapOf<Long, suspend () -> Unit>()
    private var receiptId = 0L
    private var requestJob: Job? = null
    private var speakingWatchdog: Job? = null
    private var lastPrompt: String? = null

    @Volatile
    private var current = AppSettings()

    val speechLanguage: SpeechLanguage get() = current.speechLanguage
    val wakeWord: String get() = current.wakeWord

    init {
        speech.onSpeaking = { talking ->
            _state.update { it.copy(speaking = talking) }
            if (!talking) speakingWatchdog?.cancel()
        }

        scope.launch {
            settingsRepo.settings.collect { value ->
                current = value
                _state.update {
                    it.copy(
                        engineLabel = "${value.provider.label} · ${value.activeModel}",
                        configured = value.isConfigured(),
                        alwaysListening = value.alwaysListening,
                        wakeWord = value.wakeWord,
                    )
                }
            }
        }

        scope.launch { refreshEnvironment() }
    }

    fun submit(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return

        requestJob?.cancel()
        speech.stop()

        val settings = current
        if (!settings.isConfigured()) {
            _state.update {
                it.copy(
                    transcript = trimmed,
                    busy = false,
                    reply = "",
                    error = "API কী দেওয়া নেই — সেটিংসে গিয়ে কী যোগ করো",
                )
            }
            return
        }

        lastPrompt = trimmed
        _state.update {
            it.copy(
                transcript = trimmed,
                busy = true,
                speaking = false,
                error = null,
                pending = null,
                reply = "",
            )
        }
        requestJob = scope.launch { respond(trimmed, settings) }
    }

    fun retry() {
        lastPrompt?.let(::submit)
    }

    fun undo(id: Long) {
        val action = undoActions.remove(id) ?: return
        scope.launch {
            try {
                action()
                _state.update {
                    it.copy(
                        receipts = it.receipts.filterNot { receipt -> receipt.id == id },
                        reply = "আগের অবস্থায় ফিরিয়ে দিয়েছি।",
                    )
                }
            } catch (t: Throwable) {
                _state.update { it.copy(error = "আনডো করা গেল না: ${t.message ?: "অজানা কারণ"}") }
            }
        }
    }

    fun confirmShell() {
        val pending = _state.value.pending ?: return
        _state.update { it.copy(pending = null, busy = true, error = null) }
        scope.launch {
            val result = executor.runShell(pending.command)
            val receipt = publish(result)
            val spoken = if (result.ok) "হয়ে গেছে।" else "কমান্ডটা চলেনি।"
            val willSpeak = current.speakReplies
            _state.update {
                it.copy(
                    busy = false,
                    reply = spoken,
                    receipts = listOf(receipt) + it.receipts,
                    speaking = willSpeak,
                    error = if (result.ok) null else result.detail?.take(300),
                )
            }
            if (willSpeak) speak(spoken)
        }
    }

    fun cancelShell() {
        if (_state.value.pending == null) return
        _state.update { it.copy(pending = null, reply = "বাতিল করেছি।") }
    }

    fun stopSpeaking() = speech.stop()

    fun setAlwaysListening(enabled: Boolean) {
        scope.launch {
            settingsRepo.update { it.copy(alwaysListening = enabled) }
            if (enabled) {
                if (hasMicrophone()) {
                    ListeningService.start(context)
                } else {
                    _state.update { it.copy(error = "মাইক অনুমতি দরকার") }
                }
            } else {
                ListeningService.stop(context)
            }
        }
    }

    fun testVoice() {
        speak("হ্যালো, আমি রুটভয়েস। বলো, কী করতে হবে?")
    }

    fun report(message: String) {
        _state.update { it.copy(error = message) }
    }

    fun onVoicePartial(text: String) {
        _state.update { it.copy(transcript = text, error = null) }
    }

    fun onVoiceState(state: VoiceState) {
        _state.update {
            it.copy(listening = state == VoiceState.LISTENING || state == VoiceState.PROCESSING)
        }
    }

    fun onVoiceError(message: String) {
        _state.update { it.copy(error = message, listening = false) }
    }

    fun prompted() {
        _state.update { it.copy(transcript = "", error = null) }
    }

    fun refreshUiPermissions() {
        _state.update {
            it.copy(
                configured = current.isConfigured(),
                accessibility = RootVoiceAccessibility.isEnabled(context),
                overlay = Settings.canDrawOverlays(context),
                alwaysListening = current.alwaysListening,
            )
        }
    }

    suspend fun refreshEnvironment() {
        val rootState = withContext(Dispatchers.IO) { root.probe() }
        _state.update {
            it.copy(
                rootState = rootState,
                accessibility = RootVoiceAccessibility.isEnabled(context),
                overlay = Settings.canDrawOverlays(context),
                configured = current.isConfigured(),
            )
        }
    }

    fun probeRoot() {
        scope.launch { refreshEnvironment() }
    }

    // ------------------------------------------------------------- internals

    private suspend fun respond(text: String, settings: AppSettings) {
        try {
            val prompt = AssistantPrompt.build(settings, deviceFacts())
            val messages = history.toList() + ChatMessage(ChatMessage.Role.USER, text)
            val raw = llmFactory(settings).complete(messages, prompt)
            val parsed = ActionParser.parse(raw)
            remember(text, parsed.say)

            var receipt: ReceiptUi? = null
            var spoken = parsed.say
            val action = parsed.action

            when {
                action == null -> Unit

                action.name == "shell" -> {
                    prepareShell(action, settings)
                    spoken = parsed.say.ifBlank { "কমান্ডটা চালানোর আগে অনুমতি দাও।" }
                }

                else -> {
                    val result = executor.execute(action)
                    receipt = publish(result)
                    if (parsed.say.isBlank()) spoken = result.receipt
                }
            }

            val willSpeak = settings.speakReplies && spoken.isNotBlank()
            _state.update {
                it.copy(
                    busy = false,
                    reply = spoken,
                    receipts = receipt?.let { done -> listOf(done) + it.receipts } ?: it.receipts,
                    speaking = willSpeak,
                )
            }
            if (willSpeak) speak(spoken)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (t: Throwable) {
            val willSpeak = settings.speakReplies
            _state.update {
                it.copy(
                    busy = false,
                    reply = "",
                    error = friendly(t),
                    speaking = willSpeak,
                )
            }
            if (willSpeak) speak("কিছু একটা সমস্যা হয়েছে।")
        }
    }

    private fun publish(result: ActionResult): ReceiptUi {
        val id = ++receiptId
        val undo = result.undo
        val undoLabel = result.undoLabel?.takeIf { undo != null }
        if (undoLabel != null && undo != null) {
            undoActions[id] = undo
        }
        return ReceiptUi(
            id = id,
            ok = result.ok,
            title = result.receipt,
            detail = result.detail,
            undoLabel = undoLabel,
            mono = result.mono,
        )
    }

    private suspend fun prepareShell(action: AssistantAction, settings: AppSettings) {
        val command = action.string("command").orEmpty()
        if (command.isBlank()) {
            _state.update { it.copy(error = "কমান্ডটা খালি এসেছে") }
            return
        }

        val risk = CommandGuard.classify(command)
        if (risk == CommandGuard.Risk.DESTRUCTIVE) {
            _state.update { it.copy(error = "ধ্বংসাত্মক কমান্ড আটকানো হয়েছে।") }
            return
        }
        if (settings.safeMode && !CommandGuard.allowedInSafeMode(command)) {
            _state.update {
                it.copy(error = "শুধু-পাঠ্য মোডে এই কমান্ড চলবে না — সেটিংস থেকে মোডটা বন্ধ করো।")
            }
            return
        }

        val rootState = if (root.state == RootState.GRANTED) RootState.GRANTED else root.probe()
        _state.update { it.copy(rootState = rootState) }
        if (rootState != RootState.GRANTED) {
            _state.update {
                it.copy(
                    error = "রুট অনুমতি পাওয়া যায়নি — root ম্যানেজারে এই অ্যাপকে অনুমতি দাও।",
                )
            }
            return
        }

        _state.update {
            it.copy(pending = PendingShell(command, CommandGuard.describe(risk)))
        }
    }

    private fun remember(text: String, say: String) {
        history.addLast(ChatMessage(ChatMessage.Role.USER, text))
        if (say.isNotBlank()) history.addLast(ChatMessage(ChatMessage.Role.ASSISTANT, say))
        while (history.size > 8) history.removeFirst()
    }

    private fun speak(text: String) {
        if (text.isBlank()) {
            _state.update { it.copy(speaking = false) }
            return
        }
        _state.update { it.copy(speaking = true) }
        speakingWatchdog?.cancel()
        speakingWatchdog = scope.launch {
            delay(30_000)
            if (_state.value.speaking) _state.update { it.copy(speaking = false) }
        }
        speech.speak(text, current.speechLanguage)
    }

    private fun deviceFacts(): String {
        val now = Calendar.getInstance()
        val date = SimpleDateFormat("d MMMM yyyy, EEEE", Locale("bn", "BD")).format(now.time)
        val time = SimpleDateFormat("HH:mm", Locale.US).format(now.time)
        val battery = batteryPercent()
        return buildString {
            append("আজ: ").append(date).append('\n')
            append("এখন: ").append(time).append('\n')
            append("ব্যাটারি: ").append(if (battery >= 0) "$battery%" else "অজানা").append('\n')
            append("রুট: ").append(if (root.state == RootState.GRANTED) "আছে" else "নেই").append('\n')
            append("অ্যাক্সেসিবিলিটি: ")
                .append(if (RootVoiceAccessibility.isEnabled(context)) "চালু" else "বন্ধ")
        }
    }

    private fun batteryPercent(): Int {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return -1
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        return if (level >= 0 && scale > 0) level * 100 / scale else -1
    }

    private fun friendly(t: Throwable): String = when (t) {
        is LlmException -> t.message ?: "মডেল উত্তর দেয়নি"
        else -> t.message?.takeIf { it.isNotBlank() } ?: "নেটওয়ার্কে সমস্যা হয়েছে"
    }

    private fun hasMicrophone(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
}
