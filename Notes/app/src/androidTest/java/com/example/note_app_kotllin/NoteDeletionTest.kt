package com.example.note_app_kotllin

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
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
class NoteDeletionTest {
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
    fun swipeOpensConfirmationAndOnlyExplicitConfirmationDeletesTheSelectedId() {
        val first = Note("first", "Название первой заметки", "Первая")
        val selected = Note("selected", "Выбранная заметка", "Вторая")
        val notes = TestNotes(first, selected)
        val viewModel = mount(notes)
        val title = compose.activity.getString(R.string.note_delete_title)

        repeat(3) { dismissal ->
            revealAndOpen(selected.title)
            compose.onNodeWithText(
                compose.activity.getString(R.string.note_delete_message, selected.title)
            ).assertExists()
            compose.runOnIdle { assertTrue(notes.deletions.isEmpty()) }
            when (dismissal) {
                0 -> action(R.string.note_delete_cancel).performClick()
                1 -> InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
                else -> tapOutsideDialog()
            }
            compose.onNodeWithText(title).assertDoesNotExist()
            compose.onNodeWithText(selected.title).assertIsDisplayed()
        }

        revealAndOpen(selected.title)
        val pending = requireNotNull(viewModel.state.value.pendingDeletion)
        action(R.string.note_delete_confirm).performClick()
        compose.runOnIdle { viewModel.confirmDeletion(pending) }
        compose.onNodeWithText(title).assertDoesNotExist()
        compose.onNodeWithText(selected.title).assertDoesNotExist()
        compose.onNodeWithText(first.title).assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf(selected.id), notes.deletions) }
    }

    @Test
    fun anUntitledNoteRemovedBySyncCannotBeConfirmed() {
        val notes = TestNotes(Note("untitled", "", "Заметка без заголовка"))
        val viewModel = mount(notes)
        val fallback = compose.activity.getString(R.string.note_untitled)
        revealAndOpen(fallback)
        compose.onNodeWithText(
            compose.activity.getString(R.string.note_delete_message, fallback)
        ).assertExists()
        val pending = requireNotNull(viewModel.state.value.pendingDeletion)

        compose.runOnIdle { notes.items.value = emptyList() }
        action(R.string.note_delete_title).assertDoesNotExist()
        compose.runOnIdle {
            viewModel.confirmDeletion(pending)
            assertTrue(notes.deletions.isEmpty())
        }
    }

    private fun mount(repository: TestNotes): NotesViewModel {
        val viewModel = NotesViewModel(repository, session.manager)
        compose.setContent {
            HomeScreen(rememberNavController(), viewModel)
        }
        return viewModel
    }

    private fun revealAndOpen(title: String) {
        compose.onNodeWithText(title).performTouchInput { swipeLeft() }
        compose.onNode(hasContentDescription(compose.activity.getString(R.string.cd_delete)) and isEnabled())
            .performClick()
        action(R.string.note_delete_title).assertIsDisplayed()
    }

    private fun action(resource: Int) = compose.onNodeWithText(compose.activity.getString(resource))

    private class TestNotes(vararg notes: Note) : INotesRepository {
        val items = MutableStateFlow(notes.toList())
        val deletions = mutableListOf<String>()

        override fun getAllNotes() = items
        override fun requestSync() = Unit
        override suspend fun syncNotes(expectedUserId: String?) = Result.success(Unit)
        override suspend fun deleteNote(id: String): Result<Unit> {
            deletions.add(id)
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
