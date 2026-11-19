package com.example.note_app_kotllin.ui.screens.note_detail

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.note_app_kotllin.R
import com.example.note_app_kotllin.domain.models.NoteParagraphStyle

@Composable
internal fun NoteFormattingToolbar(
    editor: NoteEditorState,
    enabled: Boolean,
    onDocumentChange: () -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        HorizontalDivider(thickness = 0.8.dp, color = Color(0xFFEAEAEA))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            FormatButton("B", R.string.note_format_bold, enabled, editor.boldActive) {
                if (editor.toggleBold()) onDocumentChange()
            }
            for (tool in ParagraphTools) {
                FormatButton(tool.symbol, tool.label, enabled, editor.paragraphActive(tool.style)) {
                    editor.toggleParagraph(tool.style)
                    onDocumentChange()
                }
            }
        }
    }
}

@Composable
private fun FormatButton(
    symbol: String,
    @StringRes label: Int,
    enabled: Boolean,
    active: Boolean,
    onClick: () -> Unit
) {
    val description = stringResource(label)
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .size(48.dp)
            .focusProperties { canFocus = false }
            .semantics {
                contentDescription = description
                selected = enabled && active
            },
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.textButtonColors(
            containerColor = if (active && enabled) Color.Black else Color.Transparent,
            contentColor = if (active && enabled) Color.White else Color.Black
        )
    ) {
        Text(symbol, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

private data class ParagraphTool(val symbol: String, @StringRes val label: Int, val style: NoteParagraphStyle)

private val ParagraphTools = listOf(
    ParagraphTool("H", R.string.note_format_heading, NoteParagraphStyle.Heading),
    ParagraphTool("•", R.string.note_format_bulleted, NoteParagraphStyle.Bulleted),
    ParagraphTool("1.", R.string.note_format_numbered, NoteParagraphStyle.Numbered)
)
