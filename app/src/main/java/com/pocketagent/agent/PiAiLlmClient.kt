package com.pocketagent.agent

import com.pocketagent.domain.model.LlmConfig
import com.pocketagent.domain.repo.LlmClient
import io.github.sadami3066.sora.sdk.ai.AssistantMessageEventStream
import io.github.sadami3066.sora.sdk.ai.Context
import io.github.sadami3066.sora.sdk.ai.Model
import io.github.sadami3066.sora.sdk.ai.Models
import io.github.sadami3066.sora.sdk.ai.RunSignal
import io.github.sadami3066.sora.sdk.ai.StreamOptions
import io.github.sadami3066.sora.sdk.agent.StreamFn
import io.github.sadami3066.sora.sdk.ai.auth.Credential
import io.github.sadami3066.sora.sdk.ai.auth.CredentialInfo
import io.github.sadami3066.sora.sdk.ai.auth.CredentialStore
import io.github.sadami3066.sora.sdk.ai.defaultHttpTransport
import io.github.sadami3066.sora.sdk.ai.http.HttpTransport
import io.github.sadami3066.sora.sdk.coding.models.CustomModelConfig
import io.github.sadami3066.sora.sdk.coding.models.CustomProviderConfig
import io.github.sadami3066.sora.sdk.coding.models.ProviderComposer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import javax.inject.Inject
import javax.inject.Singleton
import java.net.HttpURLConnection
import java.net.URL

/**
 * Adapter Etapu 2 integracji SuperPI: nasza konfiguracja LLM (DataStore + klucze
 * w SecurePrefs) jako [CustomProviderConfig] składana przez SDK [ProviderComposer]
 * w [Models], a wywołania idą przez `Models.stream`.
 *
 * SDK nie zapisuje żadnych sekretów: credential store jest pustą implementacją
 * in-memory, a klucz trafia wyłącznie przez naszą konfigurację i opcje wywołania.
 */
@Singleton
class PiAiLlmClient @Inject constructor() : LlmClient {
    private val transport: HttpTransport by lazy { defaultHttpTransport() }

    /** Składa [Models] z jednym skonfigurowanym dostawcą i rozwiązuje wybrany model. */
    override suspend fun resolve(config: LlmConfig): Pair<Models, Model> {
        val provider = config.provider
        val modelId = config.model.trim()
        val baseUrl = config.baseUrl.trim().trimEnd('/')
        require(modelId.isNotEmpty()) { "Brak modelu dla dostawcy ${provider.displayName}. Ustaw model w Ustawieniach." }
        require(baseUrl.isNotEmpty()) { "Brak adresu API dla dostawcy ${provider.displayName}. Ustaw base URL w Ustawieniach." }

        val isCustom = provider == com.pocketagent.domain.model.LlmProvider.CUSTOM
        val providerConfig = CustomProviderConfig(
            id = provider.id,
            name = provider.displayName,
            baseUrl = baseUrl,
            api = if (isCustom) OPENAI_COMPLETIONS_API else null,
            apiKey = config.apiKey.takeIf { it.isNotBlank() },
            models = listOf(
                CustomModelConfig(
                    id = modelId,
                    name = modelId,
                    api = if (isCustom) OPENAI_COMPLETIONS_API else null,
                    baseUrl = baseUrl,
                    maxTokens = MAX_TOKENS,
                )
            ),
        )
        // ProviderComposer rozwiązuje katalog modeli i kopiuje listę dostawcy;
        // to praca na CPU, więc poza wątkiem UI (pętla i tak działa na Default).
        val models = withContext(Dispatchers.Default) {
            ProviderComposer(transport, NoOpCredentialStore, listOf(providerConfig)).compose()
        }
        val model = models.getModel(provider.id, modelId)
            ?: error("SDK nie utworzył modelu $modelId dla dostawcy ${provider.id}")
        return models to model
    }

