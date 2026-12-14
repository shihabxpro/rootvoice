package io.github.shihabxpro.rootvoice

import android.content.Context
import io.github.shihabxpro.rootvoice.access.RootVoiceAccessibility
import io.github.shihabxpro.rootvoice.actions.ActionExecutor
import io.github.shihabxpro.rootvoice.assistant.AssistantEngine
import io.github.shihabxpro.rootvoice.assistant.SpeechOutput
import io.github.shihabxpro.rootvoice.data.SettingsRepository
import io.github.shihabxpro.rootvoice.llm.LlmClient
import io.github.shihabxpro.rootvoice.llm.LlmFactory
import io.github.shihabxpro.rootvoice.root.RootShell
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Hand-rolled dependency graph. Keeping construction explicit means the CI
 * build has no generated-code step that can fail on a fresh runner.
 */
class AppContainer(context: Context) {

    val appContext: Context = context.applicationContext

    val settings = SettingsRepository(appContext)
    val root = RootShell()
    val speech = SpeechOutput(appContext)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        scope.launch { settings.migrateV2() }
    }

    val executor = ActionExecutor(
        context = appContext,
        root = root,
        globalActions = { RootVoiceAccessibility.instance },
    )

    val engine = AssistantEngine(
        context = appContext,
        settingsRepo = settings,
        root = root,
        executor = executor,
        speech = speech,
        llmFactory = { settings -> llm(settings) },
    )

    fun llm(settings: io.github.shihabxpro.rootvoice.data.AppSettings): LlmClient =
        LlmFactory.create(settings)
}
