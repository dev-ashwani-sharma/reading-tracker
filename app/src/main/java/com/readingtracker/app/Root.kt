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
    var goal by remember { mutableIntStateOf(prefs.getInt("goal", 30)) }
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
                1 -> Stats(vm, goal) { goal = it; prefs.edit().putInt("goal", it).apply() }
                else -> History(vm)
            }
        }
    }
}

@Composable
private fun Stats(vm: MainViewModel, goal: Int, setGoal: (Int) -> Unit) {
    val sessions by vm.sessions.collectAsStateWithLifecycle(emptyList())
    val books by vm.books.collectAsStateWithLifecycle(emptyList())
    var period by rememberSaveable { mutableStateOf("Week") }
    var monthsBack by rememberSaveable { mutableIntStateOf(0) }
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val from = when (period) {
        "Week" -> today.minusDays(today.dayOfWeek.value - 1L)
        "Month" -> today.withDayOfMonth(1)
        "Year" -> today.withDayOfYear(1)
        else -> today
    }
    val s = summary(sessions, from, today, zone)
    val elapsed = today.toEpochDay() - from.toEpochDay() + 1
    val (current, longest) = streaks(sessions.filter { it.endedAt != null }.map { it.day(zone) }.toSet(), today)
    val all = summary(sessions, LocalDate.of(1970, 1, 1), today, zone)
    val context = LocalContext.current
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) context.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter()?.use { out ->
            out.appendLine("date,book,minutes,start_page,end_page")
            sessions.filter { it.endedAt != null }.forEach { x ->
                val title = books.firstOrNull { it.id == x.bookId }?.title.orEmpty().replace("\"", "\"\"")
                out.appendLine("${x.day(zone)},\"$title\",${x.activeMs(0) / 60000},${x.startPage},${x.endPage}")
            }
        }
    }
    LazyColumn(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Today", "Week", "Month", "Year").forEach {
                    FilterChip(period == it, { period = it }, { Text(it) })
                }
            }
            Text("${s.minutes} min · ${s.pages} pages", style = MaterialTheme.typography.headlineMedium)
            Text("${s.sessions} sessions · ${s.days} reading days · ${s.minutes / elapsed} min/day average")
            Text("Streak: $current days (longest $longest)")
        }
        item {
            Text("Last 7 days", style = MaterialTheme.typography.titleMedium)
            val week = (6 downTo 0).map { today.minusDays(it.toLong()) }
                .map { it to summary(sessions, it, it, zone).minutes }
            val max = maxOf(1L, week.maxOf { it.second })
            week.forEach { (day, min) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(day.dayOfWeek.name.take(3), Modifier.width(48.dp))
                    Box(Modifier.weight(1f)) {
                        Box(Modifier.fillMaxWidth(min.toFloat() / max).height(14.dp)
                            .background(MaterialTheme.colorScheme.primary))
                    }
                    Text("$min m", Modifier.width(56.dp).padding(start = 8.dp))
                }
            }
        }
        item {
            val month = YearMonth.from(today).minusMonths(monthsBack.toLong())
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton({ monthsBack++ }) { Text("‹") }
                Text("${month.month.name} ${month.year}")
                TextButton({ monthsBack-- }, enabled = monthsBack > 0) { Text("›") }
            }
            val blanks = month.atDay(1).dayOfWeek.value - 1
            val cells = List(blanks) { 0 } + (1..month.lengthOfMonth())
            cells.chunked(7).forEach { row ->
                Row {
                    (row + List(7 - row.size) { 0 }).forEach { d ->
                        val min = if (d == 0) 0L else summary(sessions, month.atDay(d), month.atDay(d), zone).minutes
                        val shade = if (min == 0L) 0f else (min.toFloat() / goal).coerceIn(0.2f, 1f) * 0.5f
                        Box(Modifier.weight(1f).height(40.dp).padding(2.dp)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = shade)),
                            contentAlignment = Alignment.Center) { if (d > 0) Text("$d") }
                    }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Daily goal: $goal min", Modifier.weight(1f))
                TextButton({ setGoal(goal - 5) }, enabled = goal > 5) { Text("−5") }
                TextButton({ setGoal(goal + 5) }) { Text("+5") }
            }
            Text("Achievements", style = MaterialTheme.typography.titleMedium)
            listOf("First session" to (all.sessions >= 1), "100 pages" to (all.pages >= 100),
                "1,000 pages" to (all.pages >= 1000), "7-day streak" to (longest >= 7),
                "30-day streak" to (longest >= 30), "100 hours" to (all.minutes >= 6000)
            ).forEach { (name, done) -> Text((if (done) "🏆 " else "🔒 ") + name) }
            Button({ export.launch("reading-sessions.csv") }) { Text("Export CSV") }
        }
    }
}

@Composable
private fun History(vm: MainViewModel) {
    val sessions by vm.sessions.collectAsStateWithLifecycle(emptyList())
    val books by vm.books.collectAsStateWithLifecycle(emptyList())
    var editing by remember { mutableStateOf<Session?>(null) }
    val zone = ZoneId.systemDefault()
    LazyColumn(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Button(enabled = books.isNotEmpty(), onClick = {
                editing = Session(bookId = books[0].id, startedAt = System.currentTimeMillis(), startPage = books[0].currentPage)
            }) { Text("Add past session") }
        }
        items(sessions.filter { it.endedAt != null }, key = { it.id }) { x ->
            Card(onClick = { editing = x }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(books.firstOrNull { it.id == x.bookId }?.title.orEmpty())
                    Text("${x.day(zone)} · ${x.activeMs(0) / 60000} min · pages ${x.startPage}–${x.endPage}")
                }
            }
        }
    }
    editing?.let { SessionDialog(vm, it, books) { editing = null } }
}

@Composable
private fun SessionDialog(vm: MainViewModel, x: Session, books: List<Book>, close: () -> Unit) {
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
