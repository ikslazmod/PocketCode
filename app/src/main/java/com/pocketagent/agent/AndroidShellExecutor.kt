package com.pocketagent.agent

import io.github.sadami3066.sora.sdk.ai.RunSignal
import io.github.sadami3066.sora.sdk.coding.tools.ShellExecutionException
import io.github.sadami3066.sora.sdk.coding.tools.ShellExecutor
import io.github.sadami3066.sora.sdk.coding.tools.ShellResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * Androidowa implementacja [ShellExecutor] z SDK `pi-coding-agent` (Etap 3, wariant A):
 * osobny proces `sh -c` na każde wywołanie narzędzia bash, katalog roboczy = root projektu,
 * stdout/stderr łączone, wynik ograniczony rozmiarem (ogon), twardy limit czasu.
 *
 * Środowisko jest czyszczone z kluczy mogących nieść sekrety (tokeny, klucze API, hasła)
 * oraz zmiennych sesyjnych SDK. Proces jest ubijany po przekroczeniu czasu, przy anulowaniu
 * ([RunSignal]) i przy anulowaniu korutyny wywołującej. PTY użytkownika pozostaje osobną ścieżką.
 */
class AndroidShellExecutor(
    private val cwd: File,
    private val shellPathOverride: String? = null,
    private val environment: Map<String, String> = emptyMap(),
    private val defaultTimeoutSeconds: Long = DEFAULT_TIMEOUT_SECONDS,
    private val maxTimeoutSeconds: Long = MAX_TIMEOUT_SECONDS,
    private val maxOutputChars: Int = MAX_OUTPUT_CHARS,
) : ShellExecutor {

    override suspend fun run(command: String, timeoutSeconds: Long?, signal: RunSignal?): ShellResult {
        signal?.throwIfAborted()
        val effectiveTimeout = (timeoutSeconds ?: defaultTimeoutSeconds)
            .coerceIn(MIN_TIMEOUT_SECONDS, maxTimeoutSeconds.coerceAtLeast(1))
        return withContext(Dispatchers.IO) {
            runBlocking(command, effectiveTimeout, signal)
        }
    }

    private suspend fun runBlocking(command: String, timeoutSeconds: Long, signal: RunSignal?): ShellResult {
        val shell = resolveShell(shellPathOverride)
        val builder = ProcessBuilder(listOf(shell, "-c", command))
        builder.directory(cwd)
        builder.redirectErrorStream(true)
        val env = builder.environment()
        // Wycinamy sekrety i zmienne sesyjne; jawne environment doklejamy dopiero po czyszczeniu.
        env.keys.toList().forEach { key ->
            if (isSensitiveKey(key) || key.startsWith("PI_")) env.remove(key)
        }
        if (env["PATH"].isNullOrBlank()) {
            env["PATH"] = "/system/bin:/system/xbin:/vendor/bin"
        }
        env["PWD"] = cwd.absolutePath
        env.putAll(environment)

        val process = try {
            builder.start()
        } catch (e: IOException) {
            throw ShellExecutionException(e.message ?: "Nie udało się uruchomić shella")
        }
        runCatching { process.outputStream.close() }

        val collector = OutputCollector(maxOutputChars)
        val reader = thread(isDaemon = true, name = "pocketcode-shell-output") {
            readMergedOutput(process.inputStream, collector)
        }
        val unsubscribeAbort = signal?.onAbort { killProcessTree(process) }
        val cancelHandle = currentCoroutineContext().job.invokeOnCompletion { cause ->
            if (cause is CancellationException) killProcessTree(process)
        }
        try {
            val finished = try {
                process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
                killProcessTree(process)
                runCatching { process.waitFor() }
                finishReading(reader, process)
                val out = collector.snapshot()
                return ShellResult(statusText(out.text, "Command aborted"), null, out.truncated)
            }
            if (!finished) {
                killProcessTree(process)
                runCatching { process.waitFor() }
                finishReading(reader, process)
                val out = collector.snapshot()
                return ShellResult(
                    statusText(out.text, "Command timed out after $timeoutSeconds seconds"),
                    null,
                    out.truncated,
                )
            }
            finishReading(reader, process)
            val out = collector.snapshot()
            if (signal?.isAborted == true) {
                return ShellResult(statusText(out.text, "Command aborted"), null, out.truncated)
            }
            val exitCode = runCatching { process.exitValue() }.getOrNull()
            return ShellResult(out.text, exitCode, out.truncated)
        } finally {
            unsubscribeAbort?.invoke()
            cancelHandle.dispose()
            if (process.isAlive) killProcessTree(process)
        }
    }

    private fun readMergedOutput(stream: InputStream, collector: OutputCollector) {
        val reader = stream.reader(Charsets.UTF_8)
        val buffer = CharArray(8192)
        try {
            while (true) {
                val read = reader.read(buffer)
                if (read < 0) break
                collector.append(buffer, read)
            }
        } catch (_: IOException) {
            // strumień mógł zostać zamknięty przy ubijaniu procesu
        } finally {
            runCatching { stream.close() }
        }
    }

    private fun finishReading(reader: Thread, process: Process) {
        reader.join(READER_JOIN_MILLIS)
        if (reader.isAlive) {
            runCatching { process.inputStream.close() }
            reader.join(READER_CLOSE_JOIN_MILLIS)
        }
    }

    private fun resolveShell(customShellPath: String?): String {
        if (customShellPath != null) {
            if (File(customShellPath).exists()) return customShellPath
            throw ShellExecutionException("Shell nie istnieje: $customShellPath")
        }
        for (candidate in listOf("/system/bin/sh", "/bin/sh")) {
            val file = File(candidate)
            if (file.exists() && file.canExecute()) return candidate
        }
        val pathVar = System.getenv("PATH").orEmpty()
        for (dir in pathVar.split(File.pathSeparatorChar)) {
            if (dir.isEmpty()) continue
            val candidate = File(dir, "sh")
            if (candidate.exists() && candidate.canExecute()) return candidate.absolutePath
        }
        return "sh"
    }

    private fun killProcessTree(process: Process) {
        for (handle in processHandles(process)) destroyHandle(handle)
        runCatching { process.destroyForcibly() }
    }

    /** Potomkowie procesu przez refleksję (na Androidzie ProcessHandle bywa niedostępny — wtedy tylko proces główny). */
    private fun processHandles(process: Process): List<Any> {
        return try {
            val handle = Process::class.java.getMethod("toHandle").invoke(process) ?: return emptyList()
            val handleClass = Class.forName("java.lang.ProcessHandle")
            val descendants = handleClass.getMethod("descendants").invoke(handle) ?: return emptyList()
            val elements = Class.forName("java.util.stream.Stream")
                .getMethod("toArray").invoke(descendants) as? Array<*> ?: return emptyList()
            elements.filterNotNull()
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun destroyHandle(handle: Any) {
        try {
            handle.javaClass.getMethod("destroyForcibly").invoke(handle)
        } catch (_: Throwable) {
            // refleksja niedostępna na tej platformie — degradujemy do destroyForcibly procesu głównego
        }
    }

    private fun statusText(output: String, status: String): String {
        val text = if (output.isEmpty()) "(no output)" else output
        return "$text\n\n$status"
    }

    private fun isSensitiveKey(key: String): Boolean {
        val upper = key.uppercase()
        return SENSITIVE_MARKERS.any { marker ->
            upper == marker || upper.endsWith("_$marker") || upper.contains(marker)
        }
    }

    private class OutputCollector(private val maxChars: Int) {
        private val lock = Any()
        private val builder = StringBuilder()

        @Volatile
        private var dropped = false

        fun append(chars: CharArray, length: Int) {
            synchronized(lock) {
                builder.append(chars, 0, length)
                if (builder.length > maxChars * 2) {
                    val cut = builder.length - maxChars
                    builder.delete(0, cut)
                    dropped = true
                }
            }
        }

        fun snapshot(): Collected {
            synchronized(lock) {
                val text = if (builder.length > maxChars) {
                    dropped = true
                    builder.substring(builder.length - maxChars)
                } else {
                    builder.toString()
                }
                return Collected(text, dropped)
            }
        }
    }

    private data class Collected(val text: String, val truncated: Boolean)

    companion object {
        const val DEFAULT_TIMEOUT_SECONDS = 30L
        const val MAX_TIMEOUT_SECONDS = 120L
        const val MIN_TIMEOUT_SECONDS = 1L
        const val MAX_OUTPUT_CHARS = 100_000
        private const val READER_JOIN_MILLIS = 2000L
        private const val READER_CLOSE_JOIN_MILLIS = 500L
        private val SENSITIVE_MARKERS = listOf(
            "TOKEN", "SECRET", "PASSWORD", "PASSWD", "API_KEY", "APIKEY", "PRIVATE_KEY", "ACCESS_KEY",
        )
    }
}
