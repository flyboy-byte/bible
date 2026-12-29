package com.flyboybyte.bible

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// Chapters read are records beside the thoughts, so progress saves and syncs with them.
const val READ = "Read"

private fun readId(book: Int, chapter: Int) = "$READ:$book:$chapter"

/** Every chapter ticked, with when. */
fun Model.chaptersRead(): Map<Pair<Int, Int>, Long> = thoughts.filter { !it.deleted && it.kind == READ }.associate { t ->
    val part = t.id.split(":")
    (part[1].toInt() to part[2].toInt()) to t.updated
}

fun Model.toggleRead(book: Int, chapter: Int) {
    val done = (book to chapter) in chaptersRead()
    put(Thought(id = readId(book, chapter), kind = READ, deleted = done))
}

/** The next chapters in order as they stood this morning, so ticking one does not pull in another. */
fun todaysReading(bible: Bible, read: Map<Pair<Int, Int>, Long>, perDay: Int): List<Pair<Int, Int>> {
    val morning = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    return bible.books.take(CANON).indices.asSequence()
        .flatMap { b -> bible.books[b].chapters.indices.asSequence().map { b to it } }
        .filter { (read[it] ?: morning) >= morning }
        .take(perDay).toList()
}

private val DAY = DateTimeFormatter.ofPattern("MMMM d, yyyy")

/** Set by platforms that can notify: takes the minutes of the day, none to stop. Null where they cannot. */
val LocalReminder = staticCompositionLocalOf<((List<Int>) -> Unit)?> { null }

private enum class View { TODAY, READING, OPTIONS, PAST }

@Composable
fun Daily(model: Model, bible: Bible) {
    var view by remember { mutableStateOf(View.TODAY) }
    val date = LocalDate.now()
    // Chosen once a day and kept; asked again when the records change (a new theme, a sync).
    val records = model.thoughts
    var picks by remember { mutableStateOf<Pair<Shown, Shown>?>(null) }
    LaunchedEffect(records, date, bible) {
        picks = withContext(Dispatchers.Default) { model.store.verse(date, 0) to model.store.reading(date, bible) }
        model.refresh()
    }
    if (view != View.TODAY) LocalBack.current { view = View.TODAY }
    val p = picks
    when {
        p == null -> Text("Choosing today's verse…", Modifier.padding(16.dp), color = Soft)
        view == View.READING -> LongReading(model, bible, p.second) { view = View.TODAY }
        view == View.OPTIONS -> DailyOptions(model) { view = View.TODAY }
        view == View.PAST -> Past(model, bible) { view = View.TODAY }
        else -> Today(model, bible, p.first, p.second) { view = it }
    }
}

