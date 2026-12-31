package com.readingtracker.app

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Root(vm: MainViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    val profile by vm.profile.collectAsStateWithLifecycle()
    var goal by remember(profile) { mutableIntStateOf(prefs.getInt("goal_$profile", 30)) }
    if (profile == null) {
        Surface { Users(vm) }
        return
    }
    Scaffold(bottomBar = {
        NavigationBar {
            listOf("Home" to "🏠", "Stats" to "📊", "History" to "🕘").forEachIndexed { i, (name, icon) ->
                NavigationBarItem(tab == i, { tab = i }, { Text(icon) }, label = { Text(name) })
            }
        }
    }) { inner ->
        Box(Modifier.padding(inner).consumeWindowInsets(inner)) {
            when (tab) {
                0 -> Screen(vm, goal)
                1 -> Stats(vm, goal) { goal = it; prefs.edit().putInt("goal_$profile", it).apply() }
                else -> History(vm)
            }
        }
    }
}

@Composable
fun SessionDialog(vm: MainViewModel, x: Session, books: List<Book>, close: () -> Unit) {
    val zone = ZoneId.systemDefault()
    val oldMinutes = x.activeMs(x.startedAt) / 60000
    var bookId by remember { mutableLongStateOf(x.bookId) }
    var date by remember { mutableStateOf(x.day(zone).toString()) }
    var minutes by remember { mutableStateOf(if (x.id == 0L) "" else oldMinutes.toString()) }
    var start by remember { mutableStateOf(x.startPage.toString()) }
    var end by remember { mutableStateOf(x.endPage?.toString().orEmpty()) }
    var confirmDelete by remember { mutableStateOf(false) }
    val book = books.firstOrNull { it.id == bookId }
    val d = runCatching { LocalDate.parse(date) }.getOrNull()?.takeIf { it <= LocalDate.now(zone) }
    val m = minutes.toLongOrNull()?.takeIf { it in 0..1440 }
    val a = start.toIntOrNull()
    val b = end.toIntOrNull()
    val valid = book != null && d != null && m != null && a != null && b != null && a >= 0 && b in a..book.totalPages
    AlertDialog(
        onDismissRequest = close,
        title = { Text(if (x.id == 0L) "Add session" else "Edit session") },
        text = {
            Column {
                TextButton(enabled = x.id == 0L, onClick = {
                    bookId = books[(books.indexOfFirst { it.id == bookId } + 1) % books.size].id
                }) { Text("Book: ${book?.title}" + if (x.id == 0L) " (tap to change)" else "") }
                OutlinedTextField(date, { date = it }, label = { Text("Date (YYYY-MM-DD)") })
                OutlinedTextField(minutes, { minutes = it }, label = { Text("Minutes") })
                OutlinedTextField(start, { start = it }, label = { Text("Start page") })
                OutlinedTextField(end, { end = it }, label = { Text("End page") })
                if (x.id != 0L) TextButton({
                    if (confirmDelete) { vm.delete(x); close() } else confirmDelete = true
                }) { Text(if (confirmDelete) "Tap again to delete" else "Delete") }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                val unchanged = x.id != 0L && d == x.day(zone) && m == oldMinutes
                var saved = x.copy(bookId = bookId, startPage = a!!, endPage = b!!)
                if (!unchanged) {
                    val length = m!! * 60000 + x.pausedMs
                    val noon = d!!.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
                    val began = minOf(noon, System.currentTimeMillis() - length)
                    saved = saved.copy(startedAt = began, endedAt = began + length, pausedAt = null)
                }
                vm.save(saved); close()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(close) { Text("Cancel") } }
    )
}
