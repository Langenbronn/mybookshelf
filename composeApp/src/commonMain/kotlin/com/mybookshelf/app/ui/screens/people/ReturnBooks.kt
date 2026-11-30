package com.mybookshelf.app.ui.screens.people

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mybookshelf.app.data.BookInfo
import com.mybookshelf.app.data.Person
import com.mybookshelf.app.data.ReadingHistory
import com.mybookshelf.app.ui.components.BookRow
import com.mybookshelf.app.ui.components.SaveBar

/**
 * View 4 of the People page: [person] gives back the ticked [books].
 * One switch per book says whether they finished it ("Finished" by default, since that's the usual case).
 * "All finished" / "None finished" set every switch at once. Nothing is saved until "Save".
 */
@Composable
internal fun ReturnBooks(person: Person, books: List<BookInfo>, onDone: () -> Unit) {
    var finished by remember(books) {
        mutableStateOf(books.map { it.isbn }.toSet())
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Cancel") }
            Text(
                "${person.firstName} gives back",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Text(
            "Did ${person.firstName} finish these books?",
            modifier = Modifier.padding(horizontal = 16.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(onClick = { finished = books.map { it.isbn }.toSet() }, modifier = Modifier.weight(1f)) {
                Text("All finished")
            }
            OutlinedButton(onClick = { finished = emptySet() }, modifier = Modifier.weight(1f)) {
                Text("None finished")
            }
        }
        HorizontalDivider()

        LazyColumn(Modifier.weight(1f)) {
            items(books, key = { it.isbn }) { book ->
                val isFinished = book.isbn in finished
                fun toggle() { finished = if (isFinished) finished - book.isbn else finished + book.isbn }
                BookRow(
                    book,
                    modifier = Modifier.clickable { toggle() },
                    details = if (isFinished) "Finished" else "Not finished",
                    trailing = { Switch(checked = isFinished, onCheckedChange = { toggle() }) },
                )
                HorizontalDivider(Modifier.padding(start = 80.dp))
            }
        }

        SaveBar(
            onCancel = onDone,
            onSave = {
                ReadingHistory.returnBooks(books, finished)
                onDone()
            },
        )
    }
}
