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
import com.pocketagent.common.SandboxPath
import com.pocketagent.domain.repo.AgentToolsPort
import com.pocketagent.domain.repo.ToolResult

private fun JsonObjectBuilder.put(key: String, value: String) = put(key, JsonPrimitive(value))

private const val MAX_GLOB_SCAN_FILES = 10_000
private const val MAX_GLOB_DEPTH = 20

/**
 * Wbudowane narzędzia agenta (F-06: read_file, write_file, edit_file, list_dir, grep, glob).
 * Wszystkie ścieżki są rozwiązywane względem katalogu projektu (sandbox) —
 * wyjście poza root przez ".." lub ścieżkę absolutną jest odrzucane.
 */
@Singleton
class AgentTools @Inject constructor(private val json: Json) : AgentToolsPort {

    private val toolCallParser = JsonToolCallParser(json)

    override fun definitions(): List<Tool> = listOf(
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
        ),
        Tool(
            name = "edit_file",
            description = "Edytuje plik tekstowy przez dokładne zastąpienie fragmentu old_text tekstem new_text. Bez replace_all fragment musi występować dokładnie raz.",
            parameters = buildJsonObject {
                put("type", "object")
                putJsonObject("properties") {
                    put("path", stringSchema("Ścieżka względem katalogu projektu"))
                    put("old_text", stringSchema("Dokładny fragment do zastąpienia"))
                    put("new_text", stringSchema("Nowy tekst w miejsce old_text"))
                    put("replace_all", boolSchema("Zastąp wszystkie wystąpienia (domyślnie false)"))
                }
                put("required", JsonArray(listOf(JsonPrimitive("path"), JsonPrimitive("old_text"), JsonPrimitive("new_text"))))
            }
        ),
        Tool(
            name = "glob",
            description = "Znajduje pliki po wzorcu glob względem katalogu projektu. Wzorzec bez ukośnika dopasowuje nazwę pliku w dowolnym katalogu; '**' obejmuje katalogi. Pomija .git, build, .gradle i .cxx.",
            parameters = buildJsonObject {
                put("type", "object")
                putJsonObject("properties") {
                    put("pattern", stringSchema("Wzorzec glob, np. \"**/*.kt\" albo \"*.md\""))
                    put("path", stringSchema("Katalog startowy względem roota projektu (domyślnie \".\")"))
                    put("max_results", intSchema("Maks. liczba wyników (domyślnie 200)"))
                }
                put("required", JsonArray(listOf(JsonPrimitive("pattern"))))
            }
        )
    )

    /**
     * Narzędzia jako [AgentTool] dla pętli SDK `pi-agent` (Etap 3).
     * Nasze narzędzia plikowe zachowują sandbox względem roota projektu;
     * SDK `bash` doklejamy tylko przy włączonym opt-inie ([bashEnabled]), z androidowym
     * [AndroidShellExecutor] (osobny proces `sh -c`, cwd = root projektu, limit czasu).
     */
    override fun agentTools(projectRoot: File, bashEnabled: Boolean): List<AgentTool> {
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

    override suspend fun execute(name: String, argsJson: String, projectRoot: File): ToolResult {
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
                "edit_file" -> editFile(projectRoot, arg("path").orEmpty(), arg("old_text"), arg("new_text"), parseBoolArg(arg("replace_all")))
                "glob" -> glob(projectRoot, arg("pattern").orEmpty(), arg("path")?.ifEmpty { "." } ?: ".", arg("max_results")?.toIntOrNull() ?: 200)
                else -> ToolResult("Nieznane narzędzie: $name", isError = true)
            }
        } catch (e: SecurityException) {
            ToolResult(e.message ?: "Odmowa dostępu", isError = true)
        } catch (e: Exception) {
            ToolResult("Błąd ${name}: ${e.message}", isError = true)
        }
    }

    /** Rozwiązuje ścieżkę względem roota projektu i odrzuca ucieczki z sandboxu. */
    private fun resolve(root: File, path: String): Result<File> =
        runCatching { SandboxPath.resolve(root, path) }

    private fun readFile(root: File, path: String, offset: Int?, limit: Int?): ToolResult {
        if (path.isBlank()) return ToolResult("Brak wymaganego argumentu: path", isError = true)
        val file = resolve(root, path).getOrElse { ex -> return ToolResult(ex.message ?: "Odmowa dostępu", isError = true) }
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
        val file = resolve(root, path).getOrElse { ex -> return ToolResult(ex.message ?: "Odmowa dostępu", isError = true) }
        val contentSize = content.toByteArray().size
        if (contentSize > 5L * 1024 * 1024) return ToolResult("Plik za duży ($contentSize B), zapisuj fragmentami", isError = true)
        file.parentFile?.mkdirs()
        file.writeText(content)
        return ToolResult("Zapisano $contentSize B do $path")
    }

    private fun editFile(root: File, path: String, oldText: String?, newText: String?, replaceAll: Boolean): ToolResult {
        if (path.isBlank()) return ToolResult("Brak wymaganego argumentu: path", isError = true)
        if (oldText.isNullOrEmpty()) return ToolResult("Brak wymaganego argumentu: old_text", isError = true)
        if (newText == null) return ToolResult("Brak wymaganego argumentu: new_text", isError = true)
        val file = resolve(root, path).getOrElse { ex -> return ToolResult(ex.message ?: "Odmowa dostępu", isError = true) }
        if (!file.exists()) return ToolResult("Plik nie istnieje: $path", isError = true)
        if (file.isDirectory) return ToolResult("To katalog, nie plik: $path", isError = true)
        if (file.length() > 5L * 1024 * 1024) return ToolResult("Plik za duży (${file.length()} B), użyj write_file fragmentami", isError = true)
        val content = file.readText()
        val occurrences = countOccurrences(content, oldText)
        if (occurrences == 0) return ToolResult("Nie znaleziono old_text w $path", isError = true)
        if (occurrences > 1 && !replaceAll) {
            return ToolResult(
                "old_text występuje $occurrences razy w $path; doprecyzuj fragment albo ustaw replace_all=true",
                isError = true,
            )
        }
        val replacements = if (replaceAll) occurrences else 1
        file.writeText(content.replace(oldText, newText))
        return ToolResult("Edytowano $path (zamiana: $replacements)")
    }

    private fun countOccurrences(content: String, needle: String): Int {
        if (needle.isEmpty()) return 0
        var count = 0
        var index = content.indexOf(needle)
        while (index >= 0) {
            count++
            index = content.indexOf(needle, index + needle.length)
        }
        return count
    }

    private fun listDir(root: File, path: String): ToolResult {
        val dir = resolve(root, path).getOrElse { ex -> return ToolResult(ex.message ?: "Odmowa dostępu", isError = true) }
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
        val target = resolve(root, path).getOrElse { ex -> return ToolResult(ex.message ?: "Odmowa dostępu", isError = true) }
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

    private fun glob(root: File, pattern: String, path: String, maxResults: Int): ToolResult {
        if (pattern.isBlank()) return ToolResult("Brak wymaganego argumentu: pattern", isError = true)
        val normalizedPattern = pattern.replace('\\', '/').trim().removePrefix("./").trimStart('/')
        if (normalizedPattern.isEmpty()) return ToolResult("Pusty wzorzec glob", isError = true)
        val matcher = GlobMatcher(normalizedPattern)
        val base = root.canonicalFile
        val searchRoot = resolve(root, path).getOrElse { ex -> return ToolResult(ex.message ?: "Odmowa dostępu", isError = true) }
        if (!searchRoot.exists()) return ToolResult("Ścieżka nie istnieje: $path", isError = true)

        val files = mutableListOf<File>()
        if (searchRoot.isFile) {
            files.add(searchRoot)
        } else {
            collectGlobFiles(base, searchRoot, files)
        }

        val limit = maxResults.coerceIn(1, 1000)
        val matched = files
            .map { file -> file.canonicalFile.toRelativeString(base).replace(File.separatorChar, '/') to file }
            .filter { (_, file) ->
                val relativeToSearch = if (searchRoot.isFile) {
                    file.name
                } else {
                    file.canonicalFile.toRelativeString(searchRoot.canonicalFile).replace(File.separatorChar, '/')
                }
                matcher.matches(relativeToSearch)
            }
            .map { it.first }
            .distinct()
            .sorted()
        if (matched.isEmpty()) {
            return ToolResult("Brak plików dla wzorca $pattern w $path (przeszukano ${files.size} plików)")
        }
        val shown = matched.take(limit)
        val header = "${matched.size} plików dla wzorca $pattern:\n"
        val suffix = if (matched.size > shown.size) "\n…i ${matched.size - shown.size} więcej" else ""
        return ToolResult(header + shown.joinToString("\n") + suffix)
    }

    private fun collectGlobFiles(base: File, dir: File, out: MutableList<File>, depth: Int = 0) {
        if (depth >= MAX_GLOB_DEPTH) return
        if (out.size >= MAX_GLOB_SCAN_FILES) return
        val children = dir.listFiles()?.sortedBy { it.name.lowercase() } ?: return
        for (child in children) {
            if (out.size >= MAX_GLOB_SCAN_FILES) return
            val canonical = child.canonicalFile
            if (canonical != base && !canonical.path.startsWith(base.path + File.separator)) continue
            if (child.isDirectory) {
                if (child.name in SandboxPath.IGNORED_DIRS) continue
                collectGlobFiles(base, canonical, out, depth + 1)
            } else if (child.isFile) {
                out.add(canonical)
            }
        }
    }

    private class GlobMatcher(pattern: String) {
        private val patternSegments = pattern.split('/').filter { it.isNotEmpty() }
        private val matchBasename = patternSegments.size == 1
        private val segmentRegexes = mutableMapOf<String, Regex?>()

        fun matches(relativePath: String): Boolean {
            if (patternSegments.isEmpty()) return false
            val pathSegments = relativePath.split('/').filter { it.isNotEmpty() }
            if (matchBasename) {
                val basename = pathSegments.lastOrNull().orEmpty()
                return segmentMatches(patternSegments[0], basename)
            }
            return matchSegments(0, 0, pathSegments, mutableMapOf())
        }

        private fun matchSegments(
            patternIndex: Int,
            pathIndex: Int,
            pathSegments: List<String>,
            memo: MutableMap<Pair<Int, Int>, Boolean>,
        ): Boolean {
            val key = patternIndex to pathIndex
            memo[key]?.let { return it }
            val result = when {
                patternIndex == patternSegments.size -> pathIndex == pathSegments.size
                patternSegments[patternIndex] == "**" -> {
                    var matched = false
                    var skip = pathIndex
                    while (skip <= pathSegments.size && !matched) {
                        matched = matchSegments(patternIndex + 1, skip, pathSegments, memo)
                        skip++
                    }
                    matched
                }
                pathIndex >= pathSegments.size -> false
                else -> segmentMatches(patternSegments[patternIndex], pathSegments[pathIndex]) &&
                    matchSegments(patternIndex + 1, pathIndex + 1, pathSegments, memo)
            }
            memo[key] = result
            return result
        }

        private fun segmentMatches(patternSegment: String, value: String): Boolean {
            val regex = segmentRegexes.getOrPut(patternSegment) { segmentToRegex(patternSegment) }
            return if (regex != null) regex.matches(value) else patternSegment == value
        }

        private fun segmentToRegex(patternSegment: String): Regex? {
            val out = StringBuilder("^")
            var i = 0
            while (i < patternSegment.length) {
                when (val c = patternSegment[i]) {
                    '*' -> {
                        out.append(".*")
                        i++
                    }
                    '?' -> {
                        out.append('.')
                        i++
                    }
                    '[' -> {
                        val close = patternSegment.indexOf(']', i + 1)
                        if (close <= i + 1) {
                            out.append("\\[")
                            i++
                        } else {
                            out.append('[')
                            var j = i + 1
                            if (patternSegment[j] == '!') {
                                out.append('^')
                                j++
                            }
                            while (j < close) {
                                out.append(patternSegment[j])
                                j++
                            }
                            out.append(']')
                            i = close + 1
                        }
                    }
                    else -> {
                        out.append(Regex.escape(c.toString()))
                        i++
                    }
                }
            }
            out.append('$')
            return try {
                Regex(out.toString(), RegexOption.DOT_MATCHES_ALL)
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun parseBoolArg(value: String?): Boolean =
        value?.trim()?.lowercase() in setOf("true", "1")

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

    private fun boolSchema(desc: String) = buildJsonObject {
        put("type", "boolean")
        put("description", desc)
    }

    private fun JsonObjectBuilder.putJsonObject(key: String, block: JsonObjectBuilder.() -> Unit) {
        put(key, buildJsonObject(block))
    }

    /** Parsuje zapisane toolCalls/toolResults do formatu bloków API (do odbudowy historii). */
    override fun toolUseBlocks(toolCallsJson: String): List<JsonObject> = toolCallParser.parse(toolCallsJson)
}
