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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mybookshelf.app.data.BookInfo
import com.mybookshelf.app.data.Person
import com.mybookshelf.app.data.ReturnedBook
import com.mybookshelf.app.ui.components.BookRow
import com.mybookshelf.app.ui.components.GnomeMessage
import com.mybookshelf.app.ui.components.GnomePose
import com.mybookshelf.app.ui.components.countText

/**
 * View 2 of the People page: one person, top to bottom:
 *  - the books they are reading. Tick one or several, then "Return" to give them back
 *    (the next view asks which ones they finished, see ReturnBooks.kt);
 *  - their progress: a chart of the levels of the books they gave back (LevelChart.kt);
 *  - the list of the books they gave back.
 */
@Composable
internal fun PersonDetail(
    person: Person,
    books: List<BookInfo>,
    history: List<ReturnedBook>,
    selected: Set<String>,
    onToggle: (isbn: String) -> Unit,
    onClearSelection: () -> Unit,
    onReturn: () -> Unit,
    onBack: () -> Unit,
    onPick: () -> Unit,
    onScan: () -> Unit,
    lookingUp: Boolean,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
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
                    "${books.size} reading · ${history.size} returned",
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

        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 8.dp)) {
            if (books.isEmpty()) {
                item {
                    GnomeMessage(
                        GnomePose.Pointing,
                        message = "${person.firstName} is not reading anything right now. Choose books from your " +
                            "library, or scan the barcode of a book!",
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                    )
                }
            } else {
                sectionTitle("Reading — tick the books given back")
                items(books, key = { it.isbn }) { book ->
                    BookRow(
                        book,
                        modifier = Modifier.clickable { onToggle(book.isbn) },
                        details = book.reading?.startedOn?.let { "Since $it" },
                        leading = { Checkbox(checked = book.isbn in selected, onCheckedChange = null) },
                    )
                    HorizontalDivider(Modifier.padding(start = 112.dp))
                }
            }

            if (history.isNotEmpty()) {
                sectionTitle("Progress")
                item { LevelChart(history, Modifier.padding(horizontal = 16.dp)) }
                sectionTitle("Returned books")
                items(history) { ReturnedRow(it) }
            }
        }

        if (selected.isNotEmpty()) {
            ReturnBar(count = selected.size, onClear = onClearSelection, onReturn = onReturn)
        }
    }
}

private fun LazyListScope.sectionTitle(text: String) {
    item {
        Text(
            text,
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/** One line of the history: title, then "30 Nov · Yellow (ORT 3) · finished". Also the chart's table view. */
@Composable
private fun ReturnedRow(returned: ReturnedBook) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Text(returned.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        val details = listOfNotNull(
            "Returned ${returned.returnedOn}",
            returned.levelText.ifEmpty { null },
            if (returned.finished) "finished" else "not finished",
        )
        Text(
            details.joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Bottom bar shown while books are ticked: "3 books ticked   [Clear] [Return]". */
@Composable
private fun ReturnBar(count: Int, onClear: () -> Unit, onReturn: () -> Unit) {
    Surface(tonalElevation = 3.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("${countText(count, "book")} ticked", modifier = Modifier.weight(1f))
            TextButton(onClick = onClear) { Text("Clear") }
            Button(onClick = onReturn) { Text("Return") }
        }
    }
}
