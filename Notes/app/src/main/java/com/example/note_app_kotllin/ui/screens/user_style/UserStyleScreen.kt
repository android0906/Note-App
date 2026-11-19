package com.example.note_app_kotllin.ui.screens.user_style

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.note_app_kotllin.R
import com.example.note_app_kotllin.data.datasoruces.local.room.entities.MAX_STYLE_LENGTH
import com.example.note_app_kotllin.ui.components.EditorDivider
import com.example.note_app_kotllin.ui.components.EditorHeader
import kotlinx.coroutines.launch

@Composable
fun UserStyleScreen(onBack: () -> Unit, viewModel: UserStyleViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val uiScope = rememberCoroutineScope()
    var leaving by remember { mutableStateOf(false) }
    val goBack: () -> Unit = {
        if (!leaving) {
            leaving = true
            uiScope.launch {
                if (viewModel.saveNow()) onBack() else leaving = false
            }
        }
    }
    BackHandler(onBack = goBack)
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        uiScope.launch { viewModel.saveNow() }
    }

    Column(
        modifier = Modifier.fillMaxSize()
            .background(Color.White)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .padding(horizontal = 18.dp)
    ) {
        EditorHeader(
            onBack = goBack,
            canGoBack = !leaving,
            isLoading = state.isLoading && !state.hasError,
            isSaving = state.isSaving,
            isSaved = state.isSaved,
            hasError = state.hasError
        )
        Text(
            text = stringResource(R.string.user_style_title),
            modifier = Modifier.padding(top = 12.dp, bottom = 16.dp),
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold,
            color = Color.Black
        )
        EditorDivider()
        if (!state.isLoading) {
            BasicTextField(
                value = state.text,
                onValueChange = viewModel::edit,
                enabled = !leaving,
                modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 18.dp, bottom = 12.dp),
                textStyle = TextStyle(color = Color.Black, fontSize = 16.sp, lineHeight = 24.sp),
                decorationBox = { innerField ->
                    Box {
                        if (state.text.isEmpty()) {
                            Text(
                                text = stringResource(R.string.user_style_placeholder),
                                color = Color(0xFF6D6D6D),
                                fontSize = 16.sp,
                                lineHeight = 24.sp
                            )
                        }
                        innerField()
                    }
                }
            )
        }
        if (state.limitReached) {
            Text(
                text = stringResource(R.string.user_style_limit, MAX_STYLE_LENGTH),
                modifier = Modifier.padding(bottom = 12.dp),
                color = Color(0xFFD94A4A),
                fontSize = 12.sp
            )
        }
    }
}
