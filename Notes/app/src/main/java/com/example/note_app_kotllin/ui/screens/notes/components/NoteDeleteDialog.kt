package com.example.note_app_kotllin.ui.screens.notes.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.note_app_kotllin.R
import com.example.note_app_kotllin.ui.components.NoteDecisionActions
import com.example.note_app_kotllin.ui.components.NoteDecisionDialog
import com.example.note_app_kotllin.ui.components.NoteDecisionIcon
import com.example.note_app_kotllin.ui.components.NoteDecisionTitle

@Composable
internal fun NoteDeleteDialog(title: String, onCancel: () -> Unit, onDelete: () -> Unit) {
    NoteDecisionDialog(
        onDismiss = onCancel,
        maxWidth = 288.dp,
        widthFraction = 0.86f,
        dimAmount = 0.52f,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 16.dp),
        lightSurface = Color(0xFFF7F7F7)
    ) { dark, compact ->
        val colors = MaterialTheme.colorScheme
        NoteDecisionIcon(
            size = if (compact) 40.dp else 48.dp,
            background = if (dark) colors.errorContainer else Color(0xFFF6DDDA)
        ) {
            Icon(
                imageVector = Icons.Default.Delete,
                contentDescription = null,
                tint = if (dark) colors.onErrorContainer else Color(0xFFE4352B),
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(Modifier.height(if (compact) 4.dp else 10.dp))
        NoteDecisionTitle(stringResource(R.string.note_delete_title))
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.note_delete_message, noteDisplayTitle(title)),
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp),
            color = if (dark) colors.onSurfaceVariant else Color(0xFF505050),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(if (compact) 8.dp else 14.dp))
        NoteDecisionActions(
            leftLabel = stringResource(R.string.note_delete_cancel),
            onLeft = onCancel,
            leftBackground = if (dark) colors.surfaceContainerHighest else Color(0xFFEAEAEA),
            leftForeground = if (dark) colors.onSurface else Color(0xFF111111),
            rightLabel = stringResource(R.string.note_delete_confirm),
            onRight = onDelete,
            rightBackground = if (dark) colors.error else Color(0xFFDC382F),
            rightForeground = if (dark) colors.onError else Color.White
        )
    }
}

@Composable
internal fun noteDisplayTitle(title: String): String =
    title.ifBlank { stringResource(R.string.note_untitled) }
