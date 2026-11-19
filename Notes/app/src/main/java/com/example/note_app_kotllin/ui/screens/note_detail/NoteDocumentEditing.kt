package com.example.note_app_kotllin.ui.screens.note_detail

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.example.note_app_kotllin.domain.models.NoteDocument
import com.example.note_app_kotllin.domain.models.NoteFormatting
import com.example.note_app_kotllin.domain.models.NoteParagraphStyle

internal fun NoteDocument.paragraphStyle(index: Int): NoteParagraphStyle =
    NoteParagraphStyle.fromCode(formatting?.takeIf { it.version == 1 }?.paragraphStyles?.getOrNull(index))

internal fun NoteDocument.boldRanges(): List<TextRange> = formatting
    ?.takeIf { it.version == 1 }
    ?.boldRanges
    .orEmpty()
    .chunked(2)
    .mapNotNull { pair ->
        val start = pair.first().coerceIn(0, text.length)
        val end = pair.getOrNull(1)?.coerceIn(0, text.length) ?: start
        TextRange(start, end).takeIf { end > start }
    }

internal fun NoteDocument.isBold(selection: TextRange): Boolean {
    val ranges = boldRanges()
    if (selection.collapsed) {
        val offset = selection.start
        val character = if (offset > 0 && text[offset - 1] != '\n') offset - 1 else offset
        return ranges.any { character >= it.start && character < it.end }
    }
    var checked = selection.min
    var hasBold = false
    for (range in ranges) {
        if (range.end <= checked) continue
        if (range.start >= selection.max) break
        if ((checked until range.start).any { text[it] != '\n' }) return false
        checked = maxOf(checked, minOf(range.end, selection.max))
        hasBold = true
    }
    return hasBold && (checked until selection.max).all { text[it] == '\n' }
}

internal fun NoteDocument.toggleBold(selection: TextRange): NoteDocument {
    if (selection.collapsed) return this
    val remaining = boldRanges().flatMap { range ->
        if (range.end <= selection.min || range.start >= selection.max) {
            listOf(range)
        } else {
            listOf(
                TextRange(range.start, selection.min).takeIf { range.start < selection.min },
                TextRange(selection.max, range.end).takeIf { range.end > selection.max }
            ).filterNotNull()
        }
    }
    val ranges = if (isBold(selection)) remaining else remaining + TextRange(selection.min, selection.max)
    return withFormatting(text, styleCodes(), ranges)
}

internal fun NoteDocument.hasParagraphStyle(selection: TextRange, style: NoteParagraphStyle): Boolean =
    affectedParagraphs(selection).all { paragraphStyle(it) == style }

internal fun NoteDocument.toggleParagraphStyle(selection: TextRange, style: NoteParagraphStyle): NoteDocument {
    val next = if (hasParagraphStyle(selection, style)) NoteParagraphStyle.Plain else style
    return setParagraphStyle(selection, next)
}

internal fun NoteDocument.isEmptyListItem(selection: TextRange): Boolean {
    if (!selection.collapsed || !paragraphStyle(text.paragraphIndexAt(selection.start)).isList) return false
    val start = text.lastIndexOf('\n', selection.start - 1) + 1
    val end = text.indexOf('\n', selection.start).takeIf { it >= 0 } ?: text.length
    return start == end
}

internal fun NoteDocument.endList(selection: TextRange): NoteDocument =
    setParagraphStyle(selection, NoteParagraphStyle.Plain)

/** Applies the actual text edit while moving inline ranges and paragraph styles with their text. */
internal fun NoteDocument.replace(edit: DocumentEdit, typingBold: Boolean?): NoteDocument {
    val (start, end, inserted) = edit
    val resultText = text.replaceRange(start, end, inserted)
    val firstParagraph = text.paragraphIndexAt(start)
    val lastParagraph = text.paragraphIndexAt(end)
    val oldStyles = styleCodes()
    val originalStyle = paragraphStyle(firstParagraph)
    val insertedBreaks = inserted.count { it == '\n' }
    val leadingStyle = if (inserted.isEmpty() && firstParagraph != lastParagraph &&
        (start == 0 || text[start - 1] == '\n')
    ) paragraphStyle(lastParagraph) else originalStyle
    val continuedStyle = when {
        originalStyle.isList -> originalStyle
        originalStyle == NoteParagraphStyle.Heading && inserted == "\n" &&
            end < text.length && text[end] != '\n' -> originalStyle
        else -> NoteParagraphStyle.Plain
    }
    val styles = buildString {
        append(oldStyles, 0, firstParagraph)
        append(leadingStyle.code)
        repeat(insertedBreaks) { append(continuedStyle.code) }
        append(oldStyles, lastParagraph + 1, oldStyles.length)
    }

    val boldInsertion = typingBold ?: isBold(TextRange(start, end))
    val delta = inserted.length - (end - start)
    val ranges = buildList {
        for (range in boldRanges()) {
            if (range.start < start) add(TextRange(range.start, minOf(start, range.end)))
            if (range.end > end) add(TextRange(maxOf(end, range.start) + delta, range.end + delta))
        }
        if (boldInsertion && inserted.isNotEmpty()) add(TextRange(start, start + inserted.length))
    }
    return withFormatting(resultText, styles, ranges)
}

