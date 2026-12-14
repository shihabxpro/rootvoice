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

/**
 * Hand-rolled dependency graph. Keeping construction explicit means the CI
 * build has no generated-code step that can fail on a fresh runner.
 */
class AppContainer(context: Context) {

    val appContext: Context = context.applicationContext

    val settings = SettingsRepository(appContext)
    val root = RootShell()
    val speech = SpeechOutput(appContext)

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
