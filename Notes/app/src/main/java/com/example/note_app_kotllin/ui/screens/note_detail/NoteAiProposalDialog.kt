package com.example.note_app_kotllin.ui.screens.note_detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.note_app_kotllin.R
import com.example.note_app_kotllin.ui.components.NoteDecisionActions
import com.example.note_app_kotllin.ui.components.NoteDecisionDialog
import com.example.note_app_kotllin.ui.components.NoteDecisionIcon
import com.example.note_app_kotllin.ui.components.NoteDecisionTitle

@Composable
internal fun NoteAiProposalDialog(text: String, onReject: () -> Unit, onAccept: () -> Unit) {
    NoteDecisionDialog(
        onDismiss = onReject,
        maxWidth = 368.dp,
        widthFraction = 0.90f,
        dimAmount = 0.44f,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 24.dp)
    ) { dark, compact ->
        val colors = MaterialTheme.colorScheme
        NoteDecisionIcon(
            size = if (compact) 34.dp else 42.dp,
            background = if (dark) colors.surfaceContainerHighest else Color(0xFFF0F0F0)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_note_ai),
                contentDescription = null,
                tint = if (dark) colors.onSurface else Color(0xFF181818),
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(Modifier.height(if (compact) 4.dp else 8.dp))
        NoteDecisionTitle(stringResource(R.string.note_ai_proposal_title))
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.note_ai_proposal_subtitle),
            color = if (dark) colors.onSurfaceVariant else Color(0xFF5A5A5A),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(if (compact) 6.dp else 10.dp))
        Text(
            text = text,
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(if (dark) colors.surfaceContainerHighest else Color(0xFFF7F7F7))
                .verticalScroll(rememberScrollState())
                .padding(10.dp),
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 16.sp),
            textAlign = TextAlign.Start
        )
        Spacer(Modifier.height(if (compact) 8.dp else 26.dp))
        NoteDecisionActions(
            leftLabel = stringResource(R.string.note_ai_accept),
            onLeft = onAccept,
            leftBackground = if (dark) colors.inverseSurface else Color.Black,
            leftForeground = if (dark) colors.inverseOnSurface else Color.White,
            rightLabel = stringResource(R.string.note_ai_reject),
            onRight = onReject,
            rightBackground = if (dark) colors.surfaceContainerHighest else Color(0xFFEFEFEF),
            rightForeground = if (dark) colors.onSurface else Color(0xFF111111)
        )
    }
}
