package com.tripcraft.app

import com.tripcraft.app.data.journal.JournalNoteEntity
import com.tripcraft.app.data.journal.JournalRepository
import com.tripcraft.app.viewmodel.JournalViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class JournalViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var repository: JournalRepository
    private lateinit var viewModel: JournalViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = mock(JournalRepository::class.java)

        val sampleNotes = listOf(
            JournalNoteEntity(id = 1, title = "Great Day in Rome", description = "Visited Colosseum", location = "Rome", rating = 5.0f),
            JournalNoteEntity(id = 2, title = "Beach Sunset", description = "Relaxing at Bali", location = "Bali", rating = 4.5f)
        )
        whenever(repository.allNotes).thenReturn(flowOf(sampleNotes))

        viewModel = JournalViewModel(repository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun testAllNotesReturnsMockedNotes() = runTest(testDispatcher) {
        backgroundScope.launch { viewModel.allNotes.collect {} }
        val notes = viewModel.allNotes.value
        assertEquals(2, notes.size)
        assertEquals("Great Day in Rome", notes[0].title)
        assertEquals(5.0f, notes[0].rating, 0.01f)
    }

    @Test
    fun testInsertNoteCallsRepository() = runTest(testDispatcher) {
        val note = JournalNoteEntity(id = 3, title = "New Note", description = "Test Content", location = "Cairo", rating = 4.0f)
        viewModel.insertNote(note)
        verify(repository).insertNote(note)
    }

    @Test
    fun testDeleteNoteCallsRepository() = runTest(testDispatcher) {
        val note = JournalNoteEntity(id = 1, title = "Great Day in Rome", description = "Visited Colosseum", location = "Rome", rating = 5.0f)
        viewModel.deleteNote(note)
        verify(repository).deleteNote(note)
    }
}
