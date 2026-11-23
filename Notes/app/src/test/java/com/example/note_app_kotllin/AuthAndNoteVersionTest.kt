package com.example.note_app_kotllin

import com.example.note_app_kotllin.core.extensions.isValidEmail
import com.example.note_app_kotllin.core.extensions.isValidPassword
import com.example.note_app_kotllin.core.extensions.isValidUserName
import com.example.note_app_kotllin.data.datasoruces.local.room.entities.NoteEntity
import com.example.note_app_kotllin.data.repostories.shouldApplyRemote
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthAndNoteVersionTest {
    @Test
    fun registrationValidationMatchesServerRules() {
        assertTrue("Анна Мария".isValidUserName())
        assertFalse(" ".isValidUserName())
        assertFalse("я".repeat(81).isValidUserName())
        assertTrue("a+b@example.test".isValidEmail())
        assertTrue("A+B@Example.TEST".isValidEmail())
        assertFalse("K@example.test".isValidEmail())
        assertFalse("a..b@example.test".isValidEmail())
        assertFalse("a@example".isValidEmail())
        assertTrue(("Aa1!" + "a".repeat(124)).isValidPassword())
        assertFalse(("Aa1!" + "a".repeat(125)).isValidPassword())
        for (password in listOf("Aa1!bbb", "AA1!BBBB", "aa1!bbbb", "Aa!bbbbb", "Aa1?bbbb", "Aa1! bbb", "Aa1!\u00A0bbb")) {
            assertFalse(password.isValidPassword())
        }
    }

    @Test
    fun clientTimeWinsOverRevisionEvenWhenDeviceClockIsAhead() {
        val dirty = version(timestamp = 2_000_000_000_000, revision = 9, synced = false)
        val previous = version(timestamp = 1_000, revision = 10)
        assertFalse(shouldApplyRemote(dirty, previous))
        assertTrue(shouldApplyRemote(dirty, previous.copy(updatedAt = dirty.updatedAt + 1)))
        assertTrue(shouldApplyRemote(null, previous))
    }

    @Test
    fun tombstonesWinTiesAndEventsCanBeReplayed() {
        val active = version(timestamp = 1_000, revision = 5, synced = false)
        val deleted = active.copy(serverRevision = 6, isDeleted = true, isSynced = true)
        assertTrue(shouldApplyRemote(active, deleted))
        assertFalse(shouldApplyRemote(deleted, active))
        assertFalse(shouldApplyRemote(deleted, active.copy(serverRevision = 7)))
        assertFalse(shouldApplyRemote(deleted, deleted))
        assertTrue(shouldApplyRemote(deleted, active.copy(updatedAt = 1_001)))
        assertTrue(shouldApplyRemote(active, active.copy(serverRevision = 6, title = "server")))
    }

    private fun version(timestamp: Long, revision: Long, synced: Boolean = true) = NoteEntity(
        id = "note", userId = "user", title = "title", content = "content",
        createdAt = 100, updatedAt = timestamp, isSynced = synced, serverRevision = revision
    )
}
