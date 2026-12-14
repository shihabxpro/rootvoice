package io.github.shihabxpro.rootvoice

import android.content.Context
import io.github.shihabxpro.rootvoice.data.AppSettings
import io.github.shihabxpro.rootvoice.data.SettingsRepository
import io.github.shihabxpro.rootvoice.llm.LlmClient
import io.github.shihabxpro.rootvoice.llm.LlmFactory
import io.github.shihabxpro.rootvoice.root.RootShell
import io.github.shihabxpro.rootvoice.stt.VoskModelManager
import io.github.shihabxpro.rootvoice.stt.VoskSpeech
import io.github.shihabxpro.rootvoice.tts.TtsRouter

/**
 * Hand-rolled dependency graph. Six objects do not justify an annotation
 * processor, and keeping construction explicit means the CI build has no
 * generated-code step that can fail on a fresh runner.
 */
class AppContainer(context: Context) {

    val appContext: Context = context.applicationContext

    val settings = SettingsRepository(appContext)
    val root = RootShell()
    val voskModels = VoskModelManager(appContext)
    val speech = VoskSpeech(appContext, voskModels)
    val tts = TtsRouter(appContext, settings)

    fun llm(settings: AppSettings): LlmClient = LlmFactory.create(settings)
}
