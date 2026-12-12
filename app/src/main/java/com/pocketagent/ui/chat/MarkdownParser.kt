package com.pocketagent.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/**
 * Prosty parser Markdowna do wiadomości agenta.
 * Dzieli treść na bloki (akapit, nagłówek, list point, blok kodu, pozioma linia, pusta linia)
 * a każdy blok (poza kodem i linią) dalej na sekwencję inline'ów (tekst, pogrubienie, kod inline,
 * link). Renderowanie leży po stronie composable'ów poniżej.
 */

sealed interface MarkdownSegment {
    data class Paragraph(val inlines: List<Inline>) : MarkdownSegment
    data class Heading(val level: Int, val inlines: List<Inline>) : MarkdownSegment
    data class ListItem(val inlines: List<Inline>, val checked: Boolean? = null) : MarkdownSegment
    data class CodeBlock(val code: String, val lang: String?) : MarkdownSegment
    data class Table(val headers: List<String>, val rows: List<List<String>>) : MarkdownSegment
    object HorizontalRule : MarkdownSegment
    object BlankLine : MarkdownSegment
}

sealed interface Inline {
    data class Text(val text: String) : Inline
    data class Bold(val inlines: List<Inline>) : Inline
    data class Code(val text: String) : Inline
    data class Link(val text: String, val url: String) : Inline
}

/** Zwraca zwykły tekst bez znaczników (dla linków). */
fun Inline.toPlainText(): String = when (this) {
    is Inline.Text -> text
    is Inline.Bold -> inlines.joinToString("") { it.toPlainText() }
    is Inline.Code -> text
    is Inline.Link -> text
}

/** Parsuje całą treść Markdowna na listę segmentów bloków. */
fun parseMarkdown(content: String): List<MarkdownSegment> {
    val rawLines = content.split("\n").toTypedArray()
    val segments = mutableListOf<MarkdownSegment>()
    var i = 0
    while (i < rawLines.size) {
        val line = rawLines[i]
        val trimmed = line.trimStart()

        // Blok kodu ```
        if (trimmed.startsWith("```")) {
            val fenceLang = trimmed.substringAfter("```").trim()
            val codeLines = mutableListOf<String>()
            i++
            while (i < rawLines.size && !rawLines[i].trimStart().startsWith("```")) {
                codeLines += rawLines[i]
                i++
            }
            i++ // zamykający ```
            segments += MarkdownSegment.CodeBlock(codeLines.joinToString("\n"), fenceLang.takeIf { it.isNotEmpty() })
            continue
        }

        // Pozioma linia --- lub ***
        if (trimmed.matches(Regex("^(-{3,}|\\*{3,}|_{3,})$"))) {
            segments += MarkdownSegment.HorizontalRule
            i++
            continue
        }

        // Tabela markdown: | nagłówek | nagłówek | po niej separator ---|---
        if (trimmed.startsWith("|")) {
            val table = parseTable(rawLines, i)
            if (table != null) {
                segments += table.first
                i = table.second
                continue
            }
        }

        // Pusta linia
        if (trimmed.isBlank()) {
            segments += MarkdownSegment.BlankLine
            i++
            continue
        }

        // Nagłówek # ## ### ...
        val headingRegex = Regex("^(#{1,6})\\s+(.*)$")
        val headingMatch = headingRegex.find(trimmed)
        if (headingMatch != null) {
            val level = headingMatch.groupValues[1].length
            val text = headingMatch.groupValues[2]
            segments += MarkdownSegment.Heading(level, parseInline(text))
            i++
            continue
        }

        // List point - lub *, opcjonalnie z checkboxem: - [ ] tekst lub - [x] tekst
        val listRegex = Regex("^[-*]\\s+(.*)$")
        val listMatch = listRegex.find(trimmed)
        if (listMatch != null) {
            val text = listMatch.groupValues[1]
            var checked: Boolean? = null
            var textForInline = text
            // Wykryj checkbox na początku: [ ] lub [x] — jeśli jest, usuń prefix z tekstu
            val checkboxRegex = Regex("^\\[( |x)\\]\\s+(.*)$")
            val checkboxMatch = checkboxRegex.find(text)
            if (checkboxMatch != null) {
                checked = checkboxMatch.groupValues[1] == "x"
                textForInline = checkboxMatch.groupValues[2]
            }
            segments += MarkdownSegment.ListItem(parseInline(textForInline), checked)
            i++
            continue
        }

        // Akapit: zbieraj kolejne niepuste linie do pustej linii, nagłówka, listy, kodu lub linii poziomej
        val paragraphLines = mutableListOf<String>()
        while (i < rawLines.size) {
            val cur = rawLines[i]
            val curTrimmed = cur.trimStart()
            if (curTrimmed.isBlank()) break
            if (curTrimmed.startsWith("```")) break
            if (curTrimmed.matches(Regex("^(-{3,}|\\*{3,}|_{3,})$"))) break
            if (Regex("^#{1,6}\\s+").containsMatchIn(curTrimmed)) break
            if (Regex("^[-*]\\s+").containsMatchIn(curTrimmed)) break
            paragraphLines += curTrimmed
            i++
        }
        val paragraphText = paragraphLines.joinToString(" ")
        if (paragraphText.isNotBlank()) {
            segments += MarkdownSegment.Paragraph(parseInline(paragraphText))
        }
    }
    return segments
}

