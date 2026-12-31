package com.readingtracker.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.JSONObject
import java.net.*

data class Suggestion(val title: String, val author: String, val pages: Int, val cover: String?)

private suspend fun search(query: String): List<Suggestion> = withContext(Dispatchers.IO) {
    val url = "https://openlibrary.org/search.json?limit=5&fields=title,author_name,number_of_pages_median,cover_i&q=" +
        URLEncoder.encode(query, "UTF-8")
    val c = URL(url).openConnection() as HttpURLConnection
    c.connectTimeout = 8000
    c.readTimeout = 8000
    c.setRequestProperty("User-Agent", "ReadingTracker/0.3")
    try {
        val docs = JSONObject(c.inputStream.bufferedReader().use { it.readText() }).getJSONArray("docs")
        List(docs.length()) { i ->
            val d = docs.getJSONObject(i)
            val cover = d.optInt("cover_i")
            Suggestion(d.optString("title"), d.optJSONArray("author_name")?.optString(0).orEmpty(),
                d.optInt("number_of_pages_median"),
                if (cover > 0) "https://covers.openlibrary.org/b/id/$cover-M.jpg" else null)
        }
    } finally { c.disconnect() }
}

@Composable
fun AddBook(vm: MainViewModel, close: () -> Unit) {
    var title by rememberSaveable { mutableStateOf("") }
    var author by rememberSaveable { mutableStateOf("") }
    var total by rememberSaveable { mutableStateOf("") }
    var cover by rememberSaveable { mutableStateOf<String?>(null) }
    var started by rememberSaveable { mutableStateOf(false) }
    var current by rememberSaveable { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf(emptyList<Suggestion>()) }
    var status by remember { mutableStateOf("") }
    LaunchedEffect(query) {
        results = emptyList(); status = ""
        if (query.trim().length < 3) return@LaunchedEffect
        delay(500)
        status = "Searching…"
        try {
            results = search(query)
            status = if (results.isEmpty()) "No matches. Type the details below." else ""
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { status = "Couldn’t search. Type the details below." }
    }
    val t = total.toIntOrNull() ?: 0
    val c = if (started) current.toIntOrNull() ?: -1 else 0
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Add book") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(title, { title = it; query = it; cover = null }, label = { Text("Book name") })
                if (status.isNotEmpty()) Text(status)
                results.forEach { s ->
                    Row(Modifier.fillMaxWidth().clickable {
                        title = s.title; author = s.author; cover = s.cover
                        total = if (s.pages > 0) s.pages.toString() else ""
                        query = ""
                    }.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Cover(s.title, s.cover)
                        Text("${s.title}\n${s.author}" + if (s.pages > 0) "\n${s.pages} pages" else "")
                    }
                }
                OutlinedTextField(author, { author = it }, label = { Text("Author") })
                OutlinedTextField(total, { total = it }, label = { Text("Total pages (check your edition)") })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!started, { started = false }, { Text("Starting fresh") })
                    FilterChip(started, { started = true }, { Text("Already started") })
                }
                if (started) OutlinedTextField(current, { current = it }, label = { Text("Last page you read") })
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank() && t > 0 && c in 0..t, onClick = {
                vm.add(Book(title = title.trim(), author = author.trim(), totalPages = t, currentPage = c, coverUrl = cover))
                close()
            }) { Text("Add book") }
        },
        dismissButton = { TextButton(close) { Text("Cancel") } }
    )
}
