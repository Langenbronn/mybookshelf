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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mybookshelf.app.data.BookInfo
import com.mybookshelf.app.data.Person
import com.mybookshelf.app.data.ReadingHistory
import com.mybookshelf.app.ui.components.GnomeMessage
import com.mybookshelf.app.ui.components.GnomePose
import com.mybookshelf.app.ui.components.OpenArrow
import com.mybookshelf.app.ui.components.countText

/** View 1 of the People page: every person, with how many books they are reading and have given back. */
@Composable
internal fun PersonList(
    people: List<Person>,
    books: List<BookInfo>,
    onOpen: (Person) -> Unit,
    onNew: () -> Unit,
) {
    if (people.isEmpty()) {
        NoPeopleYet(onNew)
        return
    }

    val readings = books.mapNotNull { it.reading }
    val history by ReadingHistory.returned.collectAsState()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (people.size == 1) "1 person" else "${people.size} people",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                AddPersonButton("New person", onNew)
            }
        }
        items(people, key = { it.id }) { person ->
            PersonRow(
                person,
                readingCount = readings.count { it.personId == person.id },
                returnedCount = history.count { it.personId == person.id },
                onClick = { onOpen(person) },
            )
            HorizontalDivider(Modifier.padding(start = 56.dp))
        }
    }
}

/** One person: icon, full name, "2 books reading · 5 returned" and ">". */
@Composable
private fun PersonRow(person: Person, readingCount: Int, returnedCount: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f)) {
            Text(person.fullName, style = MaterialTheme.typography.titleMedium)
            Text(
                "${countText(readingCount, "book")} reading · $returnedCount returned",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OpenArrow()
    }
}

/** The gnome explains what people are for, with a button to add the first one. */
@Composable
private fun NoPeopleYet(onNew: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GnomeMessage(
            GnomePose.Love,
            title = "No people yet",
            message = "Add the people who read your books, then choose which books each one is reading. " +
                "When they give books back, you see their progress.",
        )
        AddPersonButton("Add a person", onNew)
    }
}

@Composable
private fun AddPersonButton(label: String, onClick: () -> Unit) {
    Button(onClick = onClick) {
        Icon(Icons.Filled.Add, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}
