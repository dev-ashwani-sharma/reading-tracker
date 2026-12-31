package com.readingtracker.app

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import java.time.*

@Composable
fun Cover(title: String, url: String?) {
    Box(Modifier.size(56.dp, 84.dp).background(MaterialTheme.colorScheme.secondaryContainer), Alignment.Center) {
        Text(title.take(1).uppercase(), style = MaterialTheme.typography.headlineSmall)
        AsyncImage(url, contentDescription = null, modifier = Modifier.fillMaxSize())
    }
}

@Composable
fun Ring(progress: Float, label: String) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), label = "ring")
    Box(Modifier.fillMaxWidth(), Alignment.Center) {
        CircularProgressIndicator(progress = { p }, modifier = Modifier.size(200.dp), strokeWidth = 14.dp,
            trackColor = MaterialTheme.colorScheme.surfaceVariant)
        Text(label, style = MaterialTheme.typography.headlineLarge)
    }
}

@Composable
fun Users(vm: MainViewModel) {
    val profiles by vm.profiles.collectAsStateWithLifecycle(emptyList())
    var name by rememberSaveable { mutableStateOf("") }
    LazyColumn(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Who’s reading?", style = MaterialTheme.typography.displaySmall) }
        items(profiles) { p ->
            ElevatedCard(onClick = { vm.select(p.id) }, modifier = Modifier.fillMaxWidth()) {
                Text("📖  ${p.name}", Modifier.padding(20.dp), style = MaterialTheme.typography.titleLarge)
            }
        }
        item {
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("New reader’s name") }, singleLine = true)
            Button(onClick = { vm.addProfile(name.trim()); name = "" }, enabled = name.isNotBlank()) { Text("Add reader") }
        }
    }
}

@Composable
fun Screen(vm: MainViewModel, goal: Int) {
    val books by vm.books.collectAsStateWithLifecycle(emptyList())
    val sessions by vm.sessions.collectAsStateWithLifecycle(emptyList())
    val profiles by vm.profiles.collectAsStateWithLifecycle(emptyList())
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var adding by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(1000) } }
    val active = sessions.firstOrNull { it.endedAt == null }
    val zone = ZoneId.systemDefault()
    val day = LocalDate.now(zone)

    LazyColumn(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (active != null) item {
            val book = books.firstOrNull { it.id == active.bookId }
            var end by rememberSaveable(active.id) { mutableStateOf("") }
            val page = end.toIntOrNull()
            val valid = page != null && book != null && page in active.startPage..book.totalPages
            val sec = active.activeMs(now) / 1000
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (book != null) Cover(book.title, book.coverUrl)
                Text(book?.title.orEmpty(), style = MaterialTheme.typography.titleLarge)
                Ring((sec % 60) / 60f, "%02d:%02d:%02d".format(sec / 3600, sec / 60 % 60, sec % 60))
                Text("Started at page ${active.startPage}" + if (valid) ", ${page!! - active.startPage} pages read" else "")
                OutlinedTextField(end, { end = it }, label = { Text("Ending page") }, singleLine = true)
                FilledTonalButton(onClick = { vm.togglePause(active) }) { Text(if (active.pausedAt == null) "Pause" else "Resume") }
                Button(onClick = { vm.finish(active, page!!) }, enabled = valid) { Text("Finish session") }
            }
        } else {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Hi, ${profiles.firstOrNull { it.id == vm.profile.value }?.name.orEmpty()}",
                        Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
                    TextButton(onClick = { vm.select(null) }) { Text("Switch reader") }
                }
                val today = sessions.filter { it.day(zone) == day }
                val minutes = today.sumOf { it.activeMs(now) } / 60000
                Ring(minutes.toFloat() / goal, "$minutes / $goal min")
                Text("🔥 ${streaks(sessions.map { it.day(zone) }.toSet(), day).first} day streak, ${today.sumOf { it.pagesRead }} pages today",
                    Modifier.padding(top = 12.dp))
            }
            item { Button(onClick = { adding = true }) { Text("Add book") } }
            items(books, key = { it.id }) { book ->
                ElevatedCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Cover(book.title, book.coverUrl)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(book.title, style = MaterialTheme.typography.titleMedium)
                            Text("${book.author}, page ${book.currentPage} of ${book.totalPages}")
                            LinearProgressIndicator(progress = { book.currentPage.toFloat() / book.totalPages }, modifier = Modifier.fillMaxWidth())
                            Button(onClick = { vm.start(book) }) { Text("Start reading") }
                        }
                    }
                }
            }
        }
    }
    if (adding) AddBook(vm) { adding = false }
}
