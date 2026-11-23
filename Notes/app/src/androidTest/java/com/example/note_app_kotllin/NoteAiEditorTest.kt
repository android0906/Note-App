package com.example.note_app_kotllin

import android.view.WindowManager
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.lifecycle.SavedStateHandle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.note_app_kotllin.core.managers.SessionScope
import com.example.note_app_kotllin.core.exceptions.AiException
import com.example.note_app_kotllin.domain.models.Note
import com.example.note_app_kotllin.domain.models.NoteAiMode
import com.example.note_app_kotllin.domain.models.NoteDocument
import com.example.note_app_kotllin.domain.models.NoteFormatting
import com.example.note_app_kotllin.domain.models.NoteHashtags
import com.example.note_app_kotllin.domain.repositories.IAiRepository
import com.example.note_app_kotllin.domain.repositories.INotesRepository
import com.example.note_app_kotllin.ui.screens.note_detail.NoteDetailScreen
import com.example.note_app_kotllin.ui.screens.note_detail.NoteDetailViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NoteAiEditorTest {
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
    fun continueReplacesAndSavesTheCurrentNoteWithFreshFormatting() {
        val note = Note("existing", "Заголовок", "  Первый абзац\n\nНезаконченная мысль — #Черновик",
            createdAt = 123, formatting = NoteFormatting(paragraphStyles = "h", boldRanges = listOf(2, 8)))
        val storage = TestNotes(note)
        val ai = TestAi()
        val screen = mount(storage, ai)

        action(R.string.note_action_append).performClick()
        action(R.string.note_action_append).assertIsNotEnabled()
        action(R.string.note_action_summarize).assertIsNotEnabled()
        val result = "Первый абзац\n\nГотовый текст #Проект"
        compose.runOnIdle {
            assertEquals(listOf(NoteAiMode.CONTINUE to note.content), ai.requests)
            ai.reply.complete(Result.success(result))
        }
        compose.onNodeWithText(result).assertExists()
        action(R.string.note_ai_proposal_title).assertIsDisplayed()
        compose.runOnIdle { assertEquals(note, storage.saved) }
        action(R.string.note_ai_accept).performClick()
        action(R.string.note_ai_proposal_title).assertDoesNotExist()
        compose.runOnIdle {
            val saved = requireNotNull(storage.saved)
            assertEquals(note.id, saved.id)
            assertEquals(note.title, saved.title)
            assertEquals(note.createdAt, saved.createdAt)
            assertEquals(result, saved.content)
            assertEquals(setOf("проект"), NoteHashtags.keys(saved.content))
            assertNull(saved.formatting)
            assertEquals(0, storage.creates)
            screen.value = NoteDetailViewModel(storage, ai, SavedStateHandle(), session.manager)
        }
        compose.onNodeWithText(result).assertExists()
    }

    @Test
    fun summarizeUsesTheCurrentDraftAndKeepsOneNote() {
        val storage = TestNotes()
        val ai = TestAi()
        mount(storage, ai)
        val draft = "Первое определение.\n\nВторое определение —"
        compose.onAllNodes(hasSetTextAction())[1].performTextReplacement(draft)
        action(R.string.note_action_summarize).performClick()
        val result = "Определения\n\n• Первый пункт\n• Второй пункт"
        compose.runOnIdle {
            assertEquals(listOf(NoteAiMode.SUMMARIZE to draft), ai.requests)
            ai.reply.complete(Result.success(result))
        }
        compose.onNodeWithText(result).assertExists()
        compose.runOnIdle { assertTrue(storage.saved?.content != result) }
        action(R.string.note_ai_accept).performClick()
        compose.runOnIdle {
            assertEquals(result, storage.saved?.content)
            assertEquals(1, storage.creates)
        }
    }

    @Test
    fun rejectionBackAndOutsideTapKeepTheOriginalFormattingAndDoNotSave() {
        val note = Note("existing", "Заголовок", "Исходный текст #Исходный",
            formatting = NoteFormatting(paragraphStyles = "h", boldRanges = listOf(0, 4)))
        val storage = TestNotes(note)
        val ai = TestAi()
        mount(storage, ai)
        val proposal = "Новый текст #Новый"
        ai.reply.complete(Result.success(proposal))

        repeat(3) { dismissal ->
            action(R.string.note_action_append).performClick()
            compose.onNodeWithText(proposal).assertExists()
            when (dismissal) {
                0 -> action(R.string.note_ai_reject).performClick()
                1 -> InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
                else -> tapOutsideDialog()
            }
            action(R.string.note_ai_proposal_title).assertDoesNotExist()
            compose.onNodeWithText(note.content).assertExists()
            compose.runOnIdle {
                assertEquals(note, storage.saved)
                assertEquals(0, storage.updates)
            }
        }
    }

    @Test
    fun aLongProposalSurvivesRecreationAndScrollsIndependentlyOfActions() {
        val note = Note("existing", "Заголовок", "Исходный текст")
        val storage = TestNotes(note)
        val ai = TestAi()
        val restoration = StateRestorationTester(compose)
        mount(storage, ai, restoration)
        val proposal = List(160) { "Абзац ${it + 1}. Длинный ответ с несколькими предложениями." }
            .joinToString("\n\n")
        action(R.string.note_action_summarize).performClick()
        ai.reply.complete(Result.success(proposal))
        compose.onNodeWithText(proposal).assertExists()

        restoration.emulateSavedInstanceStateRestore()
        action(R.string.note_ai_proposal_title).assertIsDisplayed()
        val preview = compose.onNode(hasScrollAction() and hasAnyAncestor(isDialog()))
        preview.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 100_000f) }
        compose.runOnIdle { assertEquals(note, storage.saved) }
        val scroll = preview.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        assertTrue(scroll.maxValue() > 0f)
        assertEquals(scroll.maxValue(), scroll.value(), 1f)
        action(R.string.note_ai_accept).assertIsDisplayed()
        action(R.string.note_ai_reject).assertIsDisplayed()
        action(R.string.note_ai_reject).performClick()
    }

    @Test
    fun aProposalIsRecheckedAtAcceptanceAndCannotBeAppliedTwice() {
        val note = Note("existing", "Заголовок", "Исходный текст",
            formatting = NoteFormatting(paragraphStyles = "h"))
        val storage = TestNotes(note)
        val ai = TestAi()
        val screen = mount(storage, ai)
        val original = NoteDocument(note.content, note.formatting)
        ai.reply.complete(Result.success(note.content))
        action(R.string.note_action_append).performClick()
        action(R.string.note_ai_accept).assertExists()
        compose.runOnIdle {
            val viewModel = screen.value
            val proposal = requireNotNull(viewModel.state.value.aiProposal)
            assertEquals(original, viewModel.acceptAiProposal(proposal, note.title, original))
            assertNull(viewModel.acceptAiProposal(proposal, note.title, original))
        }
        action(R.string.note_action_append).performClick()
        action(R.string.note_ai_accept).assertExists()
        compose.runOnIdle {
            screen.value.scheduleAutoSave(note.title, original)
        }
        action(R.string.note_ai_accept).performClick()
        action(R.string.note_ai_stale).assertExists()
        compose.runOnIdle {
            assertEquals(note, storage.saved)
            assertEquals(0, storage.updates)
        }
    }

    @Test
    fun signingInAgainDiscardsAnOpenProposalForTheSameUser() {
        val note = Note("existing", "Заголовок", "Исходный текст")
        val storage = TestNotes(note)
        val ai = TestAi()
        val screen = mount(storage, ai)
        action(R.string.note_action_append).performClick()
        ai.reply.complete(Result.success("Новый текст"))
        action(R.string.note_ai_accept).assertExists()
        val proposal = requireNotNull(screen.value.state.value.aiProposal)
        session.signIn()
        action(R.string.note_ai_proposal_title).assertDoesNotExist()
        compose.runOnIdle {
            assertNull(screen.value.acceptAiProposal(proposal, note.title, NoteDocument(note.content)))
            assertEquals(note, storage.saved)
        }
    }

    @Test
    fun blankResultsUseTheErrorPathAndAllowRetry() {
        val note = Note("existing", "Заголовок", "Исходный текст")
        val storage = TestNotes(note)
        val ai = TestAi()
        mount(storage, ai)
        ai.reply.complete(Result.success("  \n"))
        action(R.string.note_action_summarize).performClick()
        action(R.string.note_ai_invalid_result).assertExists()
        action(R.string.note_ai_proposal_title).assertDoesNotExist()
        action(R.string.note_action_summarize).assertIsEnabled()
        compose.runOnIdle { assertEquals(note, storage.saved) }
    }

    @Test
    fun aResultForAnOlderVersionCannotOverwriteEdits() {
        val note = Note("existing", "Заголовок", "Исходный текст")
        val storage = TestNotes(note)
        val ai = TestAi()
        mount(storage, ai)
        action(R.string.note_action_append).performClick()
        compose.onAllNodes(hasSetTextAction())[1].performTextReplacement("Ручное изменение")
        compose.runOnIdle { ai.reply.complete(Result.success("Устаревший ответ")) }

        compose.onNodeWithText("Заметка изменилась во время обработки. Запустите ИИ ещё раз").assertExists()
        compose.onNodeWithText("Ручное изменение").assertExists()
        compose.onNodeWithText("Устаревший ответ").assertDoesNotExist()
    }

    @Test
    fun aNetworkErrorKeepsTheOriginalAndReenablesTheActions() {
        val note = Note("existing", "Заголовок", "Исходный текст")
        val storage = TestNotes(note)
        val ai = TestAi()
        mount(storage, ai)

        action(R.string.note_action_summarize).performClick()
        compose.runOnIdle {
            ai.reply.complete(Result.failure(AiException.ServerError("Нет подключения к интернету")))
        }
        compose.onNodeWithText("Нет подключения к интернету").assertExists()
        compose.onNodeWithText(note.content).assertExists()
        action(R.string.note_action_append).assertIsEnabled()
        action(R.string.note_action_summarize).assertIsEnabled()
        compose.runOnIdle { assertEquals(note, storage.saved) }
    }

    @Test
    fun leavingTheEditorCancelsProcessing() {
        val note = Note("existing", "Заголовок", "Исходный текст")
        val storage = TestNotes(note)
        val ai = TestAi()
        mount(storage, ai)

        action(R.string.note_action_append).performClick()
        compose.onNodeWithText("‹").performClick()
        compose.onNodeWithText("Список заметок").assertExists()
        compose.runOnIdle {
            assertEquals(1, ai.cancellations)
            ai.reply.complete(Result.success("Запоздалый результат"))
            assertEquals(note, storage.saved)
        }
    }

    private fun action(labelId: Int) = compose.onNodeWithText(compose.activity.getString(labelId))

    @Suppress("DEPRECATION")
    private fun mount(
        storage: TestNotes,
        ai: TestAi,
        restoration: StateRestorationTester? = null
    ): MutableState<NoteDetailViewModel> {
        compose.runOnUiThread {
            compose.activity.enableEdgeToEdge()
            compose.activity.window.setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
            )
        }
        val routeId = storage.saved?.id
        val screen = mutableStateOf(NoteDetailViewModel(storage, ai, SavedStateHandle(), session.manager))
        val content: @androidx.compose.runtime.Composable () -> Unit = {
            val nav = rememberNavController()
            NavHost(nav, startDestination = "notes") {
                composable("notes") {
                    Button(onClick = { nav.navigate("editor") }) { Text("Список заметок") }
                }
                composable("editor") {
                    val viewModel = screen.value
                    key(viewModel) {
                        NoteDetailScreen(routeId, nav, viewModel)
                    }
                }
            }
        }
        if (restoration == null) compose.setContent(content) else restoration.setContent(content)
        compose.onNodeWithText("Список заметок").performClick()
        val label = compose.activity.getString(R.string.note_action_append)
        compose.waitUntil(5_000) { compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
        return screen
    }

    private class TestAi : IAiRepository {
        override suspend fun getNoteAiModels() = error("The model list is not used by the editor")

        val requests = mutableListOf<Pair<NoteAiMode, String>>()
        val reply = CompletableDeferred<Result<String>>()
        var cancellations = 0

        override suspend fun processNote(scope: SessionScope, text: String, mode: NoteAiMode): Result<String> {
            requests.add(mode to text)
            return try {
                reply.await()
            } catch (e: CancellationException) {
                cancellations++
                throw e
            }
        }

    }

    private class TestNotes(var saved: Note? = null) : INotesRepository {
        var creates = 0
        var updates = 0

        override suspend fun getNoteById(id: String): Result<Note> =
            Result.success(requireNotNull(saved).also { check(it.id == id) })

        override suspend fun createNote(title: String, content: String, formatting: NoteFormatting?): Result<Note> {
            creates++
            check(saved == null)
            return Result.success(Note("draft", title, content, formatting = formatting).also { saved = it })
        }

        override suspend fun updateNote(
            id: String, title: String, content: String, formatting: NoteFormatting?
        ): Result<Note> {
            updates++
            val note = getNoteById(id).getOrThrow()
            return Result.success(note.copy(title = title, content = content, formatting = formatting).also { saved = it })
        }

        override fun getAllNotes() = flowOf(listOfNotNull(saved))
        override fun requestSync() = Unit
        override suspend fun syncNotes(expectedUserId: String?) = Result.success(Unit)
        override suspend fun deleteNote(id: String): Result<Unit> = error("Unexpected deletion")
    }
}

internal fun tapOutsideDialog(y: Int = 100) {
    val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
    val command = automation.executeShellCommand("input tap 8 $y")
    android.os.ParcelFileDescriptor.AutoCloseInputStream(command).use { it.readBytes() }
}
