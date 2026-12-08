package com.pocketagent.terminal

import android.util.Log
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

    /**
     * Creates a new terminal session, gracefully handling PTY allocation failures.
     * Throws TerminalSessionCreationException if the session cannot be created.
     */
    fun openSession(workingDir: String): TerminalSession {
        try {
            val session = PtyTerminalSession(
                id = UUID.randomUUID().toString(),
                title = "shell",
                workingDir = workingDir
            )
            _sessions.value = _sessions.value + session
            _activeSessionId.value = session.id
            return session
        } catch (e: Exception) {
            Log.e("TerminalManager", "Failed to open session", e)
            throw TerminalSessionCreationException(
                "Nie udało się utworzyć sesji terminala: ${e.message} (${e.javaClass.simpleName})",
                cause = e
            )
        }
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

/**
 * Wyjątek rzucany gdy nie można utworzyć sesji terminala.
 */
class TerminalSessionCreationException(
    override val message: String,
    override val cause: Throwable? = null
) : Exception(message, cause)