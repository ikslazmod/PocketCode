package com.pocketagent.agent

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import io.github.sadami3066.sora.sdk.agent.AgentTool
import io.github.sadami3066.sora.sdk.agent.AgentToolResult
import io.github.sadami3066.sora.sdk.ai.TextContent
import io.github.sadami3066.sora.sdk.ai.Tool
import io.github.sadami3066.sora.sdk.coding.tools.bashTool
import kotlinx.serialization.json.jsonObject
import okio.Path.Companion.toPath
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

private fun JsonObjectBuilder.put(key: String, value: String) = put(key, JsonPrimitive(value))

/**
 * Wbudowane narzędzia agenta (F-06, pierwsze 4: read_file, write_file, list_dir, grep).
 * Wszystkie ścieżki są rozwiązywane względem katalogu projektu (sandbox) —
 * wyjście poza root przez ".." lub ścieżkę absolutną jest odrzucane.
 */
@Singleton
class AgentTools @Inject constructor(private val json: Json) {

    data class ToolResult(val text: String, val isError: Boolean = false)

    fun definitions(): List<Tool> = listOf(
        Tool(
            name = "read_file",
            description = "Czyta plik tekstowy z projektu. Opcjonalnie fragment (offset/limit w liniach, 1-based).",
            parameters = buildJsonObject {
                put("type", "object")
                putJsonObject("properties") {
                    put("path", stringSchema("Ścieżka względem katalogu projektu, np. \"app/src/Main.kt\""))
                    put("offset", intSchema("Pierwsza linia do odczytu (1-based, opcjonalnie)"))
                    put("limit", intSchema("Maks. liczba linii (opcjonalnie, domyślnie 2000)"))
                }
                put("required", JsonArray(listOf(JsonPrimitive("path"))))
            }
        ),
        Tool(
            name = "write_file",
            description = "Zapisuje (lub nadpisuje) plik w projekcie, tworząc katalogi po drodze.",
            parameters = buildJsonObject {
                put("type", "object")
                putJsonObject("properties") {
                    put("path", stringSchema("Ścieżka względem katalogu projektu"))
                    put("content", stringSchema("Pełna treść pliku"))
                }
                put("required", JsonArray(listOf(JsonPrimitive("path"), JsonPrimitive("content"))))
            }
        ),
        Tool(
            name = "list_dir",
            description = "Listuje katalog projektu (max 500 wpisów). Katalogi mają końcówkę '/'.",
            parameters = buildJsonObject {
                put("type", "object")
                putJsonObject("properties") {
                    put("path", stringSchema("Katalog względem roota projektu (domyślnie \".\")"))
                }
            }
        ),
        Tool(
            name = "grep",
            description = "Szuka wzorca regex w plikach projektu (max 200 plików, max 100 trafień). Zwraca \"path:linia: treść\".",
            parameters = buildJsonObject {
                put("type", "object")
                putJsonObject("properties") {
                    put("pattern", stringSchema("Wzorzec regex (Java Regex)"))
                    put("path", stringSchema("Plik lub katalog do przeszukania (domyślnie \".\")"))
                    put("max_results", intSchema("Maks. liczba trafień (domyślnie 100)"))
                }
                put("required", JsonArray(listOf(JsonPrimitive("pattern"))))
            }
        )
    )

    /**
     * Narzędzia jako [AgentTool] dla pętli SDK `pi-agent` (Etap 3).
     * Nasze cztery narzędzia plikowe zachowują sandbox względem roota projektu;
     * SDK `bash` doklejamy tylko przy włączonym opt-inie ([bashEnabled]), z androidowym
     * [AndroidShellExecutor] (osobny proces `sh -c`, cwd = root projektu, limit czasu).
     */
    fun agentTools(projectRoot: File, bashEnabled: Boolean): List<AgentTool> {
        val base = definitions().map { def ->
            AgentTool(
                name = def.name,
                description = def.description,
                parameters = def.parameters,
                label = def.name,
                execute = { _, args, _, _ ->
                    val result = execute(def.name, JsonObject(args).toString(), projectRoot)
                    AgentToolResult(content = listOf(TextContent(result.text)), isError = result.isError)
                },
            )
        }
        if (!bashEnabled) return base
        val bash = bashTool(projectRoot.absolutePath.toPath(), AndroidShellExecutor(projectRoot)).asAgentTool()
        return base + bash
    }

    suspend fun execute(name: String, argsJson: String, projectRoot: File): ToolResult {
        val args = try {
            json.parseToJsonElement(argsJson).jsonObject
        } catch (e: Exception) {
            return ToolResult("Nieprawidłowy JSON argumentów: ${e.message}", isError = true)
        }
        val arg = { key: String -> args[key]?.jsonPrimitive?.content }
        return try {
            when (name) {
                "read_file" -> readFile(projectRoot, arg("path").orEmpty(), arg("offset")?.toIntOrNull(), arg("limit")?.toIntOrNull())
                "write_file" -> writeFile(projectRoot, arg("path").orEmpty(), arg("content").orEmpty())
                "list_dir" -> listDir(projectRoot, arg("path")?.ifEmpty { "." } ?: ".")
                "grep" -> grep(projectRoot, arg("pattern").orEmpty(), arg("path")?.ifEmpty { "." } ?: ".", arg("max_results")?.toIntOrNull() ?: 100)
                else -> ToolResult("Nieznane narzędzie: $name", isError = true)
            }
        } catch (e: SecurityException) {
            ToolResult(e.message ?: "Odmowa dostępu", isError = true)
        } catch (e: Exception) {
            ToolResult("Błąd ${name}: ${e.message}", isError = true)
        }
    }

