package com.example.note_app_kotllin

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.example.note_app_kotllin.domain.models.NoteDocument
import com.example.note_app_kotllin.domain.models.NoteParagraphStyle.*
import com.example.note_app_kotllin.ui.components.NoteHashtagHighlight
import com.example.note_app_kotllin.ui.screens.note_detail.DocumentEdit
import com.example.note_app_kotllin.ui.screens.note_detail.NoteEditorState
import com.example.note_app_kotllin.ui.screens.note_detail.NoteVisualTransformation
import com.example.note_app_kotllin.ui.screens.note_detail.boldRanges
import com.example.note_app_kotllin.ui.screens.note_detail.hasParagraphStyle
import com.example.note_app_kotllin.ui.screens.note_detail.paragraphStyle
import com.example.note_app_kotllin.ui.screens.note_detail.replace
import com.example.note_app_kotllin.ui.screens.note_detail.textEdit
import com.example.note_app_kotllin.ui.screens.note_detail.toggleBold
import com.example.note_app_kotllin.ui.screens.note_detail.toggleParagraphStyle
import org.junit.Assert.*
import org.junit.Test

class NoteDocumentEditingTest {
    @Test
    fun tagHighlightFollowsListOffsetsAndDisappearsWhenHashIsRemoved() {
        val text = "Вступление\n#Работа, потом #Python"
        val editor = NoteEditorState(
            NoteDocument(text)
                .toggleParagraphStyle(TextRange(text.indexOf('#')), Numbered)
                .toggleBold(TextRange(text.indexOf('#'), text.indexOf(',')))
        )
        val rendered = NoteVisualTransformation(editor.document).filter(AnnotatedString(text))
        val spans = rendered.text.spanStyles.filter { it.item == NoteHashtagHighlight }
        assertEquals(listOf("#Работа", "#Python"), spans.map { rendered.text.text.substring(it.start, it.end) })
        val hash = text.indexOf('#')
        assertEquals(hash, rendered.offsetMapping.transformedToOriginal(spans.first().start))
        assertEquals(text, editor.document.text)
        assertTrue(editor.document.boldRanges().isNotEmpty())

        val edited = text.removeRange(hash, hash + 1)
        editor.edit(TextFieldValue(edited, TextRange(hash)))
        val after = NoteVisualTransformation(editor.document).filter(AnnotatedString(edited))
        val remaining = after.text.spanStyles.single { it.item == NoteHashtagHighlight }
        assertEquals("#Python", after.text.text.substring(remaining.start, remaining.end))
        assertEquals(TextRange(hash), editor.value.selection)
        assertEquals(edited, editor.document.text)
    }

    @Test
    fun selectedBoldTogglesOnlyTheSelectedCharacters() {
        val plain = NoteDocument("Ёжик Smart Notes")
        val selective = plain.toggleBold(TextRange(5, 10))
        assertEquals(listOf(TextRange(5, 10)), selective.boldRanges())
        val mixed = selective.toggleBold(TextRange(3, 12))
        assertEquals(listOf(TextRange(3, 12)), mixed.boldRanges())
        val split = mixed.toggleBold(TextRange(10, 5))
        assertEquals(listOf(TextRange(3, 5), TextRange(10, 12)), split.boldRanges())
        assertEquals(plain.text, split.text)
    }

    @Test
    fun typingBoldOnlyAffectsNewTextAndDoesNotMoveTheCaret() {
        val editor = NoteEditorState(NoteDocument("Ёж 📝"), TextRange(2))
        assertFalse(editor.toggleBold())
        assertTrue(editor.boldActive)
        assertNull(editor.document.formatting)
        assertTrue(editor.edit(TextFieldValue("Ёж Smart 📝", TextRange(8))))
        assertEquals(listOf(TextRange(2, 8)), editor.document.boldRanges())
        assertFalse(editor.toggleBold())
        assertTrue(editor.edit(TextFieldValue("Ёж Smart Notes 📝", TextRange(14))))
        assertEquals(listOf(TextRange(2, 8)), editor.document.boldRanges())
        assertEquals(TextRange(14), editor.value.selection)
    }

    @Test
    fun headingsCoverTouchedParagraphsAndEndAtEnter() {
        val text = "Один\nSecond\nТри"
        val headings = NoteDocument(text).toggleParagraphStyle(TextRange(2, 12), Heading)
        assertEquals(listOf(Heading, Heading, Plain), (0..2).map(headings::paragraphStyle))
        val followedByBody = headings.replace(DocumentEdit(4, 4, "\n"), null)
        assertEquals("Один\n\nSecond\nТри", followedByBody.text)
        assertEquals(listOf(Heading, Plain, Heading, Plain), (0..3).map(followedByBody::paragraphStyle))
        assertEquals(Plain, headings.toggleParagraphStyle(TextRange(1), Heading).paragraphStyle(0))
    }

