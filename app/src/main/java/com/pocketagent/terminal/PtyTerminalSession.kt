package com.pocketagent.terminal

import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.util.Log
import java.io.FileDescriptor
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
 * Prawdziwa sesja terminala na PTY (F-80), bez JNI.
 *
 * Master: /dev/ptmx przez android.system.Os. Numer pts wykrywany probierzem:
 * porównujemy zbiór otwalnych węzłów /dev/pts przed i po otwarciu mastera.
 * Dziecko przez `setsid sh` — otwarty przez nie slave staje się terminalem
 * sterującym, więc Ctrl-C i tryby full-screen (vi, tput) działają.
 */
class PtyTerminalSession(
    override val id: String,
    override val title: String,
    workingDir: String
) : TerminalSession {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _output = MutableSharedFlow<String>(extraBufferCapacity = 4096)
    override val output: SharedFlow<String> = _output.asSharedFlow()

    private val ptsPath: String
    private val shell: Process
    private var masterFd: FileDescriptor? = null
    private val closed = AtomicBoolean(false)

    init {

        val before = openablePtsPaths()
        val after = openablePtsPaths()
        try {
            masterFd = Os.open("/dev/ptmx", OsConstants.O_RDWR, 0)
        } catch (e: IOException) {
            // /dev/ptmx may not exist yet; use the first available pseudo-terminal.
            val firstPts = after.firstOrNull()
            if (firstPts == null) {
                throw IOException("Nie udało się otworzyć /dev/ptmx ani nie znaleziono żadnego pts")
            }
            masterFd = Os.open(firstPts, OsConstants.O_RDWR, 0)
        }
        ptsPath = discoverPtsPath(before)
        shell = spawnShell(workingDir)
        pumpOutput()
        _output.tryEmit("PocketCode PTY: ${File(workingDir).name}\r\n")
    }

    /**
     * Nowy pts = węzeł otwieralny po otwarciu mastera, którego nie było
     * w zbiorze sprzed otwarcia. SELinux pozwala otworzyć tylko własne
     * pts, więc cudze węzły odpadają same.
     */
    private fun discoverPtsPath(before: Set<String>): String {
        val after = openablePtsPaths()
        val fresh = after - before
        val exists = mutableListOf<String>()
        for (i in 0 until MAX_PTS_PROBE) {
            val p = "/dev/pts/$i"
            try { Os.stat(p); exists.add(p) } catch (_: Exception) { }
        }
        Log.e("PtySession", "discover: before=$before after=$after fresh=$fresh existingNodes=$exists")
        return fresh.mapNotNull { it.substringAfterLast('/').toIntOrNull()?.let { n -> n to it } }
            .maxByOrNull { it.first }?.second
            ?: throw IOException("Nie udało się przydzielić pts (kandydaci: $fresh)")
    }

    private fun openablePtsPaths(): Set<String> {
        val result = mutableSetOf<String>()
        for (i in 0 until MAX_PTS_PROBE) {
            val path = "/dev/pts/$i"
            try {
                val fd = Os.open(path, OsConstants.O_RDWR or OsConstants.O_NOCTTY, 0)
                Os.close(fd)
                result.add(path)
            } catch (e: Exception) {
                Log.d("PtySession", "probe $path -> ${e.message}")
            }
        }
        return result
    }

    override fun write(input: String) {
        if (closed.get()) return
        scope.launch(Dispatchers.IO) {
            try {
                val bytes = input.toByteArray(Charsets.UTF_8)
                Os.write(masterFd, bytes, 0, bytes.size)
            } catch (e: Exception) {
                _output.tryEmit("\r\n[blad zapisu: ${e.message}]\r\n")
            }
        }
    }

    override fun resize(columns: Int, rows: Int) {
        if (closed.get()) return
        scope.launch(Dispatchers.IO) {
            try {
                ProcessBuilder("stty", "-F", ptsPath, "rows", "$rows", "cols", "$columns")
                    .start()
                    .waitFor()
            } catch (_: Exception) {
                // stty niedostępny — rozmiar bez zmiany
            }
        }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        try { shell.destroy() } catch (_: Exception) { }
        try { Os.close(masterFd) } catch (_: Exception) { }
        scope.cancel()
    }

    private fun pumpOutput() {
        scope.launch(Dispatchers.IO) {
            val buffer = ByteArray(4096)
            try {
                while (!closed.get()) {
                    val n = Os.read(masterFd, buffer, 0, buffer.size)
                    if (n < 0) break
                    if (n > 0) _output.emit(String(buffer, 0, n, Charsets.UTF_8))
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

        // Numeracja pts rośnie systemowo (adbd itd.) i się nie resetuje.
        private const val MAX_PTS_PROBE = 4096
    }
}
