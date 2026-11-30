package com.mybookshelf.app.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.Clock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.random.Random

/** Someone who reads books of the library, e.g. a child of the family or a friend. */
@Serializable
data class Person(
    /** Never changes, so renaming a person keeps their books. */
    val id: String,
    val firstName: String,
    val lastName: String = "",
) {
    /** "Marie Dupont", or just "Marie" when there is no last name. */
    val fullName: String get() = "$firstName $lastName".trim()
}

/**
 * A person is reading this book ([BookInfo.reading]).
 * When they give it back, the reading goes into their [ReadingHistory].
 */
@Serializable
data class Reading(
    val personId: String,
    /** Day the book was given to the person, e.g. "2026-11-30" (null for books given before this was saved). */
    val startedOn: String? = null,
)

/** The person with this [id] in the list (null if none). Same idea as `List<Place>.withId`. */
fun List<Person>.withId(id: String?): Person? = id?.let { wanted -> firstOrNull { it.id == wanted } }

/**
 * The user's list of people. Each book is read by one person at a time ([BookInfo.reading]).
 * Every change is saved on the phone immediately.
 */
object People {

    private const val PEOPLE_KEY = "people"
    private val json = Json { ignoreUnknownKeys = true }

    private val _people = MutableStateFlow(loadPeople())

    /** People sorted by last name, then first name. */
    val people: StateFlow<List<Person>> = _people.asStateFlow()

    /** Adds a person and returns them (or null if the first name is empty). */
    fun add(firstName: String, lastName: String): Person? {
        val first = firstName.trim().ifEmpty { return null }
        // Time + random number: unique even when several people are created at once
        val id = "u" + Clock.System.now().toEpochMilliseconds() + "-" + Random.nextInt(100_000)
        val person = Person(id = id, firstName = first, lastName = lastName.trim())
        update(_people.value + person)
        return person
    }

    fun rename(id: String, firstName: String, lastName: String) {
        val first = firstName.trim().ifEmpty { return }
        update(_people.value.map { if (it.id == id) it.copy(firstName = first, lastName = lastName.trim()) else it })
    }

    /**
     * Deletes a person and their reading history.
     * The books they were reading stay in the library, with no reader.
     */
    fun remove(id: String) {
        Library.removeReader(Library.books.value.filter { it.reading?.personId == id }.map { it.isbn }.toSet())
        ReadingHistory.removePerson(id)
        update(_people.value.filterNot { it.id == id })
    }

    private fun update(newPeople: List<Person>) {
        val sorted = newPeople.sortedWith(compareBy({ it.lastName.lowercase() }, { it.firstName.lowercase() }))
        _people.value = sorted
        LibraryStorage.save(PEOPLE_KEY, json.encodeToString(sorted))
    }

    private fun loadPeople(): List<Person> {
        val text = LibraryStorage.load(PEOPLE_KEY) ?: return emptyList()
        return runCatching { json.decodeFromString<List<Person>>(text) }.getOrDefault(emptyList())
    }
}