    /** Rozwiązuje ścieżkę względem roota projektu i odrzuca ucieczki z sandboxu. */
    private fun resolve(root: File, path: String): File {
        if (path.isBlank()) throw SecurityException("Pusta ścieżka")
        val base = root.canonicalFile
        val candidate = File(path)
        val resolved = (if (candidate.isAbsolute) candidate else File(base, path)).canonicalFile
        if (resolved != base && !resolved.path.startsWith(base.path + File.separator)) {
            throw SecurityException("Ścieżka poza sandboxem projektu: $path")
        }
        return resolved
    }

    private fun readFile(root: File, path: String, offset: Int?, limit: Int?): ToolResult {
        if (path.isBlank()) return ToolResult("Brak wymaganego argumentu: path", isError = true)
        val file = resolve(root, path)
        if (!file.exists()) return ToolResult("Plik nie istnieje: $path", isError = true)
        if (file.isDirectory) return ToolResult("To katalog, nie plik: $path (użyj list_dir)", isError = true)
        if (file.length() > 5L * 1024 * 1024) return ToolResult("Plik za duży (${file.length()} B), odczytuj fragmentami", isError = true)
        val lines = file.readLines()
        val from = (offset ?: 1).coerceAtLeast(1)
        val maxLines = (limit ?: 2000).coerceIn(1, 2000)
        val slice = lines.drop(from - 1).take(maxLines)
        val header = if (from > 1 || slice.size < lines.size) "// linie $from-${from + slice.size - 1} z ${lines.size}\n" else ""
        return ToolResult(header + slice.joinToString("\n"))
    }

    private fun writeFile(root: File, path: String, content: String): ToolResult {
        if (path.isBlank()) return ToolResult("Brak wymaganego argumentu: path", isError = true)
        val file = resolve(root, path)
        file.parentFile?.mkdirs()
        file.writeText(content)
        return ToolResult("Zapisano ${content.toByteArray().size} B do $path")
    }

    private fun listDir(root: File, path: String): ToolResult {
        val dir = resolve(root, path)
        if (!dir.exists()) return ToolResult("Katalog nie istnieje: $path", isError = true)
        if (!dir.isDirectory) return ToolResult("To plik, nie katalog: $path", isError = true)
        val entries = dir.listFiles()?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))?.take(500).orEmpty()
        if (entries.isEmpty()) return ToolResult("$path/ (pusty katalog)")
        val sb = StringBuilder("$path/\n")
        for (e in entries) {
            sb.append(if (e.isDirectory) "  ${e.name}/" else "  ${e.name} (${e.length()} B)").append('\n')
        }
        return ToolResult(sb.toString().trimEnd())
    }

    private fun grep(root: File, pattern: String, path: String, maxResults: Int): ToolResult {
        if (pattern.isBlank()) return ToolResult("Brak wymaganego argumentu: pattern", isError = true)
        val regex = try {
            Regex(pattern)
        } catch (e: Exception) {
            return ToolResult("Nieprawidłowy regex: ${e.message}", isError = true)
        }
        val target = resolve(root, path)
        if (!target.exists()) return ToolResult("Ścieżka nie istnieje: $path", isError = true)
        val files = mutableListOf<File>()
        fun collect(f: File) {
            if (files.size >= 200) return
            if (f.isDirectory) {
                if (f.name == ".git" || f.name == "build" || f.name == ".gradle") return
                f.listFiles()?.forEach { collect(it) }
            } else if (f.length() <= 512L * 1024 && !isBinaryName(f.name)) {
                files.add(f)
            }
        }
        collect(target)
        val sb = StringBuilder()
        var hits = 0
        outer@ for (f in files) {
            val lines = try { f.readLines() } catch (_: Exception) { continue }
            for ((i, line) in lines.withIndex()) {
                if (regex.containsMatchIn(line)) {
                    val rel = f.toRelativeString(root.canonicalFile)
                    sb.append("$rel:${i + 1}: ${line.trim().take(200)}\n")
                    if (++hits >= maxResults) break@outer
                }
            }
        }
        return if (hits == 0) ToolResult("Brak trafień dla /$pattern/ w $path (przeszukano ${files.size} plików)")
        else ToolResult("$hits trafień (przeszukano ${files.size} plików):\n${sb.toString().trimEnd()}")
    }

    private fun isBinaryName(name: String): Boolean {
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext in setOf("png", "jpg", "jpeg", "gif", "webp", "ico", "pdf", "zip", "jar", "apk", "so", "bin", "dex", "class")
    }

    private fun stringSchema(desc: String) = buildJsonObject {
        put("type", "string")
        put("description", desc)
    }

    private fun intSchema(desc: String) = buildJsonObject {
        put("type", "integer")
        put("description", desc)
    }

    private fun JsonObjectBuilder.putJsonObject(key: String, block: JsonObjectBuilder.() -> Unit) {
        put(key, buildJsonObject(block))
    }

    /** Parsuje zapisane toolCalls/toolResults do formatu bloków API (do odbudowy historii). */
    fun toolUseBlocks(toolCallsJson: String): List<JsonObject> = try {
        json.parseToJsonElement(toolCallsJson).jsonArray.map { it.jsonObject }
    } catch (_: Exception) { emptyList() }
}
