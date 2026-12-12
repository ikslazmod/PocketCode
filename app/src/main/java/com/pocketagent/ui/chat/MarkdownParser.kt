package com.pocketagent.ui.chat

import androidx.compose.foundation.layout.Row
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
 * a każdy blok (poza kodem i linią) dalej na sekwencję inline'ów (tekst, pogrubienie, kursywa,
 * kod inline, link). Renderowanie leży po stronie composable'ów poniżej.
 */

sealed interface MarkdownSegment {
    data class Paragraph(val inlines: List<Inline>) : MarkdownSegment
    data class Heading(val level: Int, val inlines: List<Inline>) : MarkdownSegment
    data class ListItem(val inlines: List<Inline>) : MarkdownSegment
    data class CodeBlock(val code: String, val lang: String?) : MarkdownSegment
    object HorizontalRule : MarkdownSegment
    object BlankLine : MarkdownSegment
}

sealed interface Inline {
    data class Text(val text: String) : Inline
    data class Bold(val inlines: List<Inline>) : Inline
    data class Code(val text: String) : Inline
    data class Link(val inlines: List<Inline>, val url: String) : Inline
}

/** Zwraca zwykły tekst bez znaczników (dla linków i content description). */
fun Inline.toPlainText(): String = when (this) {
    is Inline.Text -> text
    is Inline.Bold -> inlines.joinToString("") { it.toPlainText() }
    is Inline.Code -> text
    is Inline.Link -> inlines.joinToString("") { it.toPlainText() }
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

        // List point - lub *
        val listRegex = Regex("^[-*]\\s+(.*)$")
        val listMatch = listRegex.find(trimmed)
        if (listMatch != null) {
            val text = listMatch.groupValues[1]
            segments += MarkdownSegment.ListItem(parseInline(text))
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

/** Parsuje jedną linię tekstu na sekwencję inline'ów (**, *, `kod`, [link](url)). */
private fun parseInline(text: String): List<Inline> {
    val result = mutableListOf<Inline>()
    var pos = 0
    while (pos < text.length) {
        // Najpierw link [text](url)
        val linkStart = indexOfUnescaped(text, '[', pos)
        if (linkStart != -1) {
            val linkEnd = indexOfUnescaped(text, ']', linkStart + 1)
            if (linkEnd != -1 && linkEnd + 1 < text.length && text[linkEnd + 1] == '(') {
                val urlStart = linkEnd + 2
                val urlEnd = indexOfUnescaped(text, ')', urlStart)
                if (urlEnd != -1) {
                    if (linkStart > pos) result += Inline.Text(text.substring(pos, linkStart))
                    val linkText = text.substring(linkStart + 1, linkEnd)
                    val url = text.substring(urlStart, urlEnd)
                    result += Inline.Link(parseInline(linkText), url)
                    pos = urlEnd + 1
                    continue
                }
            }
        }

        // Kod inline `...`
        val codeStart = indexOfUnescaped(text, '`', pos)
        if (codeStart != -1) {
            val codeEnd = indexOfUnescaped(text, '`', codeStart + 1)
            if (codeEnd != -1) {
                if (codeStart > pos) result += Inline.Text(text.substring(pos, codeStart))
                result += Inline.Code(text.substring(codeStart + 1, codeEnd))
                pos = codeEnd + 1
                continue
            }
        }

        // Pogrubienie **...** (sprawdź przed kursywą)
        val boldStart = indexOfSequenceUnescaped(text, "**", pos)
        if (boldStart != -1) {
            val boldEnd = indexOfSequenceUnescaped(text, "**", boldStart + 2)
            if (boldEnd != -1) {
                if (boldStart > pos) result += Inline.Text(text.substring(pos, boldStart))
                result += Inline.Bold(parseInline(text.substring(boldStart + 2, boldEnd)))
                pos = boldEnd + 2
                continue
            }
        }

        // Reszta jako zwykły tekst
        result += Inline.Text(text.substring(pos))
        break
    }
    return result
}

/** Pierwszy wystąpień znaku (nie-uciekanego \) od pozycji. */
private fun indexOfUnescaped(text: String, ch: Char, from: Int): Int {
    var pos = from
    while (pos < text.length) {
        val idx = text.indexOf(ch, pos)
        if (idx == -1) return -1
        if (idx == 0 || text[idx - 1] != '\\') return idx
        pos = idx + 1
    }
    return -1
}

/** Pierwszy wystąpień sekwencji (nie-uciekanego) od pozycji. */
private fun indexOfSequenceUnescaped(text: String, seq: String, from: Int): Int {
    var pos = from
    while (pos < text.length) {
        val idx = text.indexOf(seq, pos)
        if (idx == -1) return -1
        if (idx == 0 || text[idx - 1] != '\\') return idx
        pos = idx + seq.length
    }
    return -1
}

/** Renderuje sekwencję inline'ów jako wiersz Text'ów z dziedziczeniem stylu. */
@Composable
fun renderInlineRow(
    inlines: List<Inline>,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.wrapContentWidth(),
        verticalAlignment = Alignment.CenterVertically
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
            Text(text = inline.text, style = style)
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
                text = inline.inlines.joinToString("") { it.toPlainText() },
                style = style.copy(color = Color(0xFF0D9373))
            )
        }
    }
}
