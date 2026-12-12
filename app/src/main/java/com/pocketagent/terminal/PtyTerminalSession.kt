package com.pocketagent.terminal

import android.util.Log
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Prawdziwa sesja terminala na PTY (F-80). JNI (PtyNative) tylko do operacji
 * na fd, których android.system.Os nie wystawia (unlockpt, TIOCGPTN,
 * TIOCSWINSZ, read/write).
 *
 * Master: /dev/ptmx otwierany natywnie, od razu odblokowany (bez unlockpt
 * slave otwiera się z EIO). Numer pts z TIOCGPTN, ścieżka slave to
 * /dev/pts/<n>. Dziecko przez `setsid sh` — otwarty przez nie slave staje się
 * terminalem sterującym, więc Ctrl-C i tryby full-screen (vi, tput) działają.
 */
class PtyTerminalSession(
    override val id: String,
    override val title: String,
    workingDir: String
) : TerminalSession {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _output = MutableSharedFlow<String>(replay = MAX_OUTPUT_MESSAGES, extraBufferCapacity = MAX_OUTPUT_MESSAGES)
    override val output: SharedFlow<String> = _output.asSharedFlow()

    private val ptsPath: String
    private val shell: Process
    private var masterFd = -1
    private val closed = AtomicBoolean(false)

    init {
        masterFd = PtyNative.openPty()
        if (masterFd < 0) throw IOException("Nie udało się otworzyć /dev/ptmx")
        ptsPath = "/dev/pts/${PtyNative.ptsNumber(masterFd)}"
        shell = try {
            spawnShell(workingDir)
        } catch (e: Exception) {
            Log.e("PtySession", "spawnShell failed", e)
            throw IOException("Nie udało się uruchomić shell: ${e.message}")
        }
        try {
            PtyNative.setWinsize(masterFd, DEFAULT_ROWS, DEFAULT_COLUMNS)
        } catch (e: Exception) {
            Log.w("PtySession", "setWinsize failed (non-fatal): ${e.message}")
        }
        pumpOutput()
        _output.tryEmit("PocketCode PTY: ${File(workingDir).name}\r\n")
    }

    override fun write(input: String) {
        if (closed.get()) return
        scope.launch(Dispatchers.IO) {
            try {
                PtyNative.writeFd(masterFd, input.toByteArray(Charsets.UTF_8))
            } catch (e: Exception) {
                _output.tryEmit("\r\n[blad zapisu: ${e.message}]\r\n")
            }
        }
    }

    override fun resize(columns: Int, rows: Int) {
        if (closed.get()) return
        scope.launch(Dispatchers.IO) {
            try {
                PtyNative.setWinsize(masterFd, rows, columns)
            } catch (_: Exception) {
                // rozmiar bez zmiany
            }
        }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        try { shell.destroy() } catch (_: Exception) { }
        try { PtyNative.closeFd(masterFd) } catch (_: Exception) { }
        scope.cancel()
    }

    private fun pumpOutput() {
        scope.launch(Dispatchers.IO) {
            val buffer = ByteArray(4096)
            try {
                while (!closed.get()) {
                    val n = PtyNative.readFd(masterFd, buffer)
                    if (n <= 0) break
                    _output.emit(String(buffer, 0, n, Charsets.UTF_8))
                }
            } catch (_: Exception) {
                // master zamknięty lub proces umarł — koniec sesji
            }
            _output.emit("\r\n[sesja zakonczona]\r\n")
        }
    }

    private fun spawnShell(workingDir: String): Process {
        val pb = ProcessBuilder(
            "setsid", "sh", "-c",
            "exec 0<>'$ptsPath' 1>&0 2>&0; cd '$workingDir' 2>/dev/null; exec /system/bin/sh -i"
        )
        pb.environment()["TERM"] = "xterm-256color"
        return pb.start()
    }

    companion object {
        const val DEFAULT_COLUMNS = 80
        const val DEFAULT_ROWS = 24
        const val MAX_OUTPUT_MESSAGES = 1000
    }
}
