package com.example.note_app_kotllin

import com.example.note_app_kotllin.data.datasoruces.remote.services.NoteAiRequest
import com.example.note_app_kotllin.data.datasoruces.remote.services.NoteAiResponse
import com.example.note_app_kotllin.data.models.dto.UserStyleDto
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import org.junit.Assert.*
import org.junit.Test

class UserStyleApiTest {
    @Test
    fun aiRequestUsesCurrentTextAndDistinguishesAnUnsyncedClear() {
        val text = "  Последний черновик\n"
        assertEquals(
            """{"text":"  Последний черновик\n","personalize":true}""",
            Json.encodeToString(NoteAiRequest(text))
        )
        assertEquals(
            """{"text":"  Последний черновик\n","personalize":true,"manualDraft":""}""",
            Json.encodeToString(NoteAiRequest(text, manualDraft = ""))
        )
    }

    @Test
    fun bothResultFieldsDecodeIndependentlyAndLegacyResponsesStillWork() {
        val learned = Json.decodeFromString<NoteAiResponse>(
            """{"success":true,"data":{"result":null,"updatedUserStyle":{"manualText":"","learnedText":"• Примеры","revision":1}}}"""
        ).data
        assertNull(learned.result)
        assertEquals(
            UserStyleDto("", "• Примеры", 1),
            Json.decodeFromJsonElement<UserStyleDto>(requireNotNull(learned.updatedUserStyle))
        )
        val malformed = Json.decodeFromString<NoteAiResponse>(
            """{"success":true,"data":{"result":"Предложение","updatedUserStyle":[]}}"""
        ).data
        assertEquals("Предложение", malformed.result)
        assertTrue(runCatching {
            Json.decodeFromJsonElement<UserStyleDto>(requireNotNull(malformed.updatedUserStyle))
        }.isFailure)
        val legacy = Json.decodeFromString<NoteAiResponse>(
            """{"success":true,"data":{"result":"Прежний контракт"}}"""
        ).data
        assertEquals("Прежний контракт", legacy.result)
        assertNull(legacy.updatedUserStyle)
    }
}
