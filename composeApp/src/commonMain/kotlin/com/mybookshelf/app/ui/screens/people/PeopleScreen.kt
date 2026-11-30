package com.mybookshelf.app.ui.screens.people

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mybookshelf.app.data.Library
import com.mybookshelf.app.data.People
import com.mybookshelf.app.data.Person
import com.mybookshelf.app.data.ReadingHistory
import com.mybookshelf.app.data.withId
import com.mybookshelf.app.scanner.BarcodeScannerHost
import com.mybookshelf.app.scanner.ScanResult
import kotlinx.coroutines.launch

/**
 * People page: the people who read books of the library, and what each one is reading.
 * A book is read by one person at a time. When they give it back, it goes into their history
 * (ReadingHistory), with its level at that moment.
 *
 * Three views inside this tab, each in its own file (same idea as the Places page):
 *   1. PersonList.kt        — the list of people,
 *   2. PersonDetail.kt      — one person: the books they are reading, their progress chart, their history,
 *   3. PersonBookPicker.kt  — tick one or several books for that person to read,
 *   4. ReturnBooks.kt       — the ticked books are given back: finished or not?
 * A book can also be scanned from a person's page to give it to them (PersonScan.kt).
 * This file decides which view is shown and holds the dialogs.
 */
@Composable
fun PeopleScreen() {
    val people by People.people.collectAsState()
    val books by Library.books.collectAsState()
    // The person being looked at (null = list of people)
    var openPersonId by rememberSaveable { mutableStateOf<String?>(null) }
    // true = choosing which books the open person reads
    var picking by rememberSaveable { mutableStateOf(false) }
    // Books ticked on the person's page, to give them back
    var toReturn by rememberSaveable { mutableStateOf(emptyList<String>()) }
    // true = asking which of the ticked books were finished
    var returning by rememberSaveable { mutableStateOf(false) }
    val history by ReadingHistory.returned.collectAsState()
    // Dialogs
    var showNewPerson by remember { mutableStateOf(false) }
    var personToRename by remember { mutableStateOf<Person?>(null) }
    var personToDelete by remember { mutableStateOf<Person?>(null) }

    // Scanning a book for the open person
    var scanning by remember { mutableStateOf(false) }
    var lookingUp by remember { mutableStateOf(false) }
    // Short messages at the bottom ("The Hobbit given to Marie")
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // null if nobody is open, or if the open person was just deleted
    val openPerson = people.withId(openPersonId)

    /** A barcode was read: gives the book to [person], then offers to scan the next one. */
    fun onScanned(code: String, person: Person) {
        scope.launch {
            lookingUp = true
            val message = try {
                giveScannedBook(code, person)
            } catch (e: Exception) {
                "Could not reach the book servers. Check your internet connection."
            }
            lookingUp = false
            snackbar.currentSnackbarData?.dismiss()
            val answer = snackbar.showSnackbar(message, actionLabel = "Scan next", duration = SnackbarDuration.Long)
            if (answer == SnackbarResult.ActionPerformed) scanning = true
        }
    }

    Box(Modifier.fillMaxSize()) {
        when {
            openPerson == null -> PersonList(
                people = people,
                books = books,
                onOpen = { openPersonId = it.id; picking = false; returning = false; toReturn = emptyList() },
                onNew = { showNewPerson = true },
            )
            picking -> PersonBookPicker(
                person = openPerson,
                people = people,
                books = books,
                onDone = { picking = false },
            )
            returning -> ReturnBooks(
                person = openPerson,
                books = books.filter { it.isbn in toReturn && it.reading?.personId == openPerson.id },
                onDone = { returning = false; toReturn = emptyList() },
            )
            else -> PersonDetail(
                person = openPerson,
                books = books.filter { it.reading?.personId == openPerson.id },
                history = history.filter { it.personId == openPerson.id },
                selected = toReturn.toSet(),
                onToggle = { isbn -> toReturn = if (isbn in toReturn) toReturn - isbn else toReturn + isbn },
                onClearSelection = { toReturn = emptyList() },
                onReturn = { returning = true },
                onBack = { openPersonId = null; toReturn = emptyList() },
                onPick = { picking = true },
                onScan = { scanning = true },
                lookingUp = lookingUp,
                onRename = { personToRename = openPerson },
                onDelete = { personToDelete = openPerson },
            )
        }

        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))

        BarcodeScannerHost(active = scanning) { result ->
            scanning = false
            when (result) {
                is ScanResult.Success -> openPerson?.let { onScanned(result.code, it) }
                is ScanResult.Error -> scope.launch { snackbar.showSnackbar(result.message) }
                ScanResult.Cancelled -> Unit
            }
        }
    }

    if (showNewPerson) {
        PersonNameDialog(
            title = "New person",
            initial = null,
            onSave = { first, last ->
                People.add(first, last)?.let { openPersonId = it.id }
                showNewPerson = false
            },
            onDismiss = { showNewPerson = false },
        )
    }

    personToRename?.let { person ->
        PersonNameDialog(
            title = "Rename",
            initial = person,
            onSave = { first, last ->
                People.rename(person.id, first, last)
                personToRename = null
            },
            onDismiss = { personToRename = null },
        )
    }

    personToDelete?.let { person ->
        AlertDialog(
            onDismissRequest = { personToDelete = null },
            title = { Text("Delete this person?") },
            text = {
                Text(
                    "${person.fullName} will be deleted, with their reading history. " +
                        "The books they were reading stay in your library.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    People.remove(person.id)
                    personToDelete = null
                    openPersonId = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { personToDelete = null }) { Text("Cancel") }
            },
        )
    }
}

/**
 * Dialog with the first name and last name, to add or rename a person ([initial] = null for a new one).
 * The first name is required; the last name is optional (e.g. for the children of the family).
 */
@Composable
private fun PersonNameDialog(
    title: String,
    initial: Person?,
    onSave: (firstName: String, lastName: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var firstName by remember { mutableStateOf(initial?.firstName.orEmpty()) }
    var lastName by remember { mutableStateOf(initial?.lastName.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = firstName,
                    onValueChange = { firstName = it },
                    label = { Text("First name") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = lastName,
                    onValueChange = { lastName = it },
                    label = { Text("Last name (optional)") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(firstName, lastName) }, enabled = firstName.isNotBlank()) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