@Composable
private fun Today(model: Model, bible: Bible, verse: Shown, reading: Shown, go: (View) -> Unit) {
    val read = model.chaptersRead()
    val perDay = model.prefs.perDay
    val total = bible.books.take(CANON).sumOf { it.chapters.size }
    val today = todaysReading(bible, read, perDay)
    var books by remember { mutableStateOf(false) }
    val size = model.prefs.textSize
    // Verses from later notifications today, under the first.
    val more = verseHistory(model.thoughts).filterKeys { it.first == LocalDate.now() && it.second in 1..9 }.entries.sortedBy { it.key.second }
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Heading("${verse.theme} · ${LocalDate.now().format(DAY)}")
            (listOf(verse) + more.map { it.value }).forEach { v ->
                Column(Modifier.fillMaxWidth().padding(bottom = 8.dp).border(1.dp, Line, Square).clickable { model.read(v.book, v.chapter, v.from) }.padding(14.dp)) {
                    Text(bible.words(v), fontSize = (size + 1).sp, lineHeight = ((size + 1) * 1.5f).sp)
                    Text(bible.reference(v), Modifier.padding(top = 8.dp), color = Accent, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
            Heading("Daily reading")
            val words = bible.verses(reading).sumOf { it.t.count { c -> c == ' ' } + 1 }
            LedgerRow(bible.reading(reading), "About ${(words / 200).coerceAtLeast(1)} minutes · ${reading.theme}") { go(View.READING) }
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BookButton("Themes and times", Modifier.weight(1f)) { go(View.OPTIONS) }
                BookButton("Past verses", Modifier.weight(1f)) { go(View.PAST) }
            }
            Heading("Through the Bible")
            if (today.isEmpty()) Text("You have read the whole Bible.", fontSize = 19.sp)
        }
        items(today) { (b, c) ->
            val done = (b to c) in read
            Column {
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${bible.books[b].name} ${c + 1}", Modifier.weight(1f).clickable { model.read(b, c) }.padding(vertical = 14.dp), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    BookButton(if (done) "✓ Read" else "Mark read", primary = done) { model.toggleRead(b, c) }
                }
                Rule()
            }
        }
        item {
            val left = total - read.keys.count { it.first < CANON }
            Spacer(Modifier.height(12.dp))
            Progress(total - left, total)
            Text("${total - left} of $total chapters · ${(total - left) * 100 / total}%", Modifier.padding(top = 6.dp), fontSize = 18.sp)
            listOf("Old Testament" to (0..38), "New Testament" to (39..65)).forEach { (name, range) ->
                val inRange = range.filter { it in bible.books.indices }
                val all = inRange.sumOf { bible.books[it].chapters.size }
                if (all > 0) Text("$name: ${read.keys.count { it.first in range }} of $all", color = Soft, fontSize = 16.sp)
            }
            Heading("Chapters a day")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                BookButton("−") { model.update(model.prefs.copy(perDay = (perDay - 1).coerceAtLeast(1))) }
                Text("$perDay", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                BookButton("+") { model.update(model.prefs.copy(perDay = (perDay + 1).coerceAtMost(12))) }
            }
            if (left > 0) {
                val finish = LocalDate.now().plusDays(((left + perDay - 1) / perDay - 1).toLong())
                Text("At this pace you finish on ${finish.format(DAY)}.", Modifier.padding(top = 6.dp), color = Soft, fontSize = 16.sp)
            }
            Spacer(Modifier.height(10.dp))
            BookButton(if (books) "Hide the books" else "Book by book", Modifier.fillMaxWidth()) { books = !books }
        }
        if (books) items(bible.books.take(CANON).indices.toList()) { b ->
            val chapters = bible.books[b].chapters.size
            val done = read.keys.count { it.first == b }
            Column(Modifier.clickable { model.read(b, (0 until chapters).firstOrNull { (b to it) !in read } ?: 0) }.padding(vertical = 8.dp)) {
                Text("${bible.books[b].name}  $done/$chapters", fontSize = 18.sp)
                Spacer(Modifier.height(4.dp))
                Progress(done, chapters)
            }
        }
    }
}

/** "Psalms 46", or with the verses when only part of a long chapter is read. */
private fun Bible.reading(s: Shown): String {
    val all = books[s.book].chapters[s.chapter]
    return "${books[s.book].name} ${s.chapter + 1}" + if (s.from == all.first().n && s.to == all.last().n) "" else ":${s.from}-${s.to}"
}

@Composable
private fun LongReading(model: Model, bible: Bible, reading: Shown, close: () -> Unit) {
    val size = model.prefs.textSize
    val done = (reading.book to reading.chapter) in model.chaptersRead()
    Column(Modifier.fillMaxSize()) {
        Title(bible.reading(reading))
        SelectionContainer(Modifier.weight(1f).pinchSteps { model.resize(it) }) {
            LazyColumn(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                item { Heading(reading.theme) }
                items(bible.verses(reading)) { v ->
                    Text(
                        "${v.n}  ${v.t}", Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(vertical = 4.dp),
                        fontSize = size.sp, lineHeight = (size * 1.5f).sp,
                    )
                }
            }
        }
        val whole = ':' !in bible.reading(reading)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Only a whole chapter counts toward reading through the Bible.
            if (whole) BookButton(if (done) "✓ Read" else "Mark read", Modifier.weight(1f), primary = true) { model.toggleRead(reading.book, reading.chapter) }
            else BookButton("Whole chapter", Modifier.weight(1f), primary = true) { model.read(reading.book, reading.chapter, reading.from) }
            BookButton("Back", onClick = close)
        }
    }
}

