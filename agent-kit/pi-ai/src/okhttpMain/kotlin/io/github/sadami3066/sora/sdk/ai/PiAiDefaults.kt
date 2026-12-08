package io.github.sadami3066.sora.sdk.ai

import io.github.sadami3066.sora.sdk.ai.http.HttpTransport
import io.github.sadami3066.sora.sdk.ai.http.okHttpTransport

fun defaultHttpTransport(): HttpTransport = okHttpTransport()

fun createDefaultModels(): Models = createModels(defaultHttpTransport())
