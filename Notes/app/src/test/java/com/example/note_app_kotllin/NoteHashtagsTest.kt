package com.example.note_app_kotllin

import com.example.note_app_kotllin.domain.models.NoteHashtags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NoteHashtagsTest {
    @Test
    fun detectsUnicodeTagsAndPreservesTheirSpellingAndOffsets() {
        val text = "#Покупки, сначала (#Python) и #MachineLearning.\n#Проект_1 #2026 #日本語 #𐐀"
        assertEquals(
            listOf("#Покупки", "#Python", "#MachineLearning", "#Проект_1", "#2026", "#日本語", "#𐐀"),
            NoteHashtags.ranges(text).map { text.substring(it) }.toList()
        )
    }

    @Test
    fun skipsEmbeddedHashesAndUrlFragments() {
        val text = "C#Script имя#метка 𐐀#embedded ##заголовок # # пробел " +
            "https://example.test/a/#part www.example.test/?a=(#inside) " +
            "example.test/#other ?key=#value mailto:user@example.test#fragment #Работа!"
        assertEquals(setOf("работа"), NoteHashtags.keys(text))
    }

    @Test
    fun matchesCaseAndCanonicalUnicodeWithoutDuplicatingKeys() {
        val text = "#Покупки #покупки #ПОКУПКИ #Cafe\u0301 #CAFÉ #ΟΣ #οσ #𐐀 #𐐨"
        assertEquals(setOf("покупки", "café", "οσ", "𐐨"), NoteHashtags.keys(text))
        assertEquals("#Покупки", NoteHashtags.fromName("  Покупки  ")?.label)
    }

    @Test
    fun aFilterNameMustBeOneCompleteTag() {
        listOf("", " ", "#", "#Python", "два слова", "tag,other", "x/y", "🙂tag").forEach {
            assertNull(it, NoteHashtags.fromName(it))
        }
        assertEquals("проект_1", NoteHashtags.fromName("Проект_1")?.key)
    }
}
