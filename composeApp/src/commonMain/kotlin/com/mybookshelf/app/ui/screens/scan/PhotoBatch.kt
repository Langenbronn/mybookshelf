package com.mybookshelf.app.ui.screens.scan

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mybookshelf.app.data.BookInfo
import com.mybookshelf.app.data.BookLookup
import com.mybookshelf.app.data.Library
import com.mybookshelf.app.data.Place
import com.mybookshelf.app.data.Places
import com.mybookshelf.app.ui.components.BookRow
import com.mybookshelf.app.ui.components.Gnome
import com.mybookshelf.app.ui.components.GnomePose
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/*
 * "Photo of several books" on the Scan page: one photo of books laid flat (barcodes up),
 * every barcode is looked up, and a list lets you choose which books to add.
 */

/** One barcode read in the photo: the book found, or null (unknown book, or no internet). */
internal data class PhotoBook(val isbn: String, val book: BookInfo?, val networkError: Boolean = false)

/** How many books are looked up at the same time (to stay polite with the book servers). */
private const val PARALLEL_LOOKUPS = 4

internal const val NO_BARCODE_IN_PHOTO =
    "No barcode found in the photo. Lay the books flat with their barcodes up, " +
        "and take the photo a bit closer, without shadows or reflections."

/**
 * Looks up every barcode read in the photo.
 * Throws (= network error message) only if NO book could be looked up because of the network.
 */
internal suspend fun lookUpPhotoBooks(codes: List<String>): LookupState {
    val isbns = codes.mapNotNull { BookLookup.normalizeIsbn(it) }.distinct()
    if (isbns.isEmpty()) return LookupState.NotFound(NO_BARCODE_IN_PHOTO)

    val limit = Semaphore(PARALLEL_LOOKUPS)
    val books = coroutineScope {
        isbns.map { isbn ->
            async {
                limit.withPermit {
                    try {
                        PhotoBook(isbn, BookLookup.findByIsbn(isbn))
                    } catch (e: Exception) {
                        PhotoBook(isbn, null, networkError = true)
                    }
                }
            }
        }.awaitAll()
    }
    if (books.all { it.networkError }) throw IllegalStateException("No network")
    return LookupState.PhotoBooks(books)
}

/**
 * The books found in the photo, with a checkbox each.
 * New books are checked; books already in the library are not (check them to store them in [initialPlace]).
 */
@Composable
internal fun PhotoBooksList(
    state: LookupState.PhotoBooks,
    places: List<Place>,
    initialPlace: Place?,
    onAdded: (count: Int, place: Place?) -> Unit,
    onNewPhoto: () -> Unit,
) {
    val savedBooks by Library.books.collectAsState()
    val found = state.books.mapNotNull { it.book }
    val missing = state.books.filter { it.book == null }
    // Remembered per photo: a new photo starts a new selection
    var selected by remember(state) {
        mutableStateOf(found.filter { book -> savedBooks.none { it.isbn == book.isbn } }.map { it.isbn }.toSet())
    }
    var place by remember(state) { mutableStateOf(initialPlace) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            when (found.size) {
                0 -> "No book found in the photo"
                1 -> "1 book found in the photo"
                else -> "${found.size} books found in the photo"
            },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        found.forEach { book ->
            val inLibrary = savedBooks.firstOrNull { it.isbn == book.isbn }
            val checked = book.isbn in selected
            fun toggle() {
                selected = if (checked) selected - book.isbn else selected + book.isbn
            }
            BookRow(
                book,
                modifier = Modifier.clickable { toggle() },
                details = inLibrary?.let { saved ->
                    Places.byId(saved.placeId)?.let { "Already in your library, in ${it.name}" }
                        ?: "Already in your library"
                },
                titleMaxLines = 2,
                contentPadding = PaddingValues(vertical = 4.dp),
                leading = { Checkbox(checked = checked, onCheckedChange = { toggle() }) },
            )
            HorizontalDivider(Modifier.padding(start = 112.dp))
        }

        // Barcodes read but no book behind them
        missing.forEach { photoBook ->
            Text(
                if (photoBook.networkError) {
                    "ISBN ${photoBook.isbn}: could not be looked up (no internet?)"
                } else {
                    "ISBN ${photoBook.isbn}: no book found"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Text(
            "A book is missing? Its barcode may be hidden or blurry: scan it on its own.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (found.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Store in", modifier = Modifier.width(72.dp), style = MaterialTheme.typography.bodyMedium)
                PlaceChooser(places, place, { place = it }, Modifier.weight(1f))
            }
            Button(
                onClick = {
                    found.filter { it.isbn in selected }.forEach { storeScannedBook(it, place) }
                    onAdded(selected.size, place)
                },
                enabled = selected.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    when (selected.size) {
                        0 -> "Choose books to add"
                        1 -> "Add 1 book"
                        else -> "Add ${selected.size} books"
                    }
                )
            }
        }
        OutlinedButton(onClick = onNewPhoto, modifier = Modifier.fillMaxWidth()) { Text("Take another photo") }
    }
}

/** After adding the books of a photo: how many, where, and a button for the next photo. */
@Composable
internal fun PhotoBooksAdded(state: LookupState.PhotoAdded, onNewPhoto: () -> Unit) {
    val books = if (state.count == 1) "1 book" else "${state.count} books"
    Card(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Gnome(GnomePose.Celebrating, size = 96.dp)
            Text(
                state.place?.let { "$books in your library, in ${it.name}!" } ?: "$books in your library!",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
            )
            Button(onClick = onNewPhoto, modifier = Modifier.fillMaxWidth()) { Text("Take the next photo") }
        }
    }
}
