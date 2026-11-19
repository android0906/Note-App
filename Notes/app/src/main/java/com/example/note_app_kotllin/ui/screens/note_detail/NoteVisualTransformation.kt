package com.example.note_app_kotllin.ui.screens.note_detail

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.sp
import com.example.note_app_kotllin.domain.models.NoteDocument
import com.example.note_app_kotllin.domain.models.NoteHashtags
import com.example.note_app_kotllin.domain.models.NoteParagraphStyle
import com.example.note_app_kotllin.ui.components.NoteHashtagHighlight

internal class NoteVisualTransformation(document: NoteDocument) : VisualTransformation {
    private val rendered = renderDocument(document)

    override fun filter(text: AnnotatedString): TransformedText = rendered
}

private fun renderDocument(document: NoteDocument): TransformedText {
    val content = document.text
    val output = AnnotatedString.Builder(content.length)
    val prefixes = mutableListOf<ListPrefix>()
    val bold = document.boldRanges()
    var boldIndex = 0
    var number = 0
    var start = 0
    var paragraph = 0
    while (true) {
        val newline = content.indexOf('\n', start)
        val end = if (newline < 0) content.length else newline
        val style = document.paragraphStyle(paragraph)
        number = if (style == NoteParagraphStyle.Numbered) number + 1 else 0
        val marker = when (style) {
            NoteParagraphStyle.Bulleted -> "•"
            NoteParagraphStyle.Numbered -> "$number."
            else -> ""
        }

        val renderedStart = output.length
        if (marker.isNotEmpty()) {
            output.append(marker)
            output.append("\u00A0\u00A0")
            prefixes.add(ListPrefix(start, renderedStart, output.length))
        }
        val renderedTextStart = output.length
        output.append(content, start, end)
        if (style == NoteParagraphStyle.Heading && start < end) {
            output.addStyle(HeadingStyle, renderedTextStart, output.length)
        }

        while (boldIndex < bold.size && bold[boldIndex].start < end) {
            val range = bold[boldIndex]
            val rangeStart = maxOf(start, range.start)
            val rangeEnd = minOf(end, range.end)
            if (rangeStart < rangeEnd) {
                output.addStyle(BoldStyle, renderedTextStart + rangeStart - start, renderedTextStart + rangeEnd - start)
            }
            if (range.end > end) break
            boldIndex++
        }
        if (newline >= 0) output.append('\n')
        if (newline < 0) break
        start = newline + 1
        paragraph++
    }
    val offsets = ListOffsetMapping(prefixes)
    NoteHashtags.ranges(content).forEach { range ->
        output.addStyle(
            NoteHashtagHighlight,
            offsets.originalToTransformed(range.first),
            offsets.originalToTransformed(range.last + 1)
        )
    }
    return TransformedText(output.toAnnotatedString(), offsets)
}

private val HeadingStyle = SpanStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold)
private val BoldStyle = SpanStyle(fontWeight = FontWeight.Bold)

private data class ListPrefix(val offset: Int, val renderedStart: Int, val renderedEnd: Int)

private class ListOffsetMapping(private val prefixes: List<ListPrefix>) : OffsetMapping {
    override fun originalToTransformed(offset: Int): Int {
        val prefix = prefixes.getOrNull(prefixes.floorIndex(offset) { it.offset }) ?: return offset
        return offset + prefix.renderedEnd - prefix.offset
    }

    override fun transformedToOriginal(offset: Int): Int {
        val prefix = prefixes.getOrNull(prefixes.floorIndex(offset) { it.renderedStart }) ?: return offset
        return prefix.offset + (offset - prefix.renderedEnd).coerceAtLeast(0)
    }
}

private inline fun List<ListPrefix>.floorIndex(offset: Int, coordinate: (ListPrefix) -> Int): Int {
    var low = 0
    var high = size
    while (low < high) {
        val middle = (low + high) ushr 1
        if (coordinate(this[middle]) <= offset) low = middle + 1 else high = middle
    }
    return low - 1
}
