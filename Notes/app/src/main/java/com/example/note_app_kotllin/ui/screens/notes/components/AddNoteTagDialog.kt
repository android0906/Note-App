package com.example.note_app_kotllin.ui.screens.notes.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.note_app_kotllin.R
import com.example.note_app_kotllin.ui.components.NoteDecisionActions
import com.example.note_app_kotllin.ui.components.NoteDecisionDialog
import com.example.note_app_kotllin.ui.components.NoteDecisionIcon
import com.example.note_app_kotllin.ui.components.NoteDecisionTitle
import com.example.note_app_kotllin.ui.components.NoteHashtagYellow

@Composable
internal fun AddNoteTagDialog(
    input: String,
    error: String?,
    canAdd: Boolean,
    onInputChange: (String) -> Unit,
    onCancel: () -> Unit,
    onAdd: () -> Unit
) {
    NoteDecisionDialog(
        onDismiss = onCancel,
        maxWidth = 340.dp,
        widthFraction = 0.86f,
        dimAmount = 0.44f,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        darkTheme = false,
        resizeForIme = true
    ) { _, _ ->
        val focus = remember { FocusRequester() }
        val keyboard = LocalSoftwareKeyboardController.current
        val inputLabel = stringResource(R.string.note_tags_name)
        val confirm: () -> Unit = {
            if (canAdd) {
                keyboard?.hide()
                onAdd()
            }
        }

        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val compact = maxHeight < 215.dp
            val title = stringResource(R.string.note_tags_add_title)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (compact) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TagDialogIcon(compact = true)
                            NoteDecisionTitle(title)
                        }
                    } else {
                        TagDialogIcon(compact = false)
                        Spacer(Modifier.height(6.dp))
                        NoteDecisionTitle(title)
                    }
                    Text(
                        stringResource(R.string.note_tags_add_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        color = Color(0xFF5A5A5A)
                    )
                }

                Spacer(Modifier.height(if (compact) 4.dp else 12.dp))
                BasicTextField(
                    value = input,
                    onValueChange = onInputChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focus)
                        .semantics { contentDescription = inputLabel },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color(0xFF171717)),
                    cursorBrush = SolidColor(Color.Black),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done, autoCorrectEnabled = false),
                    keyboardActions = KeyboardActions(onDone = { confirm() }),
                    decorationBox = { innerField ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .background(Color(0xFFF1F1F1), RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("#", style = MaterialTheme.typography.bodyLarge)
                            Box(Modifier.weight(1f)) { innerField() }
                        }
                    }
                )
                if (error != null) {
                    Text(
                        error,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Spacer(Modifier.height(if (compact) 4.dp else 10.dp))
                NoteDecisionActions(
                    leftLabel = stringResource(R.string.note_tags_cancel),
                    onLeft = onCancel,
                    leftBackground = Color(0xFFEFEFEF),
                    leftForeground = Color(0xFF111111),
                    rightLabel = stringResource(R.string.note_tags_add_confirm),
                    onRight = confirm,
                    rightBackground = Color.Black,
                    rightForeground = Color.White,
                    rightEnabled = canAdd
                )
            }
            LaunchedEffect(focus) {
                focus.requestFocus()
                keyboard?.show()
            }
        }
    }
}

@Composable
private fun TagDialogIcon(compact: Boolean) {
    NoteDecisionIcon(if (compact) 24.dp else 42.dp, NoteHashtagYellow) {
        Text(
            "#",
            modifier = Modifier.clearAndSetSemantics {},
            fontSize = if (compact) 16.sp else 22.sp,
            color = Color(0xFF181818)
        )
    }
}
