package com.example.note_app_kotllin

import android.net.Uri
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.note_app_kotllin.core.managers.SessionScope
import com.example.note_app_kotllin.core.exceptions.UserException
import com.example.note_app_kotllin.core.theme.NoteappkotllinTheme
import com.example.note_app_kotllin.domain.models.NoteAiMode
import com.example.note_app_kotllin.domain.models.NoteAiModels
import com.example.note_app_kotllin.domain.models.User
import com.example.note_app_kotllin.domain.models.UserAvatar
import com.example.note_app_kotllin.domain.repositories.IAiRepository
import com.example.note_app_kotllin.domain.repositories.IAuthRepository
import com.example.note_app_kotllin.domain.repositories.IUserRepository
import com.example.note_app_kotllin.ui.screens.profile.ProfileRoute
import com.example.note_app_kotllin.ui.screens.settings.SettingsViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProfileSheetsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun cleanAndRestoredDraftsCloseAndEachDirtyDismissalAsks() {
        val users = TestUsers()
        mount(users)

        openEditor()
        nameField().assertTextContains(original.name)
        emailField().assertTextContains(original.email)
        tapScrim()
        nameField().assertDoesNotExist()
        confirmation().assertDoesNotExist()

        openEditor()
        nameField().performTextReplacement("Другое имя")
        nameField().performTextReplacement(original.name)
        dismissWithBack()
        nameField().assertDoesNotExist()
        confirmation().assertDoesNotExist()

        openEditor()
        nameField().performTextReplacement("Новое имя")
        tapScrim()
        confirmation().assertExists()
        pressSystemBack()
        confirmation().assertDoesNotExist()
        nameField().assertTextContains("Новое имя")
        swipeSheetDown(title(R.string.profile_edit))
        confirmation().assertExists()
        pressSystemBack()
        confirmation().assertDoesNotExist()
        pressSystemBack()
        confirmation().assertExists()
        button(R.string.profile_confirm_no).performClick()
        nameField().assertDoesNotExist()
        compose.onNodeWithText(original.name).assertExists()
        compose.runOnIdle { assertEquals(emptyList<Pair<String?, String?>>(), users.updates) }
    }

    @Test
    fun validationConflictAndRetryKeepTheDraftUntilTheServerConfirms() {
        val users = TestUsers()
        mount(users)
        openEditor()
        nameField().performTextReplacement("  ")
        emailField().performTextReplacement("bad-email")
        tapScrim()
        button(R.string.profile_confirm_yes).performClick()
        button(R.string.error_empty_username).assertExists()
        button(R.string.error_invalid_email).assertExists()
        compose.runOnIdle { assertEquals(0, users.updates.size) }

        nameField().performTextReplacement("  Анна-Мария  ")
        emailField().performTextReplacement("new@example.test")
        tapScrim()
        button(R.string.profile_confirm_yes).performClick()
        button(R.string.profile_saving).assertExists()
        compose.onNode(hasText(text(R.string.profile_name)) and hasAnyAncestor(isDialog()))
            .assertIsNotEnabled()
        dismissWithBack()
        tapScrim()
        button(R.string.profile_saving).assertExists()
        confirmation().assertDoesNotExist()

        compose.runOnIdle {
            assertEquals(listOf("Анна-Мария" to "new@example.test"), users.updates)
            users.response.complete(Result.failure(UserException.EmailAlreadyRegistered()))
        }
        button(R.string.error_email_exists).assertExists()
        nameField().assertTextContains("  Анна-Мария  ")
        emailField().assertTextContains("new@example.test")

        emailField().performTextReplacement("free@example.test")
        compose.runOnIdle { users.response = CompletableDeferred() }
        tapScrim()
        button(R.string.profile_confirm_yes).performClick()
        compose.runOnIdle { users.response.complete(Result.success(Unit)) }
        nameField().assertDoesNotExist()
        compose.onNodeWithText("Анна-Мария").assertExists()
        compose.onNodeWithText("free@example.test").assertExists()
        openEditor()
        nameField().assertTextContains("Анна-Мария")
        emailField().assertTextContains("free@example.test")
    }

    @Test
    fun modelSheetShowsOnlyTheSelectedServerModelAndTapsDoNotReloadIt() {
        val ai = TestAi()
        mount(TestUsers(), ai)

        repeat(3) { opening ->
            compose.onNodeWithText("ИИ-ассистент").performClick()
            val sheetTitle = title(R.string.profile_models_title)
            sheetTitle.assertExists()
            compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected) and hasAnyAncestor(isDialog()))
                .assertCountEquals(1)
            val model = compose.onNodeWithText(ai.model)
            model.assertIsSelected()
            model.performTouchInput { click() }
            model.assertIsSelected()
            compose.runOnIdle { assertEquals(opening + 1, ai.requests) }

            when (opening) {
                0 -> tapScrim()
                1 -> swipeSheetDown(sheetTitle)
                else -> dismissWithBack()
            }
            sheetTitle.assertDoesNotExist()
            confirmation().assertDoesNotExist()
        }
    }

    @Test
    fun styleRowFollowsAiAssistantAndIsClickable() {
        var opened = false
        mount(TestUsers(), onStyleClick = { opened = true })
        val ai = compose.onNodeWithText("ИИ-ассистент")
        val style = button(R.string.user_style_title)
        assertTrue(style.fetchSemanticsNode().boundsInRoot.top > ai.fetchSemanticsNode().boundsInRoot.top)
        style.performClick()
        compose.runOnIdle { assertTrue(opened) }
    }

    private fun mount(users: TestUsers, ai: TestAi = TestAi(), onStyleClick: () -> Unit = {}) {
        val auth = object : IAuthRepository {
            override suspend fun register(userName: String, email: String, password: String) = error("Unexpected registration")
            override suspend fun login(email: String, password: String) = error("Unexpected login")
            override suspend fun logout() = error("Unexpected logout")
        }
        val viewModel = SettingsViewModel(auth, users, ai)
        compose.setContent {
            NoteappkotllinTheme(darkTheme = false) {
                ProfileRoute(
                    onBackClick = { error("The profile route should stay open") },
                    onUserStyleClick = onStyleClick,
                    viewModel = viewModel
                )
            }
        }
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(original.name).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun openEditor() = button(R.string.profile_edit).performClick()
    private fun nameField() = compose.onNode(hasSetTextAction() and hasText(text(R.string.profile_name)))
    private fun emailField() = compose.onNode(hasSetTextAction() and hasText(text(R.string.profile_email)))
    private fun confirmation() = button(R.string.profile_confirm_title)
    private fun button(resource: Int) = compose.onNodeWithText(text(resource))
    private fun title(resource: Int) = compose.onNode(hasText(text(resource)) and hasAnyAncestor(isDialog()))
    private fun text(resource: Int) = compose.activity.getString(resource)

    private fun tapScrim() {
        closeSoftKeyboard()
        compose.onNode(isDialog()).performTouchInput { click(Offset(centerX, height * 0.15f)) }
    }

    private fun dismissWithBack() {
        closeSoftKeyboard()
        pressBack()
    }

    private fun pressSystemBack() {
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        compose.waitForIdle()
    }

    private fun swipeSheetDown(title: SemanticsNodeInteraction) {
        title.performTouchInput { swipe(center, center + Offset(0f, 160f), durationMillis = 100) }
    }

    private class TestUsers : IUserRepository {
        private val user = MutableStateFlow(original)
        val updates = mutableListOf<Pair<String?, String?>>()
        var response = CompletableDeferred<Result<Unit>>()

        override fun observeUser() = user
        override suspend fun syncUser() = Result.success(Unit)
        override suspend fun getAvatar(): UserAvatar? = null
        override suspend fun uploadAvatar(source: Uri): Result<UserAvatar> = error("Unexpected avatar upload")

        override suspend fun updateUser(name: String?, email: String?): Result<Unit> {
            updates.add(name to email)
            return response.await().onSuccess {
                user.value = user.value.copy(name = name ?: user.value.name, email = email ?: user.value.email)
            }
        }
    }

    private class TestAi : IAiRepository {
        val model = "gemma-4-26b-a4b-it"
        var requests = 0

        override suspend fun getNoteAiModels(): Result<NoteAiModels> {
            requests++
            return Result.success(NoteAiModels(listOf(model), model))
        }

        override suspend fun processNote(scope: SessionScope, text: String, mode: NoteAiMode): Result<String> = error("Unexpected generation")
    }

    private companion object {
        val original = User("test-user", "Тестовый пользователь", "test@example.test", 1)
    }
}
