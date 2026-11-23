package com.example.note_app_kotllin

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.util.Base64
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.note_app_kotllin.core.interceptors.AuthInterceptor
import com.example.note_app_kotllin.core.interceptors.TokenAuthenticator
import com.example.note_app_kotllin.core.managers.CacheManager
import com.example.note_app_kotllin.core.managers.EncryptedCacheManager
import com.example.note_app_kotllin.core.managers.SessionManager
import com.example.note_app_kotllin.core.managers.SessionScope
import com.example.note_app_kotllin.core.managers.SessionTokens
import com.example.note_app_kotllin.core.util.UiText
import com.example.note_app_kotllin.data.datasoruces.local.NoteLocalDataSource
import com.example.note_app_kotllin.data.datasoruces.local.UserLocalDataSource
import com.example.note_app_kotllin.data.datasoruces.local.room.AppDatabase
import com.example.note_app_kotllin.data.datasoruces.local.room.entities.NoteEntity
import com.example.note_app_kotllin.data.datasoruces.local.room.entities.UserEntity
import com.example.note_app_kotllin.data.datasoruces.remote.datasources.AuthRemoteDataSource
import com.example.note_app_kotllin.data.datasoruces.remote.datasources.NoteRemoteDataSource
import com.example.note_app_kotllin.data.datasoruces.remote.services.AuthApiService
import com.example.note_app_kotllin.data.datasoruces.remote.services.NoteApiService
import com.example.note_app_kotllin.data.models.dto.NoteDto
import com.example.note_app_kotllin.data.models.request.LoginRequest
import com.example.note_app_kotllin.data.models.request.LogoutRequest
import com.example.note_app_kotllin.data.models.request.NoteDeleteRequest
import com.example.note_app_kotllin.data.models.request.NoteRequest
import com.example.note_app_kotllin.data.models.request.RefreshRequest
import com.example.note_app_kotllin.data.models.request.RegisterRequest
import com.example.note_app_kotllin.data.models.response.NoteResponse
import com.example.note_app_kotllin.data.models.response.NoteSyncResponse
import com.example.note_app_kotllin.data.models.response.RefreshResponse
import com.example.note_app_kotllin.data.repostories.AuthRepository
import com.example.note_app_kotllin.data.repostories.NotesRepository
import com.example.note_app_kotllin.data.sync.NoteSyncScheduler
import com.example.note_app_kotllin.domain.models.NoteFormatting
import com.example.note_app_kotllin.data.datasoruces.remote.services.UserApiService
import com.example.note_app_kotllin.data.models.dto.ManualStyleRequest
import com.example.note_app_kotllin.data.models.dto.UserStyleDto
import com.example.note_app_kotllin.data.models.dto.UserStyleResponse
import com.example.note_app_kotllin.data.models.request.UpdateUserRequest
import com.example.note_app_kotllin.data.repostories.UserStyleRepository
import okhttp3.RequestBody
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.HttpException
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
class SessionAndSyncTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val owner = UUID.randomUUID().toString()
    private val other = UUID.randomUUID().toString()
    private lateinit var database: AppDatabase
    private lateinit var local: NoteLocalDataSource
    private lateinit var users: UserLocalDataSource
    private lateinit var secure: EncryptedCacheManager
    private lateinit var cache: CacheManager
    private lateinit var auth: TestAuthApi
    private lateinit var sessions: SessionManager
    private val request = Request.Builder().url("https://example.test/api/notes").build()

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        local = NoteLocalDataSource(database.noteDao(), database)
        users = UserLocalDataSource(database.userDao(), database)
        secure = EncryptedCacheManager(object : ContextWrapper(context) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
                context.getSharedPreferences("notes_test_${owner}_$name", mode)
        })
        val directory = File(context.cacheDir, "notes-test-${UUID.randomUUID()}").apply { mkdirs() }
        cache = CacheManager(object : ContextWrapper(context) {
            override fun getApplicationContext(): Context = this
            override fun getFilesDir(): File = directory
        })
        auth = TestAuthApi()
        sessions = newSessionManager()
    }

    @After
    fun tearDown() {
        if (::secure.isInitialized) secure.writeSessionTokens(null)
        if (::database.isInitialized) database.close()
    }

    @Test
    fun confirmedProfileSurvivesRestoreAndCannotBeWrittenByAnOldSignIn() = runBlocking {
        val access = token(owner, System.currentTimeMillis() / 1000 + 1800)
        sessions.activate(profile(owner), SessionTokens(access, "profile-refresh"))
        val scope = requireNotNull(sessions.session.value).scope
        val updated = profile(owner).copy(name = "Новое имя", email = "updated@example.test")
        assertTrue(sessions.updateProfile(scope, updated))
        assertEquals(updated, users.getUser())
        assertEquals(access, requireNotNull(newSessionManager().restore()).tokens.accessToken)

        sessions.activate(profile(owner), SessionTokens(access, "new-sign-in-refresh"))
        assertFalse(sessions.updateProfile(scope, updated))
        assertEquals(profile(owner), users.getUser())
    }

    @Test
    fun expiredSessionSurvivesOfflineAndConcurrent401sRotateOnlyOnce() = runBlocking<Unit> {
        val expired = token(owner, 1)
        sessions.activate(profile(owner), SessionTokens(expired, "old-refresh"))
        auth.refreshAction = { throw IOException("offline") }

        val restarted = newSessionManager()
        assertEquals(owner, restarted.restore()?.scope?.userId)
        assertEquals("old-refresh", secure.readSessionTokens()?.refreshToken)
        assertEquals(owner, users.getUser()?.id)

        val scope = requireNotNull(restarted.session.value).scope
        val next = token(owner, System.currentTimeMillis() / 1000 + 1800)
        val refreshes = AtomicInteger()
        auth.refreshAction = {
            assertEquals("old-refresh", it.refreshToken)
            refreshes.incrementAndGet()
            RefreshResponse(true, RefreshResponse.TokensDto(next, "rotated-refresh"))
        }
        val authenticator = TokenAuthenticator(restarted)
        val rejected = unauthorized(scope, expired)
        val retries = List(4) {
            async(Dispatchers.Default) { authenticator.authenticate(null, rejected) }
        }.awaitAll()
        assertEquals(1, refreshes.get())
        assertTrue(retries.all { it?.header("Authorization") == "Bearer $next" })
        assertEquals("rotated-refresh", secure.readSessionTokens()?.refreshToken)

        auth.refreshAction = { throw HttpException(retrofit2.Response.error<Any>(401, "{}".toResponseBody())) }
        assertNull(authenticator.authenticate(null, unauthorized(scope, next)))
        assertNull(secure.readSessionTokens())
        assertNull(users.getUser())
        assertNull(newSessionManager().restore())
    }

    @Test
    fun logoutRevocationFinishesWhenProfileIsDisposed() = runBlocking<Unit> {
        val refreshToken = "sample-refresh-token"
        sessions.activate(profile(owner), SessionTokens(token(owner), refreshToken))
        local.insertNote(note(owner, "kept", 1000))
        val requestStarted = CompletableDeferred<Unit>()
        val serverResponds = CompletableDeferred<Unit>()
        val revoked = CompletableDeferred<String>()
        auth.logoutAction = { request ->
            requestStarted.complete(Unit)
            serverResponds.await()
            revoked.complete(request.refreshToken)
        }
        val logout = launch { AuthRepository(AuthRemoteDataSource(auth), sessions).logout() }
        try {
            withTimeout(5_000) { requestStarted.await() }
            assertNull(sessions.session.value)
            assertNull(secure.readSessionTokens())
            logout.cancel()
            assertNotNull(local.getNoteById("kept", owner))
        } finally {
            serverResponds.complete(Unit)
        }
        assertEquals(refreshToken, withTimeout(5_000) { revoked.await() })
    }

    @Test
    fun editDuringUploadStaysDirtyAndFailedPullDoesNotAdvanceCursor() = runBlocking<Unit> {
        withTimeout(10_000) {
            sessions.activate(profile(owner), SessionTokens(token(owner), "refresh"))
            val original = note(owner, "n", 1000)
            local.insertNote(original)
            val started = CompletableDeferred<Unit>()
            val edited = CompletableDeferred<Unit>()
            val api = TestNoteApi()
            api.create = { body ->
                started.complete(Unit)
                edited.await()
                NoteResponse(true, dto(body, 1))
            }
            api.pull = { throw IOException("offline after upload") }
            val repository = repository(api)
            val sync = async { repository.syncNotes(owner) }
            started.await()
            val update = repository.updateNote("n", "edit during upload", "").getOrThrow()
            assertTrue(update.updatedAt > original.updatedAt)
            edited.complete(Unit)
            assertTrue(sync.await().isFailure)
            assertEquals("", cache.getString("notes_sync_cursor_$owner").first())
            val pending = requireNotNull(local.getNoteById("n", owner))
            assertFalse(pending.isSynced)
            assertEquals(update.title, pending.title)

            api.create = { body ->
                assertEquals(update.updatedAt, body.clientUpdatedAt)
                NoteResponse(true, dto(body, 2))
            }
            api.pull = { since ->
                assertNull(since)
                NoteSyncResponse(
                    true,
                    NoteSyncResponse.NoteSyncData(listOf(dto(NoteRequest("outdated", "", "n", 1000), 1)), CURSOR)
                )
            }
            repository.syncNotes(owner).getOrThrow()
            assertTrue(requireNotNull(local.getNoteById("n", owner)).isSynced)
            assertEquals(update.title, local.getNoteById("n", owner)?.title)
            assertEquals(CURSOR, cache.getString("notes_sync_cursor_$owner").first())
        }
    }

    @Test
    fun localDeletionHidesTheNoteAndSyncsOneTombstone() = runBlocking<Unit> {
        sessions.activate(profile(owner), SessionTokens(token(owner), "refresh"))
        val original = note(owner, "delete-me", 1000).copy(isSynced = true, serverRevision = 1)
        local.insertNote(original)

        val deletes = mutableListOf<String>()
        val api = TestNoteApi().apply {
            delete = { id, body ->
                deletes.add(id)
                NoteResponse(true, dto(NoteRequest(original.title, original.content, id, body.clientUpdatedAt), 2)
                    .copy(deletedAt = CURSOR))
            }
            pull = { NoteSyncResponse(true, NoteSyncResponse.NoteSyncData(emptyList(), CURSOR)) }
        }
        val repository = repository(api)
        repository.deleteNote(original.id).getOrThrow()
        val pending = requireNotNull(local.getNoteById(original.id, owner))
        assertTrue(pending.isDeleted)
        assertFalse(pending.isSynced)
        assertTrue(repository.getAllNotes().first().isEmpty())

        repository.syncNotes(owner).getOrThrow()
        repository.deleteNote(original.id).getOrThrow()
        repository.syncNotes(owner).getOrThrow()
        val synced = requireNotNull(local.getNoteById(original.id, owner))
        assertTrue(synced.isDeleted)
        assertTrue(synced.isSynced)
        assertEquals(pending.updatedAt, synced.updatedAt)
        assertEquals(listOf(original.id), deletes)
    }

    @Test
    fun noteTextPreservesCyrillicThroughRoomAndSync() = runBlocking<Unit> {
        sessions.activate(profile(owner), SessionTokens(token(owner), "refresh"))
        val alphabet = "АБВГДЕЁЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯ\n" +
            "абвгдеёжзийклмнопрстуфхцчшщъыьэюя"
        val savedNote = NoteRequest("Ранее сохранённая заметка", alphabet, "russian-note", 1000)
        val api = TestNoteApi().apply {
            pull = { since ->
                val items = if (since == null) listOf(dto(savedNote, 1)) else emptyList()
                NoteSyncResponse(true, NoteSyncResponse.NoteSyncData(items, CURSOR))
            }
        }
        val repository = repository(api)

        repository.syncNotes(owner).getOrThrow()
        val existing = repository.getNoteById(requireNotNull(savedNote.id)).getOrThrow()
        assertEquals(savedNote.title, existing.title)
        assertEquals(alphabet, existing.content)

        val mixedTitle = "Заметка Smart Notes с Ё и ё"
        val mixedContent = "Сегодня я изучал Mobile Development.\n$alphabet"
        val created = repository.createNote(mixedTitle, mixedContent).getOrThrow()
        api.create = { request ->
            assertEquals(mixedTitle, request.title)
            assertEquals(mixedContent, request.content)
            NoteResponse(true, dto(request, 2))
        }
        repository.syncNotes(owner).getOrThrow()
        val reopened = repository.getNoteById(created.id).getOrThrow()
        assertEquals(mixedTitle, reopened.title)
        assertEquals(mixedContent, reopened.content)
        assertTrue(reopened.isSynced)

        val updatedContent = "$alphabet\nДобавлено: ещё один абзац."
        repository.updateNote(existing.id, existing.title, updatedContent).getOrThrow()
        assertEquals(updatedContent, repository.getNoteById(existing.id).getOrThrow().content)
    }

    @Test
    fun textAndFormattingStayTogetherThroughSyncIncludingAnOlderServer() = runBlocking<Unit> {
        sessions.activate(profile(owner), SessionTokens(token(owner), "refresh"))
        val formatting = NoteFormatting(paragraphStyles = "hn", boldRanges = listOf(0, 2))
        val body = "Ёж и Notes\nПункт"
        val api = TestNoteApi().apply {
            pull = {
                val imported = NoteRequest("Imported", body, "imported", 1, formatting)
                NoteSyncResponse(true, NoteSyncResponse.NoteSyncData(
                    listOf(dto(imported, 1).copy(formatting = formatting)), CURSOR
                ))
            }
            create = { request ->
                assertEquals(formatting, request.formatting)
                // Simulate a server deployed before formatting was added to the note API.
                NoteResponse(true, dto(request, 1))
            }
        }
        val repository = repository(api)
        val created = repository.createNote("Заголовок", body, formatting).getOrThrow()
        repository.syncNotes(owner).getOrThrow()

        val reopened = repository.getNoteById(created.id).getOrThrow()
        assertEquals(body, reopened.content)
        assertEquals(formatting, reopened.formatting)
        assertEquals(formatting, repository.getNoteById("imported").getOrThrow().formatting)

        repository.updateNote(created.id, reopened.title, body, formatting = null).getOrThrow()
        assertNull(repository.getNoteById(created.id).getOrThrow().formatting)
    }

    @Test
    fun switchingAccountsDiscardsOldRequestsAndScopesRoomAndCursor() = runBlocking<Unit> {
        withTimeout(10_000) {
            val oldToken = token(owner)
            sessions.activate(profile(owner), SessionTokens(oldToken, "refresh"))
            val oldScope = requireNotNull(sessions.session.value).scope
            local.insertNote(note(owner, "same-id", 1000))
            local.insertNote(note(owner, "old-only", 1001))
            cache.setString("notes_sync_cursor_$owner", CURSOR)
            val entered = CompletableDeferred<Unit>()
            val finish = CompletableDeferred<Unit>()
            val api = TestNoteApi().apply {
                create = { body ->
                    entered.complete(Unit)
                    finish.await()
                    NoteResponse(true, dto(body, 1))
                }
            }
            val repository = repository(api)
            val oldWork = async { repository.syncNotes(owner) }
            entered.await()

            sessions.activate(profile(other), SessionTokens(token(other), "other-refresh"))
            finish.complete(Unit)
            assertTrue(oldWork.await().isFailure)
            assertFalse(requireNotNull(local.getNoteById("same-id", owner)).isSynced)
            val client = OkHttpClient.Builder()
                .addInterceptor(AuthInterceptor(sessions))
                .addInterceptor { error("Stale request reached the network") }
                .build()
            val oldRequest = request.newBuilder().tag(SessionScope::class.java, oldScope).build()
            assertThrows(IOException::class.java) { client.newCall(oldRequest).execute() }
            assertNull(TokenAuthenticator(sessions).authenticate(null, unauthorized(oldScope, oldToken)))

            api.pull = { since ->
                assertNull(since)
                val sameId = dto(NoteRequest("other user", "", "same-id", 3000), 1)
                NoteSyncResponse(true, NoteSyncResponse.NoteSyncData(listOf(sameId), NEXT_CURSOR))
            }
            repository.syncNotes(other).getOrThrow()
            assertEquals(listOf("other user"), repository.getAllNotes().first().map { it.title })
            assertNotNull(local.getNoteById("old-only", owner))
            assertEquals("local", local.getNoteById("same-id", owner)?.title)
            assertEquals(CURSOR, cache.getString("notes_sync_cursor_$owner").first())
            assertEquals(NEXT_CURSOR, cache.getString("notes_sync_cursor_$other").first())
        }
    }

    @Test
    fun passwordErrorDisplaysLiteralPercent() {
        val ru = android.content.res.Configuration(context.resources.configuration)
        ru.setLocale(java.util.Locale.forLanguageTag("ru"))
        val text = UiText.StringResource(R.string.error_invalid_password)
            .asString(context.createConfigurationContext(ru))
        assertTrue(text.contains("%"))
    }

    @Test
    fun styleSyncKeepsOfflineEditsGuardsAiUpdatesAndSeparatesAccounts() = runBlocking {
        sessions.activate(profile(owner), SessionTokens(token(owner), "owner-refresh"))
        val scope = requireNotNull(sessions.session.value).scope
        val dao = database.userStyleDao()
        val remote = TestStyleApi()
        val repository = UserStyleRepository(dao, remote, sessions, NoteSyncScheduler(context))

        assertNull(repository.observe(scope).first())
        assertTrue(repository.saveManual(scope, "# Ручной\n\nКороткие абзацы"))
        val local = requireNotNull(repository.observe(scope).first())
        assertNotNull(local.pendingEditId)
        assertEquals(local.manualText, repository.manualDraftForAi(scope))
        repository.cacheAiUpdate(scope, UserStyleDto("", "Устаревший результат ИИ", 3))
        assertEquals(local, dao.get(owner))

        remote.online = true
        remote.server = UserStyleDto("", "Изменение с другого устройства", 3)
        assertTrue(repository.sync(scope))
        assertEquals(local.manualText, remote.server.manualText)
        assertEquals(4L, dao.get(owner)?.revision)
        assertNull(dao.get(owner)?.pendingEditId)
        repository.cacheAiUpdate(scope, UserStyleDto(local.manualText, "• Примеры", 5))
        repository.cacheAiUpdate(scope, UserStyleDto(local.manualText, "", 4))
        assertEquals(local.manualText + "\n\n• Примеры", dao.get(owner)?.text)

        assertTrue(repository.saveManual(scope, " \n "))
        assertEquals("", dao.get(owner)?.text)
        sessions.activate(profile(other), SessionTokens(token(other), "other-refresh"))
        val otherScope = requireNotNull(sessions.session.value).scope
        assertNull(repository.observe(otherScope).first())
        assertFalse(repository.saveManual(scope, "Старая сессия"))
        repository.cacheAiUpdate(scope, UserStyleDto("Старая сессия", "", 6))
        assertEquals("", dao.get(owner)?.text)
        assertNull(dao.get(other))
        assertTrue(this@SessionAndSyncTest.local.getAllNotes(owner).first().isEmpty())
    }

    @Test
    fun migrationsKeepLegacyNotesAndExistingTombstones() {
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context).callback(
                object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        db.execSQL(
                            "CREATE TABLE Notes (id TEXT PRIMARY KEY NOT NULL, title TEXT NOT NULL, " +
                                "content TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, " +
                                "isSynced INTEGER NOT NULL, isDeleted INTEGER NOT NULL)"
                        )
                    }

                    override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, old: Int, new: Int) = Unit
                }
            ).build()
        )
        try {
            val db = helper.writableDatabase
            db.execSQL("INSERT INTO Notes VALUES ('same-id', 'legacy', 'Ёж и Notes', 1, 2, 0, 0)")
            AppDatabase.MIGRATION_1_2.migrate(db)
            db.execSQL(
                "INSERT INTO Notes VALUES ('deleted', 'owner', 'content', 1, 3, 1, 1, ?, 4)",
                arrayOf(owner)
            )
            AppDatabase.MIGRATION_2_3.migrate(db)
            db.execSQL(
                "INSERT INTO Notes VALUES ('same-id', ?, 'remote', 'content', 1, 3, 1, 0, 1)",
                arrayOf(owner)
            )
            AppDatabase.MIGRATION_3_4.migrate(db)
            AppDatabase.MIGRATION_4_5.migrate(db)
            db.query("SELECT COUNT(*) FROM UserStyles").use {
                assertTrue(it.moveToFirst())
                assertEquals(0, it.getInt(0))
            }
            db.query("SELECT userId, title, isDeleted, serverRevision, content, formatting FROM Notes ORDER BY updatedAt, isDeleted").use {
                assertTrue(it.moveToNext())
                assertEquals("", it.getString(0))
                assertEquals("legacy", it.getString(1))
                assertEquals("Ёж и Notes", it.getString(4))
                assertTrue(it.isNull(5))
                assertTrue(it.moveToNext())
                assertEquals("remote", it.getString(1))
                assertTrue(it.moveToNext())
                assertEquals(owner, it.getString(0))
                assertEquals(1, it.getInt(2))
                assertEquals(4, it.getInt(3))
            }
        } finally {
            helper.close()
        }
    }

    private fun newSessionManager() = SessionManager(secure, users, AuthRemoteDataSource(auth))

    private fun repository(api: NoteApiService) = NotesRepository(
        local, NoteRemoteDataSource(api), sessions, cache, NoteSyncScheduler(instrumentation.targetContext)
    )

    private fun unauthorized(scope: SessionScope, access: String): Response = Response.Builder()
        .request(request.newBuilder().tag(SessionScope::class.java, scope).header("Authorization", "Bearer $access").build())
        .protocol(Protocol.HTTP_1_1)
        .code(401)
        .message("Expired")
        .build()

    private fun token(userId: String, expiry: Long = System.currentTimeMillis() / 1000 + 3600): String {
        val payload = """{"sub":"$userId","exp":$expiry}""".encodeToByteArray()
        return "test.${Base64.encodeToString(payload, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)}.test"
    }

    private fun profile(id: String) = UserEntity(id = id, name = "Test", email = "test@example.test", createdAt = 1)
    private fun note(userId: String, id: String, time: Long) = NoteEntity(
        id = id, userId = userId, title = "local", content = "", createdAt = 100, updatedAt = time, isSynced = false
    )

    private fun dto(request: NoteRequest, revision: Long) = NoteDto(
        id = requireNotNull(request.id), title = request.title, content = request.content,
        createdAt = CURSOR, updatedAt = CURSOR, clientUpdatedAt = request.clientUpdatedAt, revision = revision
    )

    private class TestStyleApi : UserApiService {
        var online = false
        var server = UserStyleDto("", "", 0)
        override suspend fun getUserStyle(scope: SessionScope): UserStyleResponse {
            if (!online) throw IOException("offline")
            return UserStyleResponse(true, server)
        }
        override suspend fun putUserStyle(scope: SessionScope, request: ManualStyleRequest): UserStyleResponse {
            if (!online) throw IOException("offline")
            if (request.baseRevision != server.revision) {
                throw HttpException(retrofit2.Response.error<Any>(409, "".toResponseBody()))
            }
            server = UserStyleDto(request.text, "", server.revision + 1)
            return UserStyleResponse(true, server)
        }
        override suspend fun getUser(scope: SessionScope) = error("Unexpected get user")
        override suspend fun getAvatar(scope: SessionScope) = error("Unexpected get avatar")
        override suspend fun putAvatar(scope: SessionScope, image: RequestBody) = error("Unexpected put avatar")
        override suspend fun updateUser(scope: SessionScope, request: UpdateUserRequest) = error("Unexpected update user")
    }

    private class TestAuthApi : AuthApiService {
        var logoutAction: suspend (LogoutRequest) -> Unit = { error("Unexpected logout") }
        var refreshAction: suspend (RefreshRequest) -> RefreshResponse = { error("Unexpected refresh") }
        override suspend fun refresh(refreshRequest: RefreshRequest) = refreshAction(refreshRequest)
        override suspend fun register(registerRequest: RegisterRequest) = error("Unexpected register")
        override suspend fun login(loginRequest: LoginRequest) = error("Unexpected login")
        override suspend fun logout(logoutRequest: LogoutRequest) = logoutAction(logoutRequest)
    }

    private class TestNoteApi : NoteApiService {
        var create: suspend (NoteRequest) -> NoteResponse = { error("Unexpected create") }
        var delete: suspend (String, NoteDeleteRequest) -> NoteResponse = { _, _ -> error("Unexpected delete") }
        var pull: suspend (String?) -> NoteSyncResponse = { error("Unexpected pull") }
        override suspend fun getSyncChanges(scope: SessionScope, since: String?) = pull(since)
        override suspend fun createNote(scope: SessionScope, noteRequest: NoteRequest) = create(noteRequest)
        override suspend fun updateNote(scope: SessionScope, id: String, noteRequest: NoteRequest) = error("Unexpected update")
        override suspend fun deleteNoteById(scope: SessionScope, id: String, request: NoteDeleteRequest) = delete(id, request)
    }

    companion object {
        private const val CURSOR = "2026-01-01T00:00:00.000Z"
        private const val NEXT_CURSOR = "2026-01-01T01:00:00.000Z"
    }
}