    @Test
    fun partialSelectionConvertsEachTouchedParagraphAndCanRemoveItsList() {
        val plain = NoteDocument("One\nДва\nТри\nFour")
        val selection = TextRange(2, 10)
        val bullets = plain.toggleParagraphStyle(selection, Bulleted)
        assertEquals(listOf(Bulleted, Bulleted, Bulleted, Plain), (0..3).map(bullets::paragraphStyle))
        assertTrue(bullets.hasParagraphStyle(selection, Bulleted))
        val numbered = bullets.toggleParagraphStyle(selection, Numbered)
        assertTrue(numbered.hasParagraphStyle(selection, Numbered))
        assertEquals(plain.text, numbered.text)
        assertEquals(plain, numbered.toggleParagraphStyle(selection, Numbered))
    }

    @Test
    fun numberedListContinuesAndRenumbersAfterInsertingAndDeletingItems() {
        val original = NoteDocument("First\nТретий").toggleParagraphStyle(TextRange(0, 12), Numbered)
        val added = original.replace(DocumentEdit(5, 5, "\nВторой"), null)
        assertEquals("1.\u00A0\u00A0First\n2.\u00A0\u00A0Второй\n3.\u00A0\u00A0Третий", render(added))
        val removed = added.replace(DocumentEdit(6, 13, ""), null)
        assertEquals(render(original), render(removed))
        val emptyEnd = removed.replace(DocumentEdit(removed.text.length, removed.text.length, "\n"), null)
        assertTrue(render(emptyEnd).endsWith("3.\u00A0\u00A0"))
    }

    @Test
    fun enterAndBackspaceEndAnEmptyListWithoutDeletingTextOrMovingTheSelection() {
        val document = NoteDocument("One\n").toggleParagraphStyle(TextRange(0, 3), Bulleted)
            .toggleParagraphStyle(TextRange(4), Bulleted)
        val editor = NoteEditorState(document, TextRange(4))
        assertTrue(editor.edit(TextFieldValue("One\n\n", TextRange(5))))
        assertEquals("One\n", editor.document.text)
        assertEquals(Plain, editor.document.paragraphStyle(1))
        assertEquals(TextRange(4), editor.value.selection)
        editor.toggleParagraph(Numbered)
        assertTrue(editor.edit(TextFieldValue("One", TextRange(3))))
        assertFalse(editor.endEmptyList())
        assertEquals("One\n", editor.document.text)
        assertEquals(TextRange(4), editor.value.selection)
    }

    @Test
    fun visualListMarkersMapBackToTheRealTextIncludingAtAnEmptyEnd() {
        val document = NoteDocument("A\nБ\n").toggleParagraphStyle(TextRange(0, 3), Numbered)
            .toggleParagraphStyle(TextRange(4), Numbered)
        val result = NoteVisualTransformation(document).filter(AnnotatedString(document.text))
        assertEquals("1.\u00A0\u00A0A\n2.\u00A0\u00A0Б\n3.\u00A0\u00A0", result.text.text)
        for (offset in 0..document.text.length) {
            assertEquals(offset, result.offsetMapping.transformedToOriginal(result.offsetMapping.originalToTransformed(offset)))
        }
        assertEquals(2, result.offsetMapping.transformedToOriginal(7))
        assertEquals(4, result.offsetMapping.transformedToOriginal(result.text.length - 1))
    }

    @Test
    fun repeatedCharactersAndImeCompositionUseTheActualEditLocation() {
        assertEquals(DocumentEdit(1, 1, "а"), textEdit(
            TextFieldValue("ааа", TextRange(1)), TextFieldValue("аааа", TextRange(2))
        ))
        assertEquals(DocumentEdit(1, 2, "ё"), textEdit(
            TextFieldValue(" Ёж", TextRange(3), TextRange(1, 3)), TextFieldValue(" ёж", TextRange(3))
        ))
    }

    @Test
    fun togglingBoldMidCompositionDoesNotRestyleTheAlreadyTypedLetters() {
        val editor = NoteEditorState(NoteDocument("но"), TextRange(2))
        editor.edit(TextFieldValue("но", TextRange(2), TextRange(0, 2)))
        editor.toggleBold()
        editor.edit(TextFieldValue("нот", TextRange(3), TextRange(0, 3)))
        assertEquals(listOf(TextRange(2, 3)), editor.document.boldRanges())
    }

    private fun render(document: NoteDocument): String =
        NoteVisualTransformation(document).filter(AnnotatedString(document.text)).text.text
}
