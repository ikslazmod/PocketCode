package com.pocketagent.terminal

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Zarządzanie sesjami terminala (F-81): lista, tworzenie, przełączanie, zamykanie.
 */
@Singleton
class TerminalManager @Inject constructor() {

    private val _sessions = MutableStateFlow<List<TerminalSession>>(emptyList())
    val sessions: StateFlow<List<TerminalSession>> = _sessions.asStateFlow()

    private val _activeSessionId = MutableStateFlow<String?>(null)
    val activeSessionId: StateFlow<String?> = _activeSessionId.asStateFlow()

    fun openSession(workingDir: String): TerminalSession {
        // TODO(F-80): prawdziwy PTY przez android-pty / termux-terminal-emulator
        val session = StubTerminalSession(
            id = UUID.randomUUID().toString(),
            title = "shell",
            workingDir = workingDir
        )
        _sessions.value = _sessions.value + session
        _activeSessionId.value = session.id
        return session
    }

    fun setActive(id: String) { _activeSessionId.value = id }

    fun closeSession(id: String) {
        _sessions.value.find { it.id == id }?.close()
        _sessions.value = _sessions.value.filterNot { it.id == id }
        if (_activeSessionId.value == id) {
            _activeSessionId.value = _sessions.value.lastOrNull()?.id
        }
    }
}
