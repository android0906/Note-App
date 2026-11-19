package com.example.note_app_kotllin.ui.screens.profile

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.findViewTreeOnBackPressedDispatcherOwner
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.note_app_kotllin.R
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditProfileSheet(
    state: ProfileSheetState.Edit,
    onNameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    canDismiss: () -> Boolean,
    onDismiss: () -> Unit,
    onDismissConfirmation: () -> Unit,
    onDiscard: () -> Unit,
    onSave: () -> Unit
) {
    val confirmDismiss by rememberUpdatedState(canDismiss)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = remember { { target -> target != SheetValue.Hidden || confirmDismiss() } }
    )
    val scope = rememberCoroutineScope()
    val finishDismiss by rememberUpdatedState(onDismiss)

    LaunchedEffect(state.isClosing) {
        if (state.isClosing) {
            sheetState.hide()
            if (!sheetState.isVisible) finishDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false)
    ) {
        // Route back through the same gate before Material starts the hide animation.
        val backOwner = LocalView.current.findViewTreeOnBackPressedDispatcherOwner()
        if (backOwner != null) {
            CompositionLocalProvider(
                LocalOnBackPressedDispatcherOwner provides backOwner,
                LocalLifecycleOwner provides backOwner
            ) {
                BackHandler {
                    if (!state.isClosing && confirmDismiss()) scope.launch {
                        sheetState.hide()
                        if (!sheetState.isVisible) finishDismiss()
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SheetTitle(stringResource(R.string.profile_edit))
            val enabled = !state.isSaving && !state.isClosing
            OutlinedTextField(
                value = state.name,
                onValueChange = onNameChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.profile_name)) },
                supportingText = state.nameError?.let { error -> { Text(stringResource(error)) } },
                isError = state.nameError != null,
                enabled = enabled,
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
            )
            OutlinedTextField(
                value = state.email,
                onValueChange = onEmailChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.profile_email)) },
                supportingText = state.emailError?.let { error -> { Text(stringResource(error)) } },
                isError = state.emailError != null,
                enabled = enabled,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
            )
            state.saveError?.let {
                Text(stringResource(it), color = MaterialTheme.colorScheme.error)
            }
            if (state.isSaving) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text(stringResource(R.string.profile_saving))
                }
            }
        }
    }

    if (state.showConfirmation) {
        AlertDialog(
            onDismissRequest = onDismissConfirmation,
            title = { Text(stringResource(R.string.profile_confirm_title)) },
            text = { Text(stringResource(R.string.profile_confirm_message)) },
            confirmButton = { TextButton(onClick = onSave) { Text(stringResource(R.string.profile_confirm_yes)) } },
            dismissButton = { TextButton(onClick = onDiscard) { Text(stringResource(R.string.profile_confirm_no)) } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AiModelsSheet(state: ProfileSheetState.Models, onDismiss: () -> Unit, onRetry: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SheetTitle(stringResource(R.string.profile_models_title))
            val models = state.data
            when {
                models != null -> models.availableModels.forEach { model ->
                    ModelRow(model, selected = model == models.selectedModel)
                }
                state.loadFailed -> {
                    Text(stringResource(R.string.profile_models_error), textAlign = TextAlign.Center)
                    TextButton(onClick = onRetry) { Text(stringResource(R.string.profile_models_retry)) }
                }
                else -> CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            }
        }
    }
}

@Composable
private fun SheetTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun ModelRow(name: String, selected: Boolean) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { this.selected = selected },
        shape = RoundedCornerShape(12.dp),
        color = if (selected) ProfileAccent.copy(alpha = 0.12f) else colors.surface,
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, if (selected) ProfileAccent else colors.outlineVariant)
    ) {
        Row(
            modifier = Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            if (selected) {
                Box(
                    modifier = Modifier.size(20.dp).background(ProfileAccent, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.Black)
                }
            }
        }
    }
}
