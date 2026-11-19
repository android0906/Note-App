package com.example.note_app_kotllin.ui.screens.note_detail

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.example.note_app_kotllin.R
import com.example.note_app_kotllin.domain.models.NoteAiMode
import com.example.note_app_kotllin.domain.models.NoteDocument
import com.example.note_app_kotllin.ui.components.EditorDivider
import com.example.note_app_kotllin.ui.components.EditorHeader
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteDetailScreen(
    id: String?,
    navController: NavHostController,
    viewModel: NoteDetailViewModel = hiltViewModel()
) {
    var titleText by rememberSaveable(id) { mutableStateOf("") }
    val editor = rememberSaveable(id, saver = NoteEditorState.Saver) { NoteEditorState() }
    var bodyFocused by remember(id) { mutableStateOf(false) }
    var editorReady by rememberSaveable(id) { mutableStateOf(false) }
    var hasLocalDraft by rememberSaveable(id) { mutableStateOf(false) }

    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val keyboardVisible = WindowInsets.isImeVisible || WindowInsets.ime.getBottom(LocalDensity.current) > 0

    fun saveEditorChange() {
        hasLocalDraft = true
        viewModel.scheduleAutoSave(titleText, editor.document)
    }

    // Load an existing note from Room. The route carries only its ID.
    LaunchedEffect(id) {
        if (editorReady && viewModel.hasLoadedEditor(id)) return@LaunchedEffect
        editorReady = false
        val result = viewModel.loadNote(id)
        if (result.isSuccess) {
            if (!hasLocalDraft) {
                val note = result.getOrNull()
                titleText = note?.title.orEmpty()
                editor.load(NoteDocument(note?.content.orEmpty(), note?.formatting))
            } else {
                // A draft restored by rememberSaveable may be newer than Room.
                viewModel.scheduleAutoSave(titleText, editor.document)
            }
        }
        editorReady = result.isSuccess
    }

    var isLeaving by remember(id) { mutableStateOf(false) }

    fun processNote(mode: NoteAiMode) {
        if (isLeaving || !editorReady) return
        viewModel.requestAiProposal(editor.document, mode)
    }

    val saveAndGoBack: () -> Unit = {
        if (editorReady && !isLeaving) {
            isLeaving = true
            viewModel.cancelAi()
            viewModel.cancelPendingAutoSave()
            keyboardController?.hide()
            focusManager.clearFocus()
            scope.launch {
                val result = viewModel.saveDraft(titleText, editor.document)
                if (result.isSuccess) {
                    navController.popBackStack()
                } else {
                    isLeaving = false
                }
            }
        }
    }

    BackHandler(enabled = editorReady) {
        saveAndGoBack()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .padding(horizontal = 18.dp)
    ) {
        EditorHeader(
            onBack = saveAndGoBack,
            canGoBack = editorReady,
            isLoading = !editorReady && state.isLoading,
            isSaving = state.isSaving,
            isSaved = state.isSaved,
            hasError = state.errorMessage != null
        )

        if (!editorReady && state.errorMessage == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Загрузка заметки...", color = Color.Gray)
            }
        } else if (state.errorMessage != null && id != null && state.note == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(state.errorMessage ?: "Не удалось загрузить заметку", color = Color(0xFFD94A4A))
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 16.dp)
            ) {
                if (titleText.isEmpty()) {
                    Text(
                        text = "Заголовок",
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFAAAAAA)
                    )
                }
                BasicTextField(
                    value = titleText,
                    onValueChange = {
                        titleText = it
                        saveEditorChange()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = TextStyle(
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    ),
                    singleLine = true
                )
            }

            EditorDivider()

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(top = 18.dp)
            ) {
                if (editor.document.text.isEmpty() && editor.document.formatting == null) {
                    Text(
                        text = "Начните писать...",
                        fontSize = 16.sp,
                        color = Color(0xFFAAAAAA)
                    )
                }
                NoteBodyEditor(
                    editor = editor,
                    onFocus = { bodyFocused = it },
                    onDocumentChange = ::saveEditorChange
                )
            }

            if (state.isProcessingNote) {
                Row(
                    modifier = Modifier.padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text("ИИ обрабатывает заметку…", fontSize = 13.sp, color = Color.Gray)
                }
            }
            state.aiError?.let {
                Text(it.asString(), modifier = Modifier.padding(vertical = 6.dp), fontSize = 13.sp, color = Color(0xFFD94A4A))
            }

            if (keyboardVisible) {
                NoteFormattingToolbar(editor, enabled = bodyFocused, onDocumentChange = ::saveEditorChange)
            } else if (editorReady) {
                NoteActions(
                    onAppend = { processNote(NoteAiMode.CONTINUE) },
                    onSummarize = { processNote(NoteAiMode.SUMMARIZE) },
                    enabled = !state.isProcessingNote && state.aiProposal == null && !isLeaving
                )
            }
        }
    }

    if (editorReady && !isLeaving) {
        state.aiProposal?.let { proposal ->
            NoteAiProposalDialog(
                text = proposal.text,
                onReject = { viewModel.rejectAiProposal(proposal) },
                onAccept = {
                    val document = viewModel.acceptAiProposal(proposal, titleText, editor.document)
                    if (document != null) {
                        if (document != editor.document) editor.load(document)
                        hasLocalDraft = true
                    }
                }
            )
        }
    }
}

@Composable
private fun NoteActions(onAppend: () -> Unit, onSummarize: () -> Unit, enabled: Boolean) {
    val stackIcons = LocalConfiguration.current.screenWidthDp < 400 &&
        LocalDensity.current.fontScale > 1.2f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        NoteActionButton(
            label = stringResource(R.string.note_action_append),
            icon = rememberVectorPainter(Icons.Default.Edit),
            containerColor = Color(0xFFF1F1F1),
            contentColor = Color.Black,
            onClick = onAppend,
            enabled = enabled,
            stackIcon = stackIcons,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
        NoteActionButton(
            label = stringResource(R.string.note_action_summarize),
            icon = painterResource(R.drawable.ic_layers),
            containerColor = Color.Black,
            contentColor = Color.White,
            onClick = onSummarize,
            enabled = enabled,
            stackIcon = stackIcons,
            modifier = Modifier
                .weight(if (stackIcons) 1f else 1.2f)
                .fillMaxHeight()
        )
    }
}

@Composable
private fun NoteActionButton(
    label: String,
    icon: Painter,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    enabled: Boolean,
    stackIcon: Boolean,
    modifier: Modifier
) {
    val content: @Composable () -> Unit = {
        Icon(painter = icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Text(
            text = label,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
    }

    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 52.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
    ) {
        if (stackIcon) {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) { content() }
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) { content() }
        }
    }
}
