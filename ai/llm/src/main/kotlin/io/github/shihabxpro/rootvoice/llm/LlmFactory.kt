package io.github.shihabxpro.rootvoice.llm

import io.github.shihabxpro.rootvoice.data.AppSettings
import io.github.shihabxpro.rootvoice.data.LlmProvider
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Picks the transport for the provider chosen in settings. Both clients share
 * one OkHttp instance so connection pools are not duplicated.
 */
object LlmFactory {

    private val sharedHttp: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            // A voice command that takes longer than this has already lost the
            // user's attention; better to say "try again" than to hang.
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    fun create(settings: AppSettings, http: OkHttpClient = sharedHttp): LlmClient =
        when (settings.provider) {
            LlmProvider.GROQ -> GroqClient(
                apiKey = settings.groqApiKey,
                model = settings.activeModel,
                http = http,
            )

            LlmProvider.GEMINI -> GeminiClient(
                apiKey = settings.geminiApiKey,
                model = settings.activeModel,
                http = http,
            )
        }
}
