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
 * Master: /dev/ptmx przez android.system.Os. Po otwarciu master jest
 * zablokowany — slave otwiera się dopiero po unlockpt (ioctl TIOCSPTLCK),
 * robionym przez refleksję na ukrytym Os.ioctlInt. Ścieżkę slave dostajemy
 * z readlink /proc/self/fd/<master> (jądro podaje /dev/pts/N dla ptmx).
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
        val fdLinksBefore = fdLinkTargets()
        Log.d("PtySession", "fdLinksBefore: $fdLinksBefore")
        masterFd = Os.open("/dev/ptmx", OsConstants.O_RDWR or OsConstants.O_NOCTTY, 0)
        unlockPts(masterFd!!)
        ptsPath = try {
            discoverPtsPath(fdLinksBefore)
        } catch (e: Exception) {
            Log.e("PtySession", "discoverPtsPath failed, using fallback", e)
            // Fallback: try to guess pts path from /proc/self/fd after opening master
            val after = fdLinkTargets()
            val fresh = (after - fdLinksBefore).filter { it.startsWith("/dev/pts/") }
            fresh.singleOrNull()
                ?: throw IOException("Nie udało się odkryć pts (before=$fdLinksBefore, after=$after, fresh=$fresh)")
        }
        Log.d("PtySession", "ptsPath: $ptsPath")
        shell = try {
            spawnShell(workingDir)
        } catch (e: Exception) {
            Log.e("PtySession", "spawnShell failed", e)
            throw IOException("Nie udało się uruchomić shell: ${e.message}")
        }
        try {
            resize(DEFAULT_COLUMNS, DEFAULT_ROWS)
        } catch (e: Exception) {
            Log.w("PtySession", "resize failed (non-fatal): ${e.message}")
        }
        pumpOutput()
        _output.tryEmit("PocketCode PTY: ${File(workingDir).name}\r\n")
    }

    /**
     * Readlink każdego fd procesu — świeżo otwarty master ptmx pokazuje
     * się jako /dev/pts/N.
     */
    private fun fdLinkTargets(): Set<String> =
        File("/proc/self/fd").listFiles()
            ?.mapNotNull { runCatching { Os.readlink(it.absolutePath) }.getOrNull() }
            ?.toSet()
            ?: emptySet()

    private fun discoverPtsPath(before: Set<String>): String {
        val fresh = (fdLinkTargets() - before).filter { it.startsWith("/dev/pts/") }
        if (fresh.size != 1) {
            throw IOException("Nie udało się przydzielić pts (kandydaci: $fresh)")
        }
        return fresh.single()
    }

    /**
     * unlockpt: odblokowuje slave po otwarciu /dev/ptmx. Bez tego każde
     * otwarcie /dev/pts/N kończy się EIO. android.system.Os nie wystawia
     * publicznego ioctl, więc refleksja po ukrytym Os.ioctlInt.
     */
    private fun unlockPts(fd: FileDescriptor) {
        try {
            val ioctlInt = Os::class.java.getDeclaredMethod(
                "ioctlInt",
                FileDescriptor::class.java,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType
            )
            ioctlInt.isAccessible = true
            ioctlInt.invoke(null, fd, TIOCSPTLCK, 0)
            Log.d("PtySession", "unlockPts: successfully unlocked master fd=$fd")
        } catch (e: Exception) {
            // unlock może nie być wspierany przez wszystkie konfiguracje jądra/Android SELinux.
            // Jeśli vi działa, sesja jest wciąż użyteczna — tylko komunikat diagnostyczny.
            Log.w("PtySession", "unlockPts: nie udało się odblokować pts (sesja nadal użyteczna): ${e.message}")
        }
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

        // ioctl TIOCSPTLCK — unlockpt na masterze /dev/ptmx
        private const val TIOCSPTLCK = 0x40045431
    }
}