    /**
     * Pobiera listę dostępnych modeli z endpointu [baseUrl]/models dostawcy.
     * Obsługuje format OpenAI-kompatybilny: { "data": [ { "id": "..." }, ... ] }.
     * Przy błędzie zwraca pustą listę (użytkownik może wpisać model ręcznie).
     */
    override suspend fun listAvailableModels(config: LlmConfig): List<String> {
        val baseUrl = config.baseUrl.trim().trimEnd('/')
        val apiKey = config.apiKey.takeIf { it.isNotBlank() }
        return withContext(Dispatchers.IO) {
            try {
                val url = URL("$baseUrl/models")
                val connection = url.openConnection()
                if (connection !is HttpURLConnection) {
                    emptyList()
                } else {
                    connection as HttpURLConnection
                    connection.requestMethod = "GET"
                    connection.connectTimeout = 10_000
                    connection.readTimeout = 10_000
                    connection.setRequestProperty("Accept", "application/json")
                    apiKey?.let { connection.setRequestProperty("Authorization", "Bearer $it") }

                    val responseCode = connection.responseCode
                    if (responseCode != 200) {
                        connection.errorStream?.bufferedReader()?.readText()
                            ?.let { e -> System.err.println("Błąd pobierania modeli: $responseCode $e") }
                        emptyList()
                    } else {
                        connection.inputStream.bufferedReader().readText().let { json ->
                            // Proste parsowanie JSON: znajdź wszystkie "id": "..." w tablicy data
                            val modelIds = mutableListOf<String>()
                            val regex = Regex("\"id\"\\s*:\\s*\"([^\"]+)\"")
                            regex.findAll(json).forEach {
                                modelIds.add(it.groupValues[1])
                            }
                            modelIds
                        }
                    }
                }
            } catch (e: Exception) {
                System.err.println("Nie udało się pobrać modeli: ${e.message ?: e.javaClass.simpleName}")
                emptyList()
            }
        }
    }

    suspend fun stream(
        models: Models,
        model: Model,
        config: LlmConfig,
        sessionId: String,
        context: Context,
        signal: RunSignal,
    ): AssistantMessageEventStream = stream(
        models, model, config, sessionId, context,
        StreamOptions(apiKey = config.apiKey, signal = signal),
    )

    /** Wariant z opcjami SDK: dokleja nasz klucz/limit tokenów/sesję, sygnał bierze z opcji pętli. */
    suspend fun stream(
        models: Models,
        model: Model,
        config: LlmConfig,
        sessionId: String,
        context: Context,
        options: StreamOptions,
    ): AssistantMessageEventStream {
        val merged = options.copy(
            apiKey = options.apiKey?.takeIf { it.isNotBlank() } ?: config.apiKey,
            maxTokens = options.maxTokens ?: MAX_TOKENS,
            sessionId = options.sessionId ?: sessionId.takeIf { it.isNotBlank() },
        )
        return models.stream(model, context, merged, options.signal)
    }

    /**
     * [StreamFn] dla pętli `pi-agent` (Etap 3): kontekst SDK jest opakowaniem wiadomości,
     * więc rozpakowujemy go do [Context] dla `Models.stream`.
     */
    override fun streamFn(models: Models, config: LlmConfig, sessionId: String): StreamFn = { model, context, options ->
        stream(
            models,
            model,
            config,
            sessionId,
            Context(messages = context.messages),
            options?.stream ?: StreamOptions(),
        )
    }

    companion object {
        const val MAX_TOKENS: Long = 4096L
        private const val OPENAI_COMPLETIONS_API = "openai-completions"
    }
}

/**
 * Pusty credential store: SDK niczego nie zapisuje na dysku.
 * Jedynym źródłem kluczy jest nasza konfiguracja (SecurePrefs przez repozytorium).
 */
private object NoOpCredentialStore : CredentialStore {
    override fun read(providerId: String): Credential? = null
    override fun readAll(): Map<String, Credential> = emptyMap()
    override fun readApiKey(providerId: String): String? = null
    override fun readEnv(providerId: String): Map<String, String>? = null
    override fun list(): List<CredentialInfo> = emptyList()
    override fun keys(): List<String> = emptyList()
    override fun modify(providerId: String, transform: (Credential?) -> Credential?): Credential? =
        transform(null)
    override fun writeApiKey(providerId: String, key: String, env: Map<String, String>?) = Unit
    override fun write(providerId: String, credential: Credential) = Unit
    override fun writeRawCredential(providerId: String, credential: JsonElement) = Unit
    override fun delete(providerId: String) = Unit
    override fun readRaw(): Map<String, JsonElement> = emptyMap()
}
