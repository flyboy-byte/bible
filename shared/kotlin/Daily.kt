package com.flyboybyte.bible

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// The daily verse idea and its list of references come from Bible Notify (GPL-3.0),
// https://github.com/BibleNotify/BibleNotify. The words come from whatever translation is chosen.
val DAILY_VERSES: List<Link.Passage> by lazy {
    Library::class.java.getResourceAsStream("/daily/verses.txt")!!.bufferedReader().readLines()
        .mapNotNull { findLinks(it).firstOrNull()?.link as? Link.Passage }
}

/** The same verse on every device for a given date. */
fun dailyVerse(date: LocalDate = LocalDate.now()): Link.Passage =
    DAILY_VERSES[((date.toEpochDay() * 67) % DAILY_VERSES.size).toInt()]

fun Bible.reference(p: Link.Passage) = "${books[p.book].name} ${p.chapter + 1}:${p.verse}"

fun Bible.words(p: Link.Passage) = books.getOrNull(p.book)?.chapters?.getOrNull(p.chapter)?.firstOrNull { it.n == p.verse }?.t.orEmpty()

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
    return bible.books.indices.asSequence()
        .flatMap { b -> bible.books[b].chapters.indices.asSequence().map { b to it } }
        .filter { (read[it] ?: morning) >= morning }
        .take(perDay).toList()
}

private val DAY = DateTimeFormatter.ofPattern("MMMM d, yyyy")

/** Set by platforms that can notify: takes the minute of the day, or -1 to stop. Null where they cannot. */
val LocalReminder = staticCompositionLocalOf<((Int) -> Unit)?> { null }

@Composable
fun Daily(model: Model, bible: Bible) {
    val read = model.chaptersRead()
    val perDay = model.prefs.perDay
    val total = bible.books.sumOf { it.chapters.size }
    val today = todaysReading(bible, read, perDay)
    val remind = LocalReminder.current
    var books by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            val v = dailyVerse()
            Heading("Verse for ${LocalDate.now().format(DAY)}")
            Column(Modifier.fillMaxWidth().border(1.dp, Line, Square).clickable { model.read(v.book, v.chapter, v.verse) }.padding(14.dp)) {
                Text(bible.words(v), fontSize = (model.prefs.textSize + 1).sp, lineHeight = ((model.prefs.textSize + 1) * 1.5f).sp)
                Text(bible.reference(v), Modifier.padding(top = 8.dp), color = Accent, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            Heading("Today's reading")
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
            val left = total - read.size
            Heading("The whole Bible")
            Progress(read.size, total)
            Text("${read.size} of $total chapters · ${read.size * 100 / total}%", Modifier.padding(top = 6.dp), fontSize = 18.sp)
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
            if (remind != null) Reminder(model, remind)
            Spacer(Modifier.height(10.dp))
            BookButton(if (books) "Hide the books" else "Book by book", Modifier.fillMaxWidth()) { books = !books }
        }
        if (books) items(bible.books.indices.toList()) { b ->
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

/** A ruled box filled with ink as far as you have got. */
@Composable
private fun Progress(done: Int, total: Int) {
    Box(Modifier.fillMaxWidth().height(14.dp).border(1.dp, Ink, Square)) {
        Box(Modifier.fillMaxWidth((done.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f)).fillMaxHeight().background(Ink, Square))
    }
}

@Composable
private fun Reminder(model: Model, remind: (Int) -> Unit) {
    val at = model.prefs.remindAt
    fun set(minutes: Int) {
        model.update(model.prefs.copy(remindAt = minutes))
        remind(minutes)
    }
    Heading("Verse notification")
    if (at < 0) {
        BookButton("Notify me each day", Modifier.fillMaxWidth()) { set(7 * 60) }
    } else {
        val hour = at / 60
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            BookButton("−") { set((at + 24 * 60 - 30) % (24 * 60)) }
            Text("${(hour + 11) % 12 + 1}:${"%02d".format(at % 60)} ${if (hour < 12) "AM" else "PM"}", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            BookButton("+") { set((at + 30) % (24 * 60)) }
            BookButton("Off") { set(-1) }
        }
    }
}
