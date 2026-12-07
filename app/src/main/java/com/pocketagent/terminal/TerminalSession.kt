package com.pocketagent.terminal

/**
 * Sesja terminala PTY (F-80, F-81).
 *
 * Decyzja po spike (SPEC §10 pkt 4): android-pty vs termux-terminal-emulator.
 * Interfejs celowo wąski — pod spodem może siedzieć dowolna biblioteka PTY.
 */
interface TerminalSession {
    val id: String
    val title: String

    /** Strumień wyjścia terminala (VT100/ANSI). */
    val output: kotlinx.coroutines.flow.SharedFlow<String>

    /** Wyślij surowe wejście (klawisze, Ctrl-C jako 0x03 itd.). */
    fun write(input: String)

    /** Zmień rozmiar terminala (kolumny, wiersze). */
    fun resize(columns: Int, rows: Int)

    fun close()
}
