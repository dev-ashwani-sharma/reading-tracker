package com.readingtracker.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.*

@Composable
fun Stats(vm: MainViewModel, goal: Int, setGoal: (Int) -> Unit) {
    val sessions by vm.sessions.collectAsStateWithLifecycle(emptyList())
    val books by vm.books.collectAsStateWithLifecycle(emptyList())
    var period by rememberSaveable { mutableStateOf("Week") }
    var back by rememberSaveable { mutableIntStateOf(0) }
    var pages by rememberSaveable { mutableStateOf(false) }
    var picked by remember(period, back) { mutableStateOf<Pair<LocalDate, LocalDate>?>(null) }
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    fun startOf(n: Long) = when (period) {
        "Week" -> today.minusDays(today.dayOfWeek.value - 1L).minusWeeks(n)
        "Month" -> today.withDayOfMonth(1).minusMonths(n)
        else -> today.withDayOfYear(1).minusYears(n)
    }
    val from = startOf(back.toLong())
    val last = if (back == 0) today else startOf(back - 1L).minusDays(1)
    val total = summary(sessions, from, last, zone)
    val prevFrom = startOf(back + 1L)
    val prevTo = if (back > 0) from.minusDays(1)
        else minOf(prevFrom.plusDays(today.toEpochDay() - from.toEpochDay()), from.minusDays(1))
    val before = summary(sessions, prevFrom, prevTo, zone)
    val bars = when (period) {
        "Week" -> (0L..6L).map { from.plusDays(it) }.map { it to it }
        "Month" -> (0 until from.lengthOfMonth()).map { from.plusDays(it.toLong()) }.map { it to it }
        else -> (0L..11L).map { from.plusMonths(it) }.map { it to it.plusMonths(1).minusDays(1) }
    }
    fun value(s: Summary) = if (pages) s.pages.toLong() else s.minutes
    val unit = if (pages) "pages" else "min"
    val values = bars.map { value(summary(sessions, it.first, it.second, zone)) }
    val max = maxOf(1L, values.maxOrNull() ?: 0L)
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
    LazyColumn(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Week", "Month", "Year").forEach { FilterChip(period == it, { period = it; back = 0 }, { Text(it) }) }
                FilterChip(pages, { pages = !pages }, { Text("Show pages") })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton({ back++ }) { Text("‹") }
                Text("$from to $last", Modifier.weight(1f))
                TextButton({ back-- }, enabled = back > 0) { Text("›") }
            }
            Text("${value(total)} $unit", style = MaterialTheme.typography.displayMedium)
            val diff = value(total) - value(before)
            Text("${if (diff >= 0) "▲" else "▼"} ${kotlin.math.abs(diff)} $unit compared with the previous ${period.lowercase()}")
        }
        item {
            ElevatedCard(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(8.dp).height(180.dp), verticalAlignment = Alignment.Bottom) {
                    bars.forEachIndexed { i, bar ->
                        Column(Modifier.weight(1f).fillMaxHeight().clickable { picked = bar }.padding(horizontal = 1.dp),
                            verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
                            val hit = !pages && period != "Year" && values[i] >= goal
                            Box(Modifier.fillMaxWidth(0.7f).height((150 * values[i] / max).toInt().coerceAtLeast(3).dp)
                                .background(if (picked == bar || hit) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary))
                            Text(when (period) {
                                "Week" -> bar.first.dayOfWeek.name.take(1)
                                "Month" -> if (i % 7 == 0) "${i + 1}" else ""
                                else -> bar.first.month.name.take(1)
                            }, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
            val p = picked
            if (p == null) Text("Tap a bar for details") else {
                val s = summary(sessions, p.first, p.second, zone)
                Text("${p.first}: ${s.minutes} min, ${s.pages} pages, ${s.sessions} sessions")
            }
        }
        item {
            val days = sessions.filter { it.endedAt != null }.map { it.day(zone) }.toSet()
            val (current, longest) = streaks(days, today)
            val all = summary(sessions, LocalDate.of(1970, 1, 1), today, zone)
            Text("🔥 Streak $current days, best $longest", style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Daily goal: $goal min", Modifier.weight(1f))
                TextButton({ setGoal(goal - 5) }, enabled = goal > 5) { Text("−5") }
                TextButton({ setGoal(goal + 5) }) { Text("+5") }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("First session" to (all.sessions >= 1), "100 pages" to (all.pages >= 100),
                    "1,000 pages" to (all.pages >= 1000), "7-day streak" to (longest >= 7),
                    "30-day streak" to (longest >= 30), "100 hours" to (all.minutes >= 6000))) { (name, done) ->
                    ElevatedCard { Text((if (done) "🏆\n" else "🔒\n") + name, Modifier.padding(16.dp)) }
                }
            }
            OutlinedButton({ export.launch("reading-sessions.csv") }) { Text("Export CSV") }
        }
    }
}

@Composable
fun History(vm: MainViewModel) {
    val sessions by vm.sessions.collectAsStateWithLifecycle(emptyList())
    val books by vm.books.collectAsStateWithLifecycle(emptyList())
    var editing by remember { mutableStateOf<Session?>(null) }
    var filter by rememberSaveable { mutableLongStateOf(0L) }
    val zone = ZoneId.systemDefault()
    val groups = sessions.filter { it.endedAt != null && (filter == 0L || it.bookId == filter) }
        .sortedByDescending { it.endedAt }.groupBy { it.day(zone) }
    LazyColumn(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FilterChip(filter == 0L, { filter = 0L }, { Text("All books") }) }
                items(books) { b -> FilterChip(filter == b.id, { filter = b.id }, { Text(b.title) }) }
            }
            Button(enabled = books.isNotEmpty(), onClick = {
                editing = Session(bookId = books[0].id, startedAt = System.currentTimeMillis(), startPage = books[0].currentPage)
            }) { Text("Add past session") }
            if (groups.isEmpty()) Text("Finished sessions appear here.")
        }
        groups.forEach { (day, list) ->
            item { Text("$day, ${list.sumOf { it.activeMs(0) } / 60000} min", style = MaterialTheme.typography.titleMedium) }
            items(list, key = { it.id }) { x ->
                val book = books.firstOrNull { it.id == x.bookId }
                ElevatedCard(onClick = { editing = x }, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Cover(book?.title.orEmpty(), book?.coverUrl)
                        Column {
                            Text(book?.title.orEmpty(), style = MaterialTheme.typography.titleSmall)
                            Text("${x.activeMs(0) / 60000} min, pages ${x.startPage}–${x.endPage}")
                            Text("Tap to edit", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
    editing?.let { SessionDialog(vm, it, books) { editing = null } }
}
