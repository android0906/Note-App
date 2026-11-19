package com.example.note_app_kotllin.ui.components

import android.view.WindowManager
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.example.note_app_kotllin.core.theme.NoteappkotllinTheme

@Composable
internal fun NoteDecisionDialog(
    onDismiss: () -> Unit,
    maxWidth: Dp,
    widthFraction: Float,
    dimAmount: Float,
    contentPadding: PaddingValues,
    lightSurface: Color = Color.White,
    darkTheme: Boolean = isSystemInDarkTheme() || MaterialTheme.colorScheme.surface.luminance() < 0.5f,
    resizeForIme: Boolean = false,
    content: @Composable ColumnScope.(dark: Boolean, compact: Boolean) -> Unit
) {
    val configuration = LocalConfiguration.current
    val compact = configuration.screenHeightDp < 420
    val maxHeight = configuration.screenHeightDp.dp * (if (compact) 0.94f else 0.88f)
    Dialog(
        onDismissRequest = onDismiss,
        // The platform width mode also preserves the window's IME-adjusted height constraints.
        properties = DialogProperties(usePlatformDefaultWidth = resizeForIme)
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            window?.setDimAmount(dimAmount)
            if (resizeForIme) {
                @Suppress("DEPRECATION")
                window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            }
        }
        NoteappkotllinTheme(darkTheme = darkTheme) {
            Surface(
                modifier = Modifier
                    .width(minOf(maxWidth, configuration.screenWidthDp.dp * widthFraction))
                    .heightIn(max = maxHeight),
                shape = RoundedCornerShape(18.dp),
                color = if (darkTheme) MaterialTheme.colorScheme.surfaceContainerHigh else lightSurface,
                contentColor = if (darkTheme) MaterialTheme.colorScheme.onSurface else Color(0xFF111111),
                shadowElevation = 10.dp
            ) {
                Column(
                    modifier = Modifier.padding(contentPadding),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    content(darkTheme, compact)
                }
            }
        }
    }
}

@Composable
internal fun NoteDecisionIcon(size: Dp, background: Color, icon: @Composable () -> Unit) {
    Surface(modifier = Modifier.size(size), shape = CircleShape, color = background) {
        Box(contentAlignment = Alignment.Center) { icon() }
    }
}

@Composable
internal fun NoteDecisionTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier.semantics { heading() },
        style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center
    )
}

@Composable
internal fun NoteDecisionActions(
    leftLabel: String,
    onLeft: () -> Unit,
    leftBackground: Color,
    leftForeground: Color,
    rightLabel: String,
    onRight: () -> Unit,
    rightBackground: Color,
    rightForeground: Color,
    rightEnabled: Boolean = true
) {
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        NoteDecisionButton(leftLabel, onLeft, leftBackground, leftForeground, Modifier.weight(1f).fillMaxHeight())
        NoteDecisionButton(
            rightLabel, onRight, rightBackground, rightForeground,
            Modifier.weight(1f).fillMaxHeight(), enabled = rightEnabled
        )
    }
}

@Composable
private fun NoteDecisionButton(
    label: String,
    onClick: () -> Unit,
    background: Color,
    foreground: Color,
    modifier: Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = background, contentColor = foreground),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}
