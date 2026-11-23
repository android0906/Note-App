package com.example.note_app_kotllin

import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.note_app_kotllin.core.navigation.NoteDetail
import com.example.note_app_kotllin.domain.models.Note
import com.example.note_app_kotllin.domain.models.NoteFormatting
import com.example.note_app_kotllin.domain.repositories.INotesRepository
import com.example.note_app_kotllin.ui.screens.home.HomeScreen
import com.example.note_app_kotllin.ui.screens.notes.NotesViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NoteTagFiltersTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private lateinit var session: NoteTestSession

    @Before
    fun signIn() {
        session = NoteTestSession(compose.activity.applicationContext)
        session.signIn()
    }

    @After
    fun signOut() {
        session.close()
    }

    @Test
    fun panelOpensOnAnEmptyListAndClosesWithTheReverseGesture() {
        mount(ObservableNotes(emptyList()))
        action(R.string.note_tags_filter_label).assertDoesNotExist()
        revealPanel()
        addButton().assertIsDisplayed()
        action(R.string.note_tags_reset).assertIsNotEnabled()
        action(R.string.note_tags_filter_label).performTouchInput {
            swipe(center, center - Offset(0f, 120f))
        }
        action(R.string.note_tags_filter_label).assertDoesNotExist()
    }

    @Test
    fun scrollingToTheTopAndPullingAgainAreSeparateGestures() {
        mount(ObservableNotes(List(40) { Note("$it", "Заметка $it", "Текст") }))
        notesList().performScrollToIndex(1)
        notesList().performTouchInput { swipeDown() }
        action(R.string.note_tags_filter_label).assertDoesNotExist()
        notesList().performScrollToIndex(0)
        revealPanel()
    }

    @Test
    fun filtersCombineWithSearchAndReactToEditsAndDeletion() {
        val groceries = Note("a", "Молоко", "#Покупки")
        val work = Note("b", "Работа", "#Работа")
        val both = Note("c", "Список", "Купить молоко\n#покупки #РАБОТА")
        val repository = ObservableNotes(listOf(both, groceries, work))
        val viewModel = mount(repository)
        revealPanel()
        addTag("#Покупки", useIme = true)
        awaitVisible(viewModel, both, groceries)

        addButton().performClick()
        action(R.string.note_tags_add_title).assertIsDisplayed()
        tagInput().assertIsFocused().assertIsDisplayed()
        action(R.string.note_tags_add_confirm).assertIsDisplayed()
        action(R.string.note_tags_cancel).assertIsDisplayed()
        tagInput().performTextReplacement("#покупки")
        action(R.string.note_tags_duplicate).assertIsDisplayed()
        action(R.string.note_tags_add_confirm).assertIsNotEnabled()
        action(R.string.note_tags_cancel).performClick()
        addTag("Работа")
        awaitVisible(viewModel, both)

        compose.onNodeWithText("Поиск").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("Молоко")
        action(R.string.note_tags_reset).performClick()
        awaitVisible(viewModel, both, groceries)
        assertEquals("Молоко", viewModel.state.value.searchQuery)

        addTag("Работа")
        compose.onNodeWithContentDescription("Закрыть поиск").performClick()
        awaitVisible(viewModel, both, work)
        assertEquals(listOf("работа"), viewModel.state.value.activeTags.map { it.key })

        val edited = both.copy(content = "Купить молоко\n#Покупки")
        compose.runOnIdle { repository.items.value = listOf(edited, groceries, work) }
        awaitVisible(viewModel, work)
        compose.onNodeWithText(work.title).performTouchInput { swipeLeft() }
        compose.onNodeWithContentDescription(text(R.string.cd_delete)).performClick()
        action(R.string.note_delete_confirm).performClick()
        awaitVisible(viewModel)
        action(R.string.note_tags_no_results).assertIsDisplayed()
        assertEquals(listOf(work.id), repository.deleted)
        compose.onNodeWithContentDescription(text(R.string.note_tags_remove, "#Работа")).performClick()
        awaitVisible(viewModel, edited, groceries)
        addButton().assertIsDisplayed()
    }

    @Test
    fun invalidInputAndDismissalLeaveTheCurrentFiltersIntact() {
        val viewModel = mount(ObservableNotes(emptyList()))
        revealPanel()
        addTag("Работа")
        addButton().performClick()
        tagInput().performTextReplacement("#два слова")
        action(R.string.note_tags_invalid).assertIsDisplayed()
        action(R.string.note_tags_add_confirm).assertIsNotEnabled()

        pressBack()
        if (viewModel.state.value.isTagDialogOpen) pressBack()
        action(R.string.note_tags_add_title).assertDoesNotExist()
        assertEquals("", viewModel.state.value.tagInput)
        assertEquals(listOf("работа"), viewModel.state.value.activeTags.map { it.key })

        addButton().performClick()
        tagInput().performTextReplacement("Покупки")
        tapOutsideDialog(y = compose.activity.resources.displayMetrics.heightPixels / 5)
        action(R.string.note_tags_add_title).assertDoesNotExist()
        assertEquals(listOf("работа"), viewModel.state.value.activeTags.map { it.key })
    }

    @Test
    fun manyTagsScrollAndActiveFiltersSurviveNavigationAndRecreationUntilSignInChanges() {
        val note = Note("id", "Тестовая заметка", (1..14).joinToString(" ") { "#Тег_$it" })
        val restoration = StateRestorationTester(compose)
        val viewModel = mount(ObservableNotes(listOf(note)), restoration)
        revealPanel()
        compose.runOnIdle {
            (1..14).forEach {
                viewModel.openTagDialog()
                viewModel.updateTagInput("Тег_$it")
                viewModel.addTagFilter()
            }
        }
        val chips = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange))
        chips.performScrollToIndex(0)
        action(R.string.note_tags_reset).assertIsDisplayed()
        chips.performScrollToIndex(14)
        addButton().assertIsDisplayed()
        awaitVisible(viewModel, note)
        compose.onNodeWithText(note.title).performClick()
        compose.onNodeWithText("Редактор").assertIsDisplayed()
        compose.onNodeWithText("Редактор").performClick()
        restoration.emulateSavedInstanceStateRestore()
        action(R.string.note_tags_filter_label).assertIsDisplayed()
        assertEquals(14, viewModel.state.value.activeTags.size)
        action(R.string.note_tags_filter_label).performTouchInput {
            swipe(center, center - Offset(0f, 120f))
        }
        action(R.string.note_tags_filter_label).assertIsDisplayed()

        session.signIn()
        compose.waitUntil(5_000) { !viewModel.state.value.isTagPanelVisible }
        action(R.string.note_tags_filter_label).assertDoesNotExist()
        assertTrue(viewModel.state.value.activeTags.isEmpty())
    }

    @Suppress("DEPRECATION")
    private fun mount(repository: ObservableNotes, restoration: StateRestorationTester? = null): NotesViewModel {
        compose.runOnUiThread {
            compose.activity.enableEdgeToEdge()
            compose.activity.window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        val viewModel = NotesViewModel(repository, session.manager)
        val content: @Composable () -> Unit = {
            val nav = rememberNavController()
            NavHost(nav, startDestination = "home") {
                composable("home") { HomeScreen(nav, viewModel) }
                composable<NoteDetail> {
                    TextButton(onClick = { nav.popBackStack() }) {
                        Text("Редактор")
                    }
                }
            }
        }
        if (restoration == null) compose.setContent(content) else restoration.setContent(content)
        return viewModel
    }

    private fun addTag(value: String, useIme: Boolean = false) {
        addButton().performClick()
        compose.onNode(hasSetTextAction() and hasAnyAncestor(isDialog()) and hasText("#")).assertExists()
        val input = tagInput()
        input.assertIsFocused()
        input.performTextReplacement(value)
        input.assertTextContains(value.removePrefix("#"))
        val confirm = action(R.string.note_tags_add_confirm)
        confirm.assertIsEnabled().assertIsDisplayed()
        if (useIme) input.performImeAction() else confirm.performClick()
        action(R.string.note_tags_add_title).assertDoesNotExist()
    }

    private fun revealPanel() {
        notesList().performTouchInput { swipeDown() }
        action(R.string.note_tags_filter_label).assertIsDisplayed()
    }

    private fun awaitVisible(viewModel: NotesViewModel, vararg notes: Note) {
        compose.waitUntil(5_000) { viewModel.state.value.filteredNotes == notes.toList() }
    }

    private fun notesList() = compose.onNode(
        SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex) and
            SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
    )

    private fun addButton() = compose.onNodeWithContentDescription(text(R.string.note_tags_add_title))
    private fun tagInput() = compose.onNode(hasSetTextAction() and hasAnyAncestor(isDialog()))
    private fun action(resource: Int) = compose.onNodeWithText(text(resource))
    private fun text(resource: Int, vararg arguments: Any) = compose.activity.getString(resource, *arguments)

    private fun pressBack() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        instrumentation.uiAutomation.waitForIdle(500, 5_000)
        compose.waitForIdle()
    }

    private class ObservableNotes(notes: List<Note>) : INotesRepository {
        val items = MutableStateFlow(notes)
        val deleted = mutableListOf<String>()

        override fun getAllNotes() = items
        override fun requestSync() = Unit
        override suspend fun syncNotes(expectedUserId: String?) = Result.success(Unit)
        override suspend fun deleteNote(id: String): Result<Unit> {
            deleted += id
            items.value = items.value.filterNot { it.id == id }
            return Result.success(Unit)
        }

        override suspend fun getNoteById(id: String) = error("Unexpected note load")
        override suspend fun createNote(title: String, content: String, formatting: NoteFormatting?) =
            error("Unexpected note creation")
        override suspend fun updateNote(id: String, title: String, content: String, formatting: NoteFormatting?) =
            error("Unexpected note update")
    }
}
