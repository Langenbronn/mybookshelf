package com.mybookshelf.app.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * A book a person gave back, with whether they finished it.
 *
 * The title and the level are COPIED when the book is returned, on purpose: the history must
 * stay the same if the book is later deleted from the library or its level is corrected.
 */
@Serializable
data class ReturnedBook(
    val personId: String,
    val isbn: String,
    val title: String,
    /** Day the book was given (null for books given before this date was saved). */
    val startedOn: String? = null,
    /** Day the book was given back, e.g. "2026-11-30". */
    val returnedOn: String,
    val finished: Boolean,
    /** Possible book bands when returned: one band if known exactly, all the bands of the age group if estimated. */
    val bands: List<BookBand> = emptyList(),
    /** The level as shown in the app when returned, e.g. "Yellow (ORT 3)" or "Lilac to Yellow (ORT 1–3)". */
    val levelText: String = "",
)

/**
 * Every book given back by every person, newest first. Used for the progress chart on a person's page.
 * Every change is saved on the phone immediately. Only change it from the main (UI) thread (see [Library]).
 */
object ReadingHistory {

    private const val HISTORY_KEY = "reading_history"
    private val json = Json { ignoreUnknownKeys = true }

    private val _returned = MutableStateFlow(loadHistory())

    val returned: StateFlow<List<ReturnedBook>> = _returned.asStateFlow()

    /**
     * The person gives back these [books] (they must be reading them).
     * [finishedIsbns] = the ones they read to the end. Each book goes into the history, then is free again.
     */
    fun returnBooks(books: List<BookInfo>, finishedIsbns: Set<String>) {
        val today = Clock.System.todayIn(TimeZone.currentSystemDefault()).toString()
        val newEntries = books.mapNotNull { book ->
            val reading = book.reading ?: return@mapNotNull null
            val level = ReadingLevels.of(book)
            ReturnedBook(
                personId = reading.personId,
                isbn = book.isbn,
                title = book.title,
                startedOn = reading.startedOn,
                returnedOn = today,
                finished = book.isbn in finishedIsbns,
                bands = level.bands,
                levelText = level.bookBand,
            )
        }
        update(newEntries + _returned.value)
        Library.removeReader(books.map { it.isbn }.toSet())
    }

    /** Forgets everything a deleted person read. */
    fun removePerson(personId: String) {
        update(_returned.value.filterNot { it.personId == personId })
    }

    private fun update(newHistory: List<ReturnedBook>) {
        _returned.value = newHistory
        LibraryStorage.save(HISTORY_KEY, json.encodeToString(newHistory))
    }

    private fun loadHistory(): List<ReturnedBook> {
        val text = LibraryStorage.load(HISTORY_KEY) ?: return emptyList()
        return runCatching { json.decodeFromString<List<ReturnedBook>>(text) }.getOrDefault(emptyList())
    }
}
