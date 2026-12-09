package com.pocketagent.domain.repo

import kotlinx.coroutines.flow.StateFlow

interface NetworkRepository {
    val isConnected: StateFlow<Boolean>
}
