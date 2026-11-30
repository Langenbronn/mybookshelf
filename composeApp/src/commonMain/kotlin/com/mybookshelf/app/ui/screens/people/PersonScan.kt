package com.mybookshelf.app.ui.screens.people

import com.mybookshelf.app.data.BookLookup
import com.mybookshelf.app.data.Library
import com.mybookshelf.app.data.People
import com.mybookshelf.app.data.Person
import com.mybookshelf.app.data.withId

/*
 * "Scan a book" on a person's page: the scanned book is given to that person to read.
 * If it is not in the library yet, it is looked up online and added to the library first.
 */

/**
 * The rules, and the short message to show. Must be called from the main (UI) thread
 * (see [Library]); the online lookup itself suspends without blocking it.
 *  - Not in the library: looked up online, added to the library, given to [person].
 *  - In the library, nobody reading it: given to [person].
 *  - Already read by [person]: nothing changes.
 *  - Read by someone else: nothing changes (a book is read by one person at a time).
 *
 * @throws Exception if the book servers can't be reached.
 */
internal suspend fun giveScannedBook(code: String, person: Person): String {
    val isbn = BookLookup.normalizeIsbn(code) ?: return "This barcode is not a book's ISBN."

    val existing = Library.books.value.firstOrNull { it.isbn == isbn }
    if (existing == null) {
        val found = BookLookup.findByIsbn(isbn) ?: return "No book found for ISBN $isbn."
        Library.add(found)
        Library.assignReader(setOf(isbn), person.id)
        return "\"${found.title}\" added to your library and given to ${person.firstName}"
    }

    val reader = People.people.value.withId(existing.reading?.personId)
    return when {
        reader == null -> {
            Library.assignReader(setOf(isbn), person.id)
            "\"${existing.title}\" given to ${person.firstName}"
        }
        reader.id == person.id -> "${person.firstName} already has \"${existing.title}\""
        else -> "\"${existing.title}\" is read by ${reader.fullName}. Take it back there first."
    }
}
