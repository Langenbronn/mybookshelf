package com.mybookshelf.app.ui.screens.people

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mybookshelf.app.data.BookBand
import com.mybookshelf.app.data.BookInfo
import com.mybookshelf.app.data.BookSearch
import com.mybookshelf.app.data.Library
import com.mybookshelf.app.data.Person
import com.mybookshelf.app.data.Place
import com.mybookshelf.app.data.Places
import com.mybookshelf.app.data.withId
import com.mybookshelf.app.ui.components.BookBandFilter
import com.mybookshelf.app.ui.components.BookRow
import com.mybookshelf.app.ui.components.GnomeMessage
import com.mybookshelf.app.ui.components.GnomePose
import com.mybookshelf.app.ui.components.RoundSearchField
import com.mybookshelf.app.ui.components.SaveBar

/**
 * View 3 of the People page: tick one or several books for [person] to read.
 *
 * - Filters: search, reading level (book bands) and place. No "Select all", on purpose:
 *   books are given one by one.
 * - Books they already have start ticked; un-ticking one takes it away from them.
 * - Books read by SOMEONE ELSE are greyed out: a book is read by one person at a time,
 *   so it must be taken back from that person first.
 * - Nothing changes until "Save".
 */
@Composable
internal fun PersonBookPicker(person: Person, people: List<Person>, books: List<BookInfo>, onDone: () -> Unit) {
    val alreadyTheirs = remember(person.id) { books.filter { it.reading?.personId == person.id }.map { it.isbn }.toSet() }
    var ticked by remember(person.id) { mutableStateOf(alreadyTheirs) }
    var query by rememberSaveable { mutableStateOf("") }
    var bandFilter by remember { mutableStateOf(emptySet<BookBand>()) }
    // Only show the books of this place (null = every place)
    var placeFilterId by rememberSaveable { mutableStateOf<String?>(null) }
    val places by Places.places.collectAsState()
    val placeFilter = places.withId(placeFilterId)
    val shown = remember(books, query, bandFilter, placeFilter) {
        BookSearch.filter(books, query, bandFilter).filter { placeFilter == null || it.placeId == placeFilter.id }
    }

    /** true if the book can be ticked: nobody reads it, or this person already does. */
    fun canBeTicked(book: BookInfo): Boolean =
        people.withId(book.reading?.personId).let { it == null || it.id == person.id }

    Column(Modifier.fillMaxSize()) {
        PickerTopBar(person, onBack = onDone)

        if (books.isEmpty()) {
            GnomeMessage(
                GnomePose.Sleeping,
                title = "Your library is empty",
                message = "Scan some books first, then come back to choose what ${person.firstName} reads.",
                modifier = Modifier.fillMaxWidth().padding(32.dp),
            )
            return@Column
        }

        RoundSearchField(
            query,
            onQueryChange = { query = it },
            placeholder = "Search title, author…",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )

        // Filters: reading level and place. Scrolls sideways if the screen is too narrow.
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BookBandFilter(selected = bandFilter, onChange = { bandFilter = it })
            if (places.isNotEmpty()) {
                PlaceFilter(places, placeFilter, onChange = { placeFilterId = it?.id })
            }
        }
        Text(
            "${ticked.size} selected",
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        HorizontalDivider()

        if (shown.isEmpty()) {
            GnomeMessage(
                GnomePose.Confused,
                message = "No book matches these filters.",
                modifier = Modifier.fillMaxWidth().padding(32.dp),
            )
        }
        LazyColumn(Modifier.weight(1f)) {
            items(shown, key = { it.isbn }) { book ->
                val isTicked = book.isbn in ticked
                val enabled = canBeTicked(book)
                val reader = people.withId(book.reading?.personId)
                BookRow(
                    book,
                    modifier = Modifier
                        .clickable(enabled = enabled) { ticked = if (isTicked) ticked - book.isbn else ticked + book.isbn }
                        .alpha(if (enabled) 1f else 0.4f),
                    details = when {
                        reader == null -> null
                        reader.id == person.id -> if (book.reading?.finished == true) "Finished" else "Reading it"
                        else -> "Read by ${reader.fullName} — take it back there first"
                    },
                    leading = { Checkbox(checked = isTicked, onCheckedChange = null, enabled = enabled) },
                )
                HorizontalDivider(Modifier.padding(start = 112.dp))
            }
        }

        SaveBar(
            onCancel = onDone,
            onSave = {
                // Only the NEW books: the ones they already had keep their "finished" box
                Library.assignReader(ticked - alreadyTheirs, person.id)
                Library.removeReader(alreadyTheirs - ticked)   // un-ticked: taken away from them
                onDone()
            },
        )
    }
}

/** Button + drop-down list: "All places" or one place, to only show the books stored there. */
@Composable
private fun PlaceFilter(places: List<Place>, selected: Place?, onChange: (Place?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    // The Box keeps the menu next to its button
    Box {
        OutlinedButton(onClick = { open = true }) {
            Icon(Icons.Filled.Place, contentDescription = null)
            Spacer(Modifier.width(4.dp))
            Text(selected?.name ?: "All places", maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(Icons.Filled.ArrowDropDown, contentDescription = "Choose a place")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("All places") },
                onClick = { onChange(null); open = false },
            )
            places.forEach { place ->
                DropdownMenuItem(
                    text = { Text(place.name) },
                    leadingIcon = { Icon(Icons.Filled.Place, contentDescription = null) },
                    onClick = { onChange(place); open = false },
                )
            }
        }
    }
}

@Composable
private fun PickerTopBar(person: Person, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Cancel")
        }
        Text(
            "Books for ${person.firstName}",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
