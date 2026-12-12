package com.pocketagent.domain.repo

import com.pocketagent.domain.model.LlmConfig
import io.github.sadami3066.sora.sdk.ai.Model
import io.github.sadami3066.sora.sdk.ai.Models
import io.github.sadami3066.sora.sdk.agent.StreamFn

/**
 * Interfejs domenowy dla klienta LLM (Etap 2 integracji SuperPI pi-ai).
 * [PiAiLlmClient] jest jego implementacją.
 */
interface LlmClient {
    /** Składa [Models] z jednym skonfigurowanym dostawcą i rozwiązuje wybrany model. */
    suspend fun resolve(config: LlmConfig): Pair<Models, Model>

    /** [StreamFn] dla pętli `pi-agent` (Etap 3). */
    fun streamFn(models: Models, config: LlmConfig, sessionId: String): StreamFn
}