private fun NoteDocument.setParagraphStyle(selection: TextRange, style: NoteParagraphStyle): NoteDocument {
    val styles = StringBuilder(styleCodes())
    for (index in affectedParagraphs(selection)) styles.setCharAt(index, style.code)
    return withFormatting(text, styles.toString(), boldRanges())
}

private fun NoteDocument.affectedParagraphs(selection: TextRange): IntRange {
    // The selection's right boundary may touch the next paragraph without selecting it.
    val lastOffset = if (selection.collapsed) selection.max else selection.max - 1
    return text.paragraphIndexAt(selection.min)..text.paragraphIndexAt(lastOffset)
}

private fun String.paragraphIndexAt(offset: Int): Int {
    var index = 0
    for (position in 0 until offset) if (this[position] == '\n') index++
    return index
}

private fun NoteDocument.styleCodes(): String = buildString {
    val count = text.count { it == '\n' } + 1
    for (index in 0 until count) append(paragraphStyle(index).code)
}

private fun withFormatting(text: String, styles: String, ranges: List<TextRange>): NoteDocument {
    val paragraphs = styles.trimEnd(NoteParagraphStyle.Plain.code)
    val offsets = mutableListOf<Int>()
    for (range in ranges.sortedBy { it.start }) {
        if (offsets.isNotEmpty() && range.start <= offsets.last()) {
            offsets[offsets.lastIndex] = maxOf(offsets.last(), range.end)
        } else {
            offsets.add(range.start)
            offsets.add(range.end)
        }
    }
    val formatting = if (paragraphs.isEmpty() && offsets.isEmpty()) null else NoteFormatting(
        paragraphStyles = paragraphs,
        boldRanges = offsets
    )
    return NoteDocument(text, formatting)
}

internal data class DocumentEdit(val start: Int, val end: Int, val inserted: String)

/** Prefer the IME's selection/composition so equal characters on both sides stay in place. */
internal fun textEdit(before: TextFieldValue, after: TextFieldValue): DocumentEdit {
    val old = before.text
    val new = after.text
    val delta = new.length - old.length

    fun replacing(range: TextRange): DocumentEdit? {
        val start = range.min
        val end = range.max
        val insertedEnd = end + delta
        if (end > old.length || insertedEnd !in start..new.length) return null
        if (!old.regionMatches(0, new, 0, start) ||
            !old.regionMatches(end, new, insertedEnd, old.length - end)) return null
        return DocumentEdit(start, end, new.substring(start, insertedEnd))
    }

    if (!before.selection.collapsed) replacing(before.selection)?.let { return it }
    if (delta > 0) replacing(before.selection)?.let { return it }
    if (delta < 0 && after.selection.collapsed) {
        replacing(TextRange(after.selection.start, after.selection.start - delta))?.let { return it }
    }

    val edit = before.composition?.let(::replacing) ?: DocumentEdit(0, old.length, new)
    // Some IMEs send the whole composing word on every keystroke. Keep the styles of its
    // unchanged characters, even if the user has just toggled bold for the next keystroke.
    val removed = old.substring(edit.start, edit.end)
    val prefix = removed.commonPrefixWith(edit.inserted).length
    val suffix = removed.substring(prefix).commonSuffixWith(edit.inserted.substring(prefix)).length
    return DocumentEdit(
        edit.start + prefix,
        edit.end - suffix,
        edit.inserted.substring(prefix, edit.inserted.length - suffix)
    )
}
