package com.pocketagent.terminal

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Stub sesji terminala — do czasu decyzji o bibliotece PTY (SPEC §10 pkt 4).
 * Echo lokalne, bez prawdziwego procesu.
 */
class StubTerminalSession(
    override val id: String,
    override val title: String,
    val workingDir: String
) : TerminalSession {

    private val _output = MutableSharedFlow<String>(extraBufferCapacity = 64)
    override val output: SharedFlow<String> = _output.asSharedFlow()

    init {
        _output.tryEmit("PocketAgent shell — $workingDir\r\n$ ")
    }

    override fun write(input: String) {
        _output.tryEmit(input + "\r\n$ ")
    }

    override fun resize(columns: Int, rows: Int) { /* stub */ }

    override fun close() { /* stub */ }
}
