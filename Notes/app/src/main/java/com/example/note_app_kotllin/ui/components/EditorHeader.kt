package com.example.note_app_kotllin.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.note_app_kotllin.R

@Composable
internal fun EditorHeader(
    onBack: () -> Unit,
    canGoBack: Boolean,
    isLoading: Boolean,
    isSaving: Boolean,
    isSaved: Boolean,
    hasError: Boolean
) {
    val backLabel = stringResource(R.string.editor_back)
    Row(
        modifier = Modifier.fillMaxWidth().height(55.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, enabled = canGoBack, modifier = Modifier.semantics {
            contentDescription = backLabel
        }) {
            Text("‹", fontSize = 36.sp, color = Color.Black)
        }
        Text(
            text = stringResource(when {
                isLoading -> R.string.editor_loading
                isSaving -> R.string.editor_saving
                hasError -> R.string.editor_save_error
                isSaved -> R.string.editor_saved
                else -> R.string.editor_unsaved
            }),
            fontSize = 12.sp,
            color = if (hasError) Color(0xFFD94A4A) else Color(0xFF6D6D6D)
        )
    }
}

@Composable
internal fun EditorDivider() {
    HorizontalDivider(thickness = 0.8.dp, color = Color(0xFFEAEAEA))
}
