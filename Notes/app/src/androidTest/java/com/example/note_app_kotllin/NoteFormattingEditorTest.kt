package com.example.note_app_kotllin

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.text.TextRange
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.note_app_kotllin.domain.models.NoteDocument
import com.example.note_app_kotllin.domain.models.NoteParagraphStyle.*
import com.example.note_app_kotllin.ui.screens.note_detail.NoteBodyEditor
import com.example.note_app_kotllin.ui.screens.note_detail.NoteEditorState
import com.example.note_app_kotllin.ui.screens.note_detail.NoteFormattingToolbar
import com.example.note_app_kotllin.ui.screens.note_detail.boldRanges
import com.example.note_app_kotllin.ui.screens.note_detail.paragraphStyle
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class NoteFormattingEditorTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun toolbarKeepsFocusAndExactSelectionForInlineAndParagraphChanges() {
        val reader = mount("Первый пункт\nSecond item\nТретий пункт")
        val field = compose.onNode(hasSetTextAction())
        field.performClick()
        field.performTextInputSelection(TextRange(0, 6))
        val bold = compose.onNodeWithContentDescription("Жирный текст")
        bold.performClick()
        bold.assertIsSelected()
        field.assertIsFocused()
        compose.runOnIdle {
            assertEquals(TextRange(0, 6), reader.value.selection)
            assertEquals(listOf(TextRange(0, 6)), reader.document.boldRanges())
        }

        val partial = TextRange(2, 23)
        field.performTextInputSelection(partial)
        val bullets = compose.onNodeWithContentDescription("Маркированный список")
        bullets.performClick()
        bullets.assertIsSelected()
        val numbers = compose.onNodeWithContentDescription("Нумерованный список")
        numbers.performClick()
        numbers.assertIsSelected()
        field.assertIsFocused()
        compose.runOnIdle {
            assertEquals(partial, reader.value.selection)
            assertEquals(listOf(Numbered, Numbered, Plain), (0..2).map(reader.document::paragraphStyle))
        }
        numbers.performClick()
        compose.runOnIdle { assertEquals(Plain, reader.document.paragraphStyle(1)) }
    }

    @Test
    fun enterContinuesTheListAndEnterOrBackspaceEndsAnEmptyItem() {
        val editor = mount("")
        val field = compose.onNode(hasSetTextAction())
        field.performClick()
        val bullets = compose.onNodeWithContentDescription("Маркированный список")
        bullets.performClick()
        field.performKeyInput { pressKey(Key.Backspace) }
        compose.runOnIdle { assertEquals(Plain, editor.document.paragraphStyle(0)) }
        bullets.performClick()
        field.performTextInput("Ёж и Notes")
        field.performKeyInput { pressKey(Key.Enter) }
        compose.runOnIdle {
            assertEquals("Ёж и Notes\n", editor.document.text)
            assertEquals(Bulleted, editor.document.paragraphStyle(1))
        }
        field.performKeyInput { pressKey(Key.Enter) }
        compose.runOnIdle {
            assertEquals("Ёж и Notes\n", editor.document.text)
            assertEquals(Plain, editor.document.paragraphStyle(1))
            assertEquals(TextRange(editor.document.text.length), editor.value.selection)
        }
        field.assertIsFocused()
    }

    private fun mount(text: String): NoteEditorState {
        val editor = NoteEditorState(NoteDocument(text))
        compose.setContent {
            var focused by remember { mutableStateOf(false) }
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f)) {
                    NoteBodyEditor(editor, onFocus = { focused = it }, onDocumentChange = {})
                }
                NoteFormattingToolbar(editor, enabled = focused, onDocumentChange = {})
            }
        }
        return editor
    }
}
