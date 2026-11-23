package com.example.note_app_kotllin

import com.example.note_app_kotllin.domain.models.Note
import com.example.note_app_kotllin.domain.models.NoteHashtags
import com.example.note_app_kotllin.ui.screens.notes.NoteFilterInput
import com.example.note_app_kotllin.ui.screens.notes.NoteListFilter
import org.junit.Assert.assertEquals
import org.junit.Test

class NoteListFilterTest {
    private val filter = NoteListFilter()
    private val groceries = Note("a", "Молоко", "#Покупки")
    private val work = Note("b", "Работа и молоко", "Покупки #Работа #Покупки2026")
    private val both = Note("c", "Список", "Купить молоко\n#покупки #РАБОТА")
    private val notes = listOf(both, groceries, work)

    @Test
    fun usesFullTagNamesAndRequiresEverySelectedTagInSourceOrder() {
        assertEquals(listOf(both, groceries), select("Покупки"))
        assertEquals(listOf(both, work), select("Работа"))
        assertEquals(listOf(both), select("Покупки", "Работа"))
        assertEquals(emptyList<Note>(), select("Несуществующий"))
    }

    @Test
    fun combinesSearchInTitleOrBodyWithTagsAndKeepsBothIndependent() {
        assertEquals(listOf(both), select("Работа", query = "КУПИТЬ"))
        assertEquals(listOf(both, work), select("Работа", query = "молоко"))
        assertEquals(listOf(both), select(query = "КУПИТЬ"))
        assertEquals(notes, select())
    }

    @Test
    fun indexUpdatesWhenStoredBodyChangesEvenWithTheSameId() {
        assertEquals(listOf(groceries), select("Покупки", source = listOf(groceries)))
        val edited = groceries.copy(content = "строка\n".repeat(150) + "#Новый")
        val source = listOf(edited)
        assertEquals(emptyList<Note>(), select("Покупки", source = source))
        assertEquals(source, select("Новый", source = source))
        assertEquals(emptyList<Note>(), select("Новый", source = emptyList()))
    }

    private fun select(vararg tags: String, query: String = "", source: List<Note> = notes): List<Note> =
        filter.select(NoteFilterInput(source, query, tags.map { requireNotNull(NoteHashtags.fromName(it)) }))
}
