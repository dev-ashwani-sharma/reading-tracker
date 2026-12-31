package com.readingtracker.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import java.time.*

@Composable
fun Screen(vm: MainViewModel, goal: Int) {
    val books by vm.books.collectAsStateWithLifecycle(emptyList())
    val sessions by vm.sessions.collectAsStateWithLifecycle(emptyList())
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(1000) } }
    val active = sessions.firstOrNull { it.endedAt == null }

    LazyColumn(
        Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (active != null) {
            item { Active(vm, active, books.firstOrNull { it.id == active.bookId }, now) }
        } else {
            item {
                val zone = ZoneId.systemDefault()
                val day = LocalDate.now(zone)
                val today = sessions.filter { Instant.ofEpochMilli(it.endedAt ?: now).atZone(zone).toLocalDate() == day }
                Text("Today", style = MaterialTheme.typography.headlineMedium)
                Text("${today.sumOf { it.activeMs(now) } / 60000} min · ${today.sumOf { it.pagesRead }} pages · ${today.size} sessions")
                val minutes = today.sumOf { it.activeMs(now) } / 60000
                LinearProgressIndicator(progress = { (minutes.toFloat() / goal).coerceAtMost(1f) }, modifier = Modifier.fillMaxWidth())
                Text("Goal $goal min · streak ${streaks(sessions.map { it.day(zone) }.toSet(), day).first} days")
            }
            if (books.isEmpty()) item { Text("Add your first book below.") }
            items(books, key = { it.id }) { book ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(book.title, style = MaterialTheme.typography.titleLarge)
                        Text("${book.author} · page ${book.currentPage} of ${book.totalPages}")
                        LinearProgressIndicator(
                            progress = { book.currentPage.toFloat() / book.totalPages },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(onClick = { vm.start(book) }) { Text("Start reading") }
                    }
                }
            }
            item { AddBook(vm::add) }
        }
    }
}

@Composable
private fun Active(vm: MainViewModel, s: Session, book: Book?, now: Long) {
    var end by rememberSaveable(s.id) { mutableStateOf("") }
    val page = end.toIntOrNull()
    val valid = page != null && book != null && page in s.startPage..book.totalPages
    val sec = s.activeMs(now) / 1000
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(book?.title ?: "", style = MaterialTheme.typography.headlineSmall)
        Text("%02d:%02d:%02d".format(sec / 3600, sec / 60 % 60, sec % 60), style = MaterialTheme.typography.displayLarge)
        Text("Started at page ${s.startPage}" + if (valid) " · ${page!! - s.startPage} pages read" else "")
        Field("Ending page", end, true) { end = it }
        OutlinedButton(onClick = { vm.togglePause(s) }) { Text(if (s.pausedAt == null) "Pause" else "Resume") }
        Button(onClick = { vm.finish(s, page!!) }, enabled = valid) { Text("Finish session") }
    }
}

@Composable
private fun AddBook(onAdd: (Book) -> Unit) {
    var title by rememberSaveable { mutableStateOf("") }
    var author by rememberSaveable { mutableStateOf("") }
    var total by rememberSaveable { mutableStateOf("") }
    var current by rememberSaveable { mutableStateOf("") }
    val t = total.toIntOrNull() ?: 0
    val c = if (current.isBlank()) 0 else current.toIntOrNull() ?: -1
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Add a book", style = MaterialTheme.typography.titleMedium)
        Field("Title", title) { title = it }
        Field("Author", author) { author = it }
        Field("Total pages", total, true) { total = it }
        Field("Current page (optional)", current, true) { current = it }
        Button(
            enabled = title.isNotBlank() && t > 0 && c in 0..t,
            onClick = {
                onAdd(Book(title = title.trim(), author = author.trim(), totalPages = t, currentPage = c))
                title = ""; author = ""; total = ""; current = ""
            }
        ) { Text("Add book") }
    }
}

@Composable
private fun Field(label: String, value: String, number: Boolean = false, onChange: (String) -> Unit) =
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Number else KeyboardType.Text)
    )
