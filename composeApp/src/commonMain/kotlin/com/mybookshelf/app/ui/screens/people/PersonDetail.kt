package com.mybookshelf.app.ui.screens.people

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mybookshelf.app.data.BookInfo
import com.mybookshelf.app.data.Library
import com.mybookshelf.app.data.Person
import com.mybookshelf.app.ui.components.BookRow
import com.mybookshelf.app.ui.components.GnomeMessage
import com.mybookshelf.app.ui.components.GnomePose

/**
 * View 2 of the People page: one person and the [books] they read, in two groups:
 *  - "Reading": tap a book (or its box) when they finish it;
 *  - "Finished": the book can be taken away from them with ×, or all at once.
 *    Tapping a finished book moves it back to "Reading" (in case of a wrong tap).
 */
@Composable
internal fun PersonDetail(
    person: Person,
    books: List<BookInfo>,
    onBack: () -> Unit,
    onPick: () -> Unit,
    onScan: () -> Unit,
    lookingUp: Boolean,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val (finished, reading) = books.partition { it.reading?.finished == true }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to people")
            }
            Column(Modifier.weight(1f)) {
                Text(person.fullName, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${reading.size} reading · ${finished.size} finished",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onRename) { Icon(Icons.Filled.Edit, contentDescription = "Rename") }
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = "Delete person") }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(onClick = onPick, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Choose books")
            }
            OutlinedButton(onClick = onScan, enabled = !lookingUp, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.Search, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Scan a book")
            }
        }
        // A scanned book that is not in the library yet is being looked up online
        if (lookingUp) {
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp))
        }

        if (books.isEmpty()) {
            GnomeMessage(
                GnomePose.Pointing,
                message = "${person.firstName} is not reading anything yet. Choose books from your library, " +
                    "or scan the barcode of a book!",
                modifier = Modifier.fillMaxWidth().padding(32.dp),
            )
            return@Column
        }

        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 8.dp)) {
            if (reading.isNotEmpty()) {
                sectionTitle("Reading — tick a book when it's finished")
                bookRows(reading, isFinished = false)
            }
            if (finished.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SectionText("Finished", Modifier.weight(1f))
                        TextButton(onClick = { Library.removeReader(finished.map { it.isbn }.toSet()) }) {
                            Text("Take back all")
                        }
                    }
                }
                bookRows(finished, isFinished = true)
            }
        }
    }
}

private fun LazyListScope.sectionTitle(text: String) {
    item { SectionText(text, Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)) }
}

@Composable
private fun SectionText(text: String, modifier: Modifier) {
    Text(text, modifier = modifier, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
}

/** The books of one group. The box = finished; finished books also get a × to take them back. */
private fun LazyListScope.bookRows(books: List<BookInfo>, isFinished: Boolean) {
    items(books, key = { it.isbn }) { book ->
        BookRow(
            book,
            modifier = Modifier.clickable { Library.setFinished(book.isbn, !isFinished) },
            leading = { Checkbox(checked = isFinished, onCheckedChange = null) },
            trailing = {
                if (isFinished) {
                    IconButton(onClick = { Library.removeReader(setOf(book.isbn)) }) {
                        Icon(Icons.Filled.Clear, contentDescription = "Take back this book")
                    }
                }
            },
        )
        HorizontalDivider(Modifier.padding(start = 112.dp))
    }
}