@Composable
private fun Past(model: Model, bible: Bible, close: () -> Unit) {
    val past = verseHistory(model.thoughts).entries.sortedWith(compareByDescending<Map.Entry<Pair<LocalDate, Int>, Shown>> { it.key.first }.thenBy { it.key.second })
    Column(Modifier.fillMaxSize()) {
        Title("Past verses")
        LazyColumn(Modifier.weight(1f)) {
            items(past) { (at, v) ->
                LedgerRow("${bible.reference(v)} · ${v.theme}", "${at.first.format(DAY)} — ${bible.words(v)}") { model.read(v.book, v.chapter, v.from) }
            }
        }
        BookButton("Back", Modifier.fillMaxWidth(), onClick = close)
    }
}

private fun clock(minutes: Int) = "${(minutes / 60 + 11) % 12 + 1}:${"%02d".format(minutes % 60)} ${if (minutes < 12 * 60) "AM" else "PM"}"

@Composable
private fun DailyOptions(model: Model, close: () -> Unit) {
    val remind = LocalReminder.current
    val prefs = model.prefs
    fun times(list: List<Int>) {
        model.update(model.prefs.copy(times = list))
        remind?.invoke(list)
    }
    /** A change to the rules applies from today. */
    fun rules(p: Prefs) {
        model.update(p)
        model.chooseAgain()
    }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (remind != null) {
            item {
                Heading("Verse notifications")
                if (prefs.times.isEmpty()) Text("Off.", color = Soft, fontSize = 17.sp)
            }
            items(prefs.times.indices.toList()) { i ->
                val at = prefs.times[i]
                fun move(by: Int) = times(prefs.times.toMutableList().also { it[i] = (at + by + 24 * 60) % (24 * 60) })
                Column {
                    Text(clock(at), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BookButton("−1h") { move(-60) }
                        BookButton("+1h") { move(60) }
                        BookButton("−5m") { move(-5) }
                        BookButton("+5m") { move(5) }
                        BookButton("✕") { times(prefs.times.filterIndexed { n, _ -> n != i }) }
                    }
                }
            }
            if (prefs.times.size < 6) item {
                BookButton("Add a time", Modifier.fillMaxWidth()) { times(prefs.times + if (prefs.times.isEmpty()) 7 * 60 else (prefs.times.last() + 5 * 60) % (24 * 60)) }
            }
        }
        item {
            Heading("Days on one theme")
            Tabs(listOf("1", "2", "4", "7", "14"), "${prefs.stay}") { rules(model.prefs.copy(stay = it.toInt())) }
            Heading("From")
            Tabs(listOf("Both", "Old", "New"), prefs.testament) { rules(model.prefs.copy(testament = it)) }
            Heading("Themes")
            Text("Ticked themes take turns. “Stay” holds one until you let it wander again.", color = Soft, fontSize = 16.sp)
        }
        items(THEMES) { theme ->
            val on = theme !in prefs.themesOff
            val pinned = prefs.pinned == theme
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BookButton((if (on) "✓  " else "     ") + theme, Modifier.weight(1f)) {
                    rules(model.prefs.copy(themesOff = if (on) prefs.themesOff + theme else prefs.themesOff - theme, pinned = if (pinned) "" else prefs.pinned))
                }
                BookButton("Stay", primary = pinned) {
                    rules(model.prefs.copy(pinned = if (pinned) "" else theme, themesOff = prefs.themesOff - theme))
                }
            }
        }
        item { BookButton("Back", Modifier.fillMaxWidth(), onClick = close) }
    }
}

/** A ruled box filled with ink as far as you have got. */
@Composable
private fun Progress(done: Int, total: Int) {
    Box(Modifier.fillMaxWidth().height(14.dp).border(1.dp, Ink, Square)) {
        Box(Modifier.fillMaxWidth((done.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f)).fillMaxHeight().background(Ink, Square))
    }
}
