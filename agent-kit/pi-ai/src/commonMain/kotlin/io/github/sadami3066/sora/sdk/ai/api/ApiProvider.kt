package io.github.sadami3066.sora.sdk.ai.api

import io.github.sadami3066.sora.sdk.ai.AssistantMessageEventStream
import io.github.sadami3066.sora.sdk.ai.Model
import io.github.sadami3066.sora.sdk.ai.SimpleStreamOptions
import io.github.sadami3066.sora.sdk.ai.StreamOptions
import io.github.sadami3066.sora.sdk.ai.TranscriptContext

interface ApiProvider {
    val api: String

    suspend fun stream(
        model: Model,
        context: TranscriptContext,
        options: StreamOptions,
    ): AssistantMessageEventStream

    suspend fun streamSimple(
        model: Model,
        context: TranscriptContext,
        options: SimpleStreamOptions,
    ): AssistantMessageEventStream
}
