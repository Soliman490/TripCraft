package com.tripcraft.app.data.journal

import kotlinx.coroutines.flow.Flow

open class JournalRepository(
    private val journalNoteDao: JournalNoteDao
) {

    open val allNotes: Flow<List<JournalNoteEntity>> get() = journalNoteDao.getAllNotes()

    open suspend fun insertNote(note: JournalNoteEntity) {
        journalNoteDao.insertNote(note)
    }

    open suspend fun updateNote(note: JournalNoteEntity) {
        journalNoteDao.updateNote(note)
    }

    open suspend fun deleteNote(note: JournalNoteEntity) {
        journalNoteDao.deleteNote(note)
    }

    open suspend fun getNoteById(noteId: Int): JournalNoteEntity? {
        return journalNoteDao.getNoteById(noteId)
    }
}
