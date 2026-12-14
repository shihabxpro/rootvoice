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
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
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
