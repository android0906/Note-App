package com.example.note_app_kotllin.domain.models

import kotlinx.serialization.Serializable

@Serializable
data class NoteFormatting(
    val version: Int = 1,
    // One code per newline-delimited paragraph. Trailing plain paragraphs can be omitted.
    val paragraphStyles: String = "",
    // Consecutive start/end pairs in UTF-16 offsets, with the end exclusive.
    val boldRanges: List<Int> = emptyList()
)

enum class NoteParagraphStyle(val code: Char) {
    Plain('.'), Heading('h'), Bulleted('b'), Numbered('n');

    val isList: Boolean get() = this == Bulleted || this == Numbered

    companion object {
        fun fromCode(code: Char?): NoteParagraphStyle = entries.firstOrNull { it.code == code } ?: Plain
    }
}

data class NoteDocument(val text: String = "", val formatting: NoteFormatting? = null)
