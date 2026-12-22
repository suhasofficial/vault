package com.suhasofficially.vault.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import org.commonmark.ext.gfm.strikethrough.Strikethrough
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension
import org.commonmark.node.*
import org.commonmark.parser.Parser

internal data class NoteLine(
    val text: AnnotatedString,
    val heading: Int = 0,
    val marker: String = "",
    val indent: Int = 0,
    val rule: Boolean = false
)

private val markdown by lazy {
    Parser.builder().extensions(listOf(StrikethroughExtension.create())).build()
}

private val codeStyle = SpanStyle(fontFamily = FontFamily.Monospace)
private val citation = Regex("""\[cite:\s*\d+(?:\s*,\s*\d+)*]""")

// Use only native text. Keep link labels and image alt text without loading
// remote media, running HTML or turning release content into install links.
private fun AnnotatedString.Builder.inlineNotes(node: Node, depth: Int = 0) {
    if (depth > 64) return
    var child = node.firstChild
    while (child != null) {
        val part = child
        when (part) {
            is Text -> append(part.literal.replace(citation, ""))
            is HardLineBreak, is SoftLineBreak -> append('\n')
            is Code -> withStyle(codeStyle) { append(part.literal) }
            is StrongEmphasis -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { inlineNotes(part, depth + 1) }
            is Emphasis -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { inlineNotes(part, depth + 1) }
            is Strikethrough -> withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { inlineNotes(part, depth + 1) }
            is HtmlInline -> if (part.literal.lowercase() in setOf("<br>", "<br/>", "<br />")) append('\n')
            else -> inlineNotes(part, depth + 1)
        }
        child = part.next
    }
}

internal fun parseReleaseNotes(source: String): List<NoteLine> {
    val lines = mutableListOf<NoteLine>()
    fun walk(parent: Node, depth: Int, marker: String = "", level: Int = 0) {
        if (level > 64) return
        var item = (parent as? OrderedList)?.markerStartNumber ?: 1
        var child = parent.firstChild
        var prefix = marker
        while (child != null) {
            val block = child
            when (block) {
                is ListBlock -> walk(block, depth, level = level + 1)
                is ListItem -> walk(block, depth + 1, if (parent is OrderedList) "${item++}." else "•", level + 1)
                is BlockQuote -> walk(block, depth + 1, "❯", level + 1)
                is ThematicBreak -> lines.add(NoteLine(AnnotatedString(""), rule = true))
                else -> {
                    val content = buildAnnotatedString {
                        when (block) {
                            is FencedCodeBlock -> withStyle(codeStyle) { append(block.literal.trimEnd()) }
                            is IndentedCodeBlock -> withStyle(codeStyle) { append(block.literal.trimEnd()) }
                            is HtmlBlock -> Unit
                            else -> inlineNotes(block)
                        }
                    }
                    if (content.isNotBlank()) {
                        lines.add(NoteLine(content, (block as? Heading)?.level ?: 0, prefix,
                            (depth - 1).coerceIn(0, 3)))
                        prefix = ""
                    }
                }
            }
            child = block.next
        }
    }
    walk(markdown.parse(source.take(MAX_NOTES)), 0)
    return lines
}
