package com.mybookshelf.app.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlinx.serialization.json.Json

/**
 * The user's library: the list of saved books.
 * Screens read [books]; every change is saved on the phone immediately.
 *
 * Only change it from the main (UI) thread: two changes made at the same time from
 * different threads could overwrite each other. Background jobs ([BookImport], [SampleBooks])
 * switch to the main thread before calling it.
 */
object Library {

    private const val BOOKS_KEY = "library"
    private const val VIEW_KEY = "library_view"
    private val json = Json { ignoreUnknownKeys = true }

    private val _books = MutableStateFlow(loadBooks())

    /** Saved books, most recently added first. Screens update automatically when it changes. */
    val books: StateFlow<List<BookInfo>> = _books.asStateFlow()

    private val _compactView = MutableStateFlow(LibraryStorage.load(VIEW_KEY) == "compact")

    /** true = compact list (one row per book), false = detailed cards. Remembered on the phone. */
    val compactView: StateFlow<Boolean> = _compactView.asStateFlow()

    fun setCompactView(compact: Boolean) {
        _compactView.value = compact
        LibraryStorage.save(VIEW_KEY, if (compact) "compact" else "detailed")
    }

    fun contains(isbn: String): Boolean = _books.value.any { it.isbn == isbn }

    fun add(book: BookInfo) {
        if (contains(book.isbn)) return
        val today = Clock.System.todayIn(TimeZone.currentSystemDefault()).toString()
        update(listOf(book.copy(addedOn = today)) + _books.value)
    }

    /** Adds several books at once (books already in the library are skipped). */
    fun addAll(books: List<BookInfo>) {
        val today = Clock.System.todayIn(TimeZone.currentSystemDefault()).toString()
        val existing = _books.value.map { it.isbn }.toSet()
        val newBooks = books.filter { it.isbn !in existing }.distinctBy { it.isbn }.map { it.copy(addedOn = today) }
        update(newBooks + _books.value)
    }

    /**
     * Adds imported books, keeping their place and their "added on" date (today if they have none).
     * Books already in the library are skipped.
     */
    fun importBooks(books: List<BookInfo>) {
        val today = Clock.System.todayIn(TimeZone.currentSystemDefault()).toString()
        val existing = _books.value.map { it.isbn }.toSet()
        val newBooks = books.filter { it.isbn !in existing }.distinctBy { it.isbn }
            .map { it.copy(addedOn = it.addedOn ?: today) }
        update(newBooks + _books.value)
    }

    fun removeAll() = update(emptyList())

    /** Saves the details corrected by hand for one book (null or empty = back to automatic). */
    fun setCorrections(isbn: String, corrections: Corrections?) {
        val clean = corrections?.takeIf { !it.isEmpty }
        update(_books.value.map { if (it.isbn == isbn) it.copy(corrections = clean) else it })
    }

    /** Stores several books in a place at once (null = no place). */
    fun setPlace(isbns: Set<String>, placeId: String?) {
        if (isbns.isEmpty()) return
        update(_books.value.map { if (it.isbn in isbns) it.copy(placeId = placeId) else it })
    }

    /** Gives several books to a person to read (not finished yet). */
    fun assignReader(isbns: Set<String>, personId: String) {
        if (isbns.isEmpty()) return
        update(_books.value.map { if (it.isbn in isbns) it.copy(reading = Reading(personId)) else it })
    }

    /** Takes books away from their reader: nobody is reading them any more. */
    fun removeReader(isbns: Set<String>) {
        if (isbns.isEmpty()) return
        update(_books.value.map { if (it.isbn in isbns) it.copy(reading = null) else it })
    }

    /** Marks a book as read to the end by its reader (or not). Does nothing if nobody is reading it. */
    fun setFinished(isbn: String, finished: Boolean) {
        update(_books.value.map { book ->
            val reading = book.reading
            if (book.isbn == isbn && reading != null) book.copy(reading = reading.copy(finished = finished)) else book
        })
    }

    fun remove(isbn: String) {
        update(_books.value.filterNot { it.isbn == isbn })
    }

    private fun update(newBooks: List<BookInfo>) {
        _books.value = newBooks
        LibraryStorage.save(BOOKS_KEY, json.encodeToString(newBooks))
    }

    private fun loadBooks(): List<BookInfo> {
        val text = LibraryStorage.load(BOOKS_KEY) ?: return emptyList()
        // If the saved data is unreadable (e.g. after a big app change), start with an empty library
        return runCatching { json.decodeFromString<List<BookInfo>>(text) }.getOrDefault(emptyList())
    }
}
