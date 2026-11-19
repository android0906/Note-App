
package com.example.note_app_kotllin.ui.screens.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.example.note_app_kotllin.R
import com.example.note_app_kotllin.core.navigation.NoteDetail
import com.example.note_app_kotllin.core.navigation.Profile
import com.example.note_app_kotllin.ui.screens.notes.NotesViewModel
import com.example.note_app_kotllin.ui.screens.notes.components.AddNoteTagDialog
import com.example.note_app_kotllin.ui.screens.notes.components.NoteCard
import com.example.note_app_kotllin.ui.screens.notes.components.NoteDeleteDialog
import com.example.note_app_kotllin.ui.screens.notes.components.NoteTagFilterBar
import kotlinx.coroutines.delay

private val SearchBackground = Color(0xFFF0F0F0)
private val CreateButtonColor = Color(0xFFFFD21F)
private val IconColor = Color(0xFF111111)

@Composable
fun HomeScreen(
    navController: NavHostController,
    notesViewModel: NotesViewModel = hiltViewModel()
) {

    // =========================================
    // NOTES STATE
    // =========================================

    val state by notesViewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { notesViewModel.refreshNotes() }
    val listState = rememberLazyListState()
    val tagPanelGesture = rememberTagPanelGesture(
        listState, !state.isTagPanelVisible, notesViewModel::revealTagPanel
    )
    val revealFiltersLabel = stringResource(R.string.note_tags_show_filters)

    // =========================================
    // SEARCH STATE
    // =========================================

    var searchActive by rememberSaveable {
        mutableStateOf(false)
    }

    val focusRequester = remember {
        FocusRequester()
    }

    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    // =========================================
    // DELETE STATE
    // =========================================

    var openedNoteId by rememberSaveable {
        mutableStateOf<String?>(null)
    }
    val snackbarHost = remember { SnackbarHostState() }
    val deleteError = state.errorMessage?.asString()
    LaunchedEffect(deleteError) {
        if (deleteError != null) {
            snackbarHost.showSnackbar(deleteError)
            notesViewModel.clearError()
        }
    }

    // =========================================
    // SEARCH KEYBOARD CONTROL
    // =========================================

    LaunchedEffect(searchActive) {

        if (searchActive) {

            delay(150)

            focusRequester.requestFocus()
            keyboardController?.show()

        } else {

            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    BackHandler(enabled = searchActive) {

        notesViewModel.updateSearchQuery("")
        searchActive = false
        openedNoteId = null
    }

    // =========================================
    // MAIN CONTAINER
    // =========================================

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
    ) {

        // =====================================
        // 1. HEADER CONTAINER
        // =====================================

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(88.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 12.dp)
        ) {

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {

                Text(
                    text = "Заметки",
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(
                            color = Color(0xFFF0F0F0),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {

                    IconButton(
                        onClick = { navController.navigate(Profile) { launchSingleTop = true } }
                    ) {

                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = "Профиль",
                            tint = IconColor,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                }
            }
        }

        // =====================================
        // 2. NOTES CONTAINER
        // =====================================

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = 88.dp,
                    bottom = 80.dp
                )
        ) {
            AnimatedVisibility(
                visible = state.isTagPanelVisible,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                NoteTagFilterBar(
                    tags = state.activeTags,
                    onAdd = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        notesViewModel.openTagDialog()
                    },
                    onRemove = notesViewModel::removeTagFilter,
                    onReset = notesViewModel::resetTagFilters,
                    onHide = notesViewModel::hideTagPanel
                )
            }

            Box(Modifier.fillMaxSize().nestedScroll(tagPanelGesture)) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().semantics {
                        if (!state.isTagPanelVisible) {
                            customActions = listOf(CustomAccessibilityAction(revealFiltersLabel) {
                                notesViewModel.revealTagPanel()
                                true
                            })
                        }
                    }
                ) {
                    items(
                        items = state.filteredNotes,
                        key = { note -> note.id }
                    ) { note ->

                        NoteCard(
                            note = note,

                            isDeleteRevealed = openedNoteId == note.id,

                            onClick = {

                                openedNoteId = null

                                navController.navigate(
                                    NoteDetail(id = note.id)
                                )
                            },

                            onRevealDelete = {
                                openedNoteId = note.id
                            },

                            onCloseDelete = {

                                if (openedNoteId == note.id) {
                                    openedNoteId = null
                                }
                            },

                            onRequestDelete = {

                                notesViewModel.requestDeletion(note.id)
                                keyboardController?.hide()
                            }
                        )
                    }
                }
                if (state.filteredNotes.isEmpty()) {
                    if (state.activeTags.isNotEmpty()) {
                        Column(
                            modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(stringResource(R.string.note_tags_no_results), color = Color(0xFF333333))
                            Text(
                                stringResource(R.string.note_tags_no_results_hint),
                                modifier = Modifier.padding(top = 4.dp),
                                fontSize = 14.sp,
                                color = Color(0xFF606060),
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        Text(
                            text = if (state.notes.isEmpty()) "Пока нет заметок" else "Ничего не найдено",
                            fontSize = 15.sp,
                            color = Color.Gray,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }
            }
        }

        // =====================================
        // 3. BOTTOM PANEL
        // =====================================

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(
                    horizontal = 12.dp,
                    vertical = 12.dp
                )
        ) {

            if (searchActive) {

                // =================================
                // SEARCH MODE
                // =================================

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(
                            color = SearchBackground,
                            shape = RoundedCornerShape(20.dp)
                        )
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Поиск",
                        tint = IconColor,
                        modifier = Modifier.size(23.dp)
                    )

                    BasicTextField(
                        value = state.searchQuery,
                        onValueChange = {
                            notesViewModel.updateSearchQuery(it)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester),
                        singleLine = true,
                        textStyle = TextStyle(
                            fontSize = 16.sp,
                            color = Color.Black
                        ),
                        decorationBox = { innerTextField ->

                            Box {

                                if (state.searchQuery.isEmpty()) {

                                    Text(
                                        text = "Поиск заметок",
                                        fontSize = 16.sp,
                                        color = Color(0xFF777777)
                                    )
                                }

                                innerTextField()
                            }
                        }
                    )

                    IconButton(
                        onClick = {

                            notesViewModel.updateSearchQuery("")
                            searchActive = false
                            openedNoteId = null
                        },
                        modifier = Modifier.size(32.dp)
                    ) {

                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Закрыть поиск",
                            tint = Color.Black,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

            } else {

                // =================================
                // NORMAL MODE
                // =================================

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    // SEARCH BUTTON

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .background(
                                color = SearchBackground,
                                shape = RoundedCornerShape(20.dp)
                            )
                            .clickable {

                                openedNoteId = null
                                searchActive = true
                            }
                            .padding(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {

                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Поиск",
                            tint = IconColor,
                            modifier = Modifier.size(24.dp)
                        )

                        Text(
                            text = "Поиск",
                            fontSize = 16.sp,
                            color = Color(0xFF777777)
                        )
                    }

                    // CREATE NOTE BUTTON

                    Box(
                        modifier = Modifier
                            .size(width = 60.dp, height = 56.dp)
                            .background(
                                color = CreateButtonColor,
                                shape = RoundedCornerShape(18.dp)
                            )
                            .clickable {

                                openedNoteId = null

                                navController.navigate(
                                    NoteDetail()
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {

                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Создать заметку",
                            tint = IconColor,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHost,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 80.dp)
        )
    }

    val pending = state.pendingDeletion
    val note = state.notePendingDeletion
    if (pending != null && note != null) {
        NoteDeleteDialog(
            title = note.title,
            onCancel = { notesViewModel.cancelDeletion(pending) },
            onDelete = {
                openedNoteId = null
                notesViewModel.confirmDeletion(pending)
            }
        )
    }
    if (state.isTagDialogOpen) {
        val inputTag = state.inputTag
        val duplicate = inputTag != null && state.containsFilter(inputTag)
        val inputError = when {
            duplicate -> stringResource(R.string.note_tags_duplicate)
            inputTag == null && state.tagInput.isNotBlank() -> stringResource(R.string.note_tags_invalid)
            else -> null
        }
        AddNoteTagDialog(
            input = state.tagInput,
            error = inputError,
            canAdd = inputTag != null && !duplicate,
            onInputChange = notesViewModel::updateTagInput,
            onCancel = notesViewModel::closeTagDialog,
            onAdd = notesViewModel::addTagFilter
        )
    }
}

@Composable
private fun rememberTagPanelGesture(
    listState: LazyListState,
    canReveal: Boolean,
    onReveal: () -> Unit
): NestedScrollConnection {
    val enabled by rememberUpdatedState(canReveal)
    val reveal by rememberUpdatedState(onReveal)
    val threshold = with(LocalDensity.current) { 48.dp.toPx() }
    return remember(listState, threshold) {
        object : NestedScrollConnection {
            private var startedAtTop: Boolean? = null
            private var downDistance = 0f

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && startedAtTop == null) {
                    startedAtTop = enabled && available.y > 0 && !listState.canScrollBackward
                }
                if (source == NestedScrollSource.UserInput && available.y < 0) downDistance = 0f
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || !enabled ||
                    startedAtTop != true || available.y <= 0f
                ) return Offset.Zero

                downDistance += available.y
                if (downDistance >= threshold) {
                    startedAtTop = false
                    reveal()
                }
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                startedAtTop = null
                downDistance = 0f
                return Velocity.Zero
            }
        }
    }
}