/**
 * Parsuje jedną linię tekstu na sekwencję inline'ów.
 *
 * Podejście: najpierw dzielimy po `` ` `` (kod inline), potem wewnątrz każdego segmentu nie-kodowego
 * dzielimy po `**` (pogrubienie). Co drugi fragment po podziale jest traktowany jako pogrubienie/kod.
 */
private fun parseInline(text: String): List<Inline> {
    // Kursywa całego akapitu: *tekst* -> tekst (FontStyle.Italic nie jest dostępny w tej wersji Compose,
    // więc po prostu usuwamy otaczające gwiazdki, żeby nie były widoczne jako literał).
    var workingText = text
    if (workingText.startsWith("*") && workingText.endsWith("*") && !workingText.startsWith("**")) {
        workingText = workingText.substring(1, workingText.length - 1)
    }

    // Najpierw obsłuż linki [text](url) — jeśli są, parsujemy je osobno
    val linkRegex = Regex("\\[([^\\]]*)\\]\\(([^\\)]*)\\)")
    val parts = mutableListOf<String>()
    var lastEnd = 0
    val matches = linkRegex.findAll(workingText)
    for (m in matches) {
        if (m.range.start > lastEnd) parts += workingText.substring(lastEnd, m.range.start)
        parts += "__LINK_${parts.size}__"
        lastEnd = m.range.endInclusive + 1
    }
    if (lastEnd < workingText.length) parts += workingText.substring(lastEnd)

    val result = mutableListOf<Inline>()
    var linkIndex = 0
    for (part in parts) {
        if (part.startsWith("__LINK_") && part.endsWith("__")) {
            result += Inline.Text(part)
            continue
        }

        val codeParts = part.split("`")
        for (ci in codeParts.indices) {
            val segment = codeParts[ci]
            if (ci % 2 == 1) {
                if (segment.isNotBlank()) result += Inline.Code(segment)
            } else {
                val boldParts = segment.split("**")
                for (bi in boldParts.indices) {
                    val boldSegment = boldParts[bi]
                    if (boldSegment.isBlank()) continue
                    if (bi % 2 == 1) {
                        result += Inline.Bold(listOf(Inline.Text(boldSegment)))
                    } else {
                        result += Inline.Text(boldSegment)
                    }
                }
            }
        }
    }
    return result
}

/**
 * Próbuje sparsować tabelę markdown zaczynającą się w linii [i].
 * Zwraca parę (Table, nowyIndeks) jeśli to tabela, lub null jeśli nie.
 * Format:
 * | Nagłówek 1 | Nagłówek 2 |
 * |---|---|
 * | Komórka 1 | Komórka 2 |
 */
private fun parseTable(lines: Array<String>, i: Int): Pair<MarkdownSegment.Table, Int>? {
    if (i >= lines.size) return null
    val headerLine = lines[i].trim()
    if (!headerLine.startsWith("|")) return null

    // Sprawdź czy następna linia to separator (zawiera ---)
    if (i + 1 >= lines.size) return null
    val separatorLine = lines[i + 1].trim()
    if (!separatorLine.contains("---")) return null

    // Parsuj nagłówki
    val headers = splitTableRow(headerLine)

    // Zbierz wiersze danych (od i+2 do końca tabeli)
    val rows = mutableListOf<List<String>>()
    var j = i + 2
    while (j < lines.size) {
        val rowLine = lines[j].trim()
        if (!rowLine.startsWith("|")) break
        rows.add(splitTableRow(rowLine))
        j++
    }

    return Pair(MarkdownSegment.Table(headers, rows), j - 1)
}

/** Dzieli wiersz tabeli na komórki, usuwając otaczające |. */
private fun splitTableRow(row: String): List<String> {
    return row
        .trimStart('|')
        .trimEnd('|')
        .split("|")
        .map { it.trim() }
}

/** Renderuje sekwencję inline'ów jako wiersz Text'ów z dziedziczeniem stylu. */
@Composable
fun renderInlineRow(
    inlines: List<Inline>,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start
    ) {
        for (inline in inlines) {
            renderInline(inline, style)
        }
    }
}

@Composable
private fun renderInline(inline: Inline, style: TextStyle) {
    when (inline) {
        is Inline.Text -> {
            Text(text = inline.text, style = style, modifier = Modifier.fillMaxWidth())
        }
        is Inline.Bold -> {
            renderInlineRow(inline.inlines, style.copy(fontWeight = FontWeight.Bold))
        }
        is Inline.Code -> {
            Text(
                text = inline.text,
                style = style.copy(
                    fontFamily = FontFamily.Monospace,
                    background = Color(0xFF000000).copy(alpha = 0.06f)
                )
            )
        }
        is Inline.Link -> {
            Text(
                text = inline.text,
                style = style.copy(color = Color(0xFF0D9373))
            )
        }
    }
}
