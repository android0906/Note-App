package com.example.note_app_kotllin.ui.screens.note_detail

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.example.note_app_kotllin.domain.models.NoteDocument
import com.example.note_app_kotllin.domain.models.NoteFormatting
import com.example.note_app_kotllin.domain.models.NoteParagraphStyle
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Stable
internal class NoteEditorState(
    document: NoteDocument = NoteDocument(),
    selection: TextRange = TextRange.Zero,
    boldMode: Boolean? = null
) {
    var document by mutableStateOf(document)
        private set
    var value by mutableStateOf(TextFieldValue(document.text, selection))
        private set
    private var typingBold by mutableStateOf(boldMode)

    val boldActive: Boolean
        get() = if (value.selection.collapsed) typingBold ?: document.isBold(value.selection)
        else document.isBold(value.selection)

    fun paragraphActive(style: NoteParagraphStyle): Boolean = document.hasParagraphStyle(value.selection, style)

    fun load(document: NoteDocument) {
        this.document = document
        value = TextFieldValue(document.text)
        typingBold = null
    }

    fun edit(next: TextFieldValue): Boolean {
        if (next.text == value.text) {
            value = next
            return false
        }
        val edit = textEdit(value, next)
        val caret = value.selection.start
        val enter = edit.start == caret && edit.end == caret && edit.inserted == "\n"
        val backspace = edit.end == caret && edit.start == caret - 1 && edit.inserted.isEmpty()
        if ((enter || backspace) && endEmptyList()) return true
        document = document.replace(edit, typingBold)
        value = next
        return true
    }

    fun toggleBold(): Boolean {
        if (value.selection.collapsed) {
            typingBold = !boldActive
            return false
        }
        document = document.toggleBold(value.selection)
        return true
    }

    fun toggleParagraph(style: NoteParagraphStyle) {
        document = document.toggleParagraphStyle(value.selection, style)
    }

    fun endEmptyList(): Boolean {
        if (!document.isEmptyListItem(value.selection)) return false
        document = document.endList(value.selection)
        return true
    }

    companion object {
        val Saver = listSaver<NoteEditorState, Any>(
            save = { editor ->
                listOf(
                    editor.document.text,
                    editor.document.formatting?.let { Json.encodeToString(it) }.orEmpty(),
                    editor.value.selection.start,
                    editor.value.selection.end,
                    editor.typingBold?.toString().orEmpty()
                )
            },
            restore = { saved ->
                val formatting = (saved[1] as String).takeIf(String::isNotEmpty)
                    ?.let { Json.decodeFromString<NoteFormatting>(it) }
                NoteEditorState(
                    NoteDocument(saved[0] as String, formatting),
                    TextRange(saved[2] as Int, saved[3] as Int),
                    (saved[4] as String).toBooleanStrictOrNull()
                )
            }
        )
    }
}
