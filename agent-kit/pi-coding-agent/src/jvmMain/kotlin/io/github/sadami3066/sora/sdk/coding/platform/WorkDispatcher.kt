package io.github.sadami3066.sora.sdk.coding

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

actual fun platformWorkDispatcher(): CoroutineDispatcher = Dispatchers.IO
