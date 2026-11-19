package com.example.note_app_kotllin.ui.screens.note_detail

import android.view.KeyEvent as AndroidKeyEvent
import android.view.inputmethod.InputConnectionWrapper
import android.view.inputmethod.TextAttribute
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun NoteBodyEditor(
    editor: NoteEditorState,
    onFocus: (Boolean) -> Unit,
    onDocumentChange: () -> Unit
) {
    val document = editor.document
    val transformation = remember(document) { NoteVisualTransformation(document) }
    val onChange by rememberUpdatedState(onDocumentChange)
    fun finishEmptyList(): Boolean {
        if (!editor.endEmptyList()) return false
        onChange()
        return true
    }
    // At offset zero a soft Backspace never changes text, so onValueChange alone cannot see it.
    val interceptor = remember(editor) {
        PlatformTextInputInterceptor { request, next ->
            next.startInputMethod { info ->
                object : InputConnectionWrapper(request.createInputConnection(info), false) {
                    override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean =
                        (beforeLength == 1 && afterLength == 0 && finishEmptyList()) ||
                            super.deleteSurroundingText(beforeLength, afterLength)

                    override fun deleteSurroundingTextInCodePoints(beforeLength: Int, afterLength: Int): Boolean =
                        (beforeLength == 1 && afterLength == 0 && finishEmptyList()) ||
                            super.deleteSurroundingTextInCodePoints(beforeLength, afterLength)

                    override fun sendKeyEvent(event: AndroidKeyEvent): Boolean {
                        // Some IMEs send a key event instead of committing a newline, with
                        // modifiers left over from a previous hardware shortcut.
                        val enter = event.keyCode == AndroidKeyEvent.KEYCODE_ENTER ||
                            event.keyCode == AndroidKeyEvent.KEYCODE_NUMPAD_ENTER
                        val softKey = (event.flags and AndroidKeyEvent.FLAG_SOFT_KEYBOARD) != 0
                        val lineBreak = softKey || event.hasNoModifiers() ||
                            event.hasModifiers(AndroidKeyEvent.META_SHIFT_ON)
                        if (!enter || !lineBreak) {
                            return super.sendKeyEvent(event)
                        }
                        if (event.action != AndroidKeyEvent.ACTION_DOWN) return true
                        if (finishEmptyList()) return true

                        super.beginBatchEdit()
                        return try {
                            super.finishComposingText()
                            super.commitText("\n", 1)
                        } finally {
                            super.endBatchEdit()
                        }
                    }

                    override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean =
                        (text?.toString() == "\n" && finishEmptyList()) || super.commitText(text, newCursorPosition)

                    @RequiresApi(33)
                    override fun commitText(
                        text: CharSequence, newCursorPosition: Int, textAttribute: TextAttribute?
                    ): Boolean = (text.toString() == "\n" && finishEmptyList()) ||
                        super.commitText(text, newCursorPosition, textAttribute)
                }
            }
        }
    }
    InterceptPlatformTextInput(interceptor) {
        BasicTextField(
            value = editor.value,
            onValueChange = { if (editor.edit(it)) onDocumentChange() },
            modifier = Modifier
                .fillMaxSize()
                .onFocusChanged { onFocus(it.hasFocus) }
                .onPreviewKeyEvent { event ->
                    event.type == KeyEventType.KeyDown && when (event.nativeKeyEvent.keyCode) {
                        AndroidKeyEvent.KEYCODE_DEL, AndroidKeyEvent.KEYCODE_ENTER,
                        AndroidKeyEvent.KEYCODE_NUMPAD_ENTER -> finishEmptyList()
                        else -> false
                    }
                }
                .verticalScroll(rememberScrollState()),
            visualTransformation = transformation,
            textStyle = TextStyle(fontSize = 16.sp, lineHeight = 25.sp, color = Color(0xFF222222))
        )
    }
}
