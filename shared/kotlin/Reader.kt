package com.flyboybyte.bible

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Page { READ, BOOKS, CHAPTERS, SEARCH, OPTIONS, MARKS }

/** One chapter on or back, running into the next book. */
fun Model.turn(bible: Bible, step: Int) {
    val b = prefs.book.coerceIn(bible.books.indices)
    val c = prefs.chapter.coerceIn(bible.books[b].chapters.indices) + step
    when {
        c in bible.books[b].chapters.indices -> read(b, c)
        c < 0 && b > 0 -> read(b - 1, bible.books[b - 1].chapters.lastIndex)
        c > 0 && b < bible.books.lastIndex -> read(b + 1, 0)
    }
}

fun Model.resize(step: Int) = update(prefs.copy(textSize = (prefs.textSize + 2 * step).coerceIn(15, 31)))

@Composable
fun BibleSide(model: Model) {
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.padding(top = 8.dp)) { Tabs(listOf("Read", "Daily", "Class"), model.bibleTab) { model.bibleTab = it } }
        // Loading a whole translation takes a moment on a phone, so it happens off the screen's thread.
        val bible by produceState<Bible?>(null, model.prefs.translation) {
            value = withContext(Dispatchers.Default) { model.library.load(model.prefs.translation) }
        }
        val b = bible
        if (b == null) Text("Opening…", Modifier.padding(16.dp), color = Soft)
        else when (model.bibleTab) {
            "Read" -> Reader(model, b)
            "Daily" -> Daily(model, b)
            else -> ClassWork(model, b)
        }
    }
}

@Composable
private fun Reader(model: Model, bible: Bible) {
    var tapped by remember { mutableStateOf(0L) }
    val clipboard = LocalClipboardManager.current
    var pickedBook by remember { mutableStateOf(0) }
    val prefs = model.prefs
    val bookIndex = prefs.book.coerceIn(bible.books.indices)
    val book = bible.books[bookIndex]
    val chapter = prefs.chapter.coerceIn(book.chapters.indices)

    fun go(b: Int, c: Int, verse: Int = 0) {
        model.read(b, c, verse)
    }
    if (model.page != Page.READ) LocalBack.current { model.page = Page.READ }

    when (model.page) {
        Page.READ -> Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BookButton("${book.name} ${chapter + 1}", Modifier.weight(1f)) { model.page = Page.BOOKS }
                BookButton("Find") { model.page = Page.SEARCH }
                BookButton("★") { model.page = Page.MARKS }
                BookButton(prefs.translation.removePrefix("own-").take(5).uppercase()) { model.page = Page.OPTIONS }
            }
            DoubleRule()
            val verses = book.chapters[chapter]
            val list = rememberLazyListState()
            LaunchedEffect(bookIndex, chapter, model.targetVerse) {
                list.scrollToItem(verses.indexOfFirst { it.n == model.targetVerse }.coerceAtLeast(0))
            }
            var picked by remember(bookIndex, chapter) { mutableStateOf<Int?>(null) }
            SelectionContainer(
                Modifier.weight(1f).swipePages { model.turn(bible, it) }.pinchSteps { model.resize(it) },
            ) {
                LazyColumn(Modifier.fillMaxSize(), state = list, horizontalAlignment = Alignment.CenterHorizontally) {
                    items(verses) { v ->
                        val accent = Accent
                        val place = Place(bookIndex, chapter, v.n)
                        val favorite = model.marked(FAVORITE, place)
                        val bookmarked = model.marked(BOOKMARK, place)
                        Text(
                            buildAnnotatedString {
                                withStyle(SpanStyle(color = accent, fontSize = (prefs.textSize - 5).sp, fontWeight = FontWeight.Bold)) { append("${v.n}  ") }
                                append(v.t)
                                if (favorite) withStyle(SpanStyle(color = accent)) { append("  ★") }
                                if (bookmarked) withStyle(SpanStyle(color = accent)) { append("  ❧") }
                            },
                            // A narrow measure, like a printed column.
                            Modifier.widthIn(max = 640.dp).fillMaxWidth()
                                .background(if (picked == v.n) Line.copy(alpha = 0.3f) else Color.Transparent)
                                .clickable {
                                    // Told apart by hand: waiting to see if a second tap comes would make every tap feel slow.
                                    val now = System.currentTimeMillis()
                                    if (picked == v.n && now - tapped < 350) {
                                        model.toggle(FAVORITE, place)
                                    } else {
                                        picked = if (picked == v.n) null else v.n
                                    }
                                    tapped = now
                                }.padding(vertical = 4.dp),
                            fontSize = prefs.textSize.sp, lineHeight = (prefs.textSize * 1.5f).sp,
                        )
                    }
                    item {
                        val done = (bookIndex to chapter) in model.chaptersRead()
                        BookButton(if (done) "✓ Chapter read" else "Mark chapter read", Modifier.padding(vertical = 12.dp), primary = done) {
                            model.toggleRead(bookIndex, chapter)
                        }
                    }
                }
            }
            val verse = picked
            if (verse != null) {
                val place = Place(bookIndex, chapter, verse)
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BookButton("★ Favorite", Modifier.weight(1f), primary = model.marked(FAVORITE, place)) { model.toggle(FAVORITE, place) }
                    BookButton("❧ Bookmark", Modifier.weight(1f), primary = model.marked(BOOKMARK, place)) { model.toggle(BOOKMARK, place) }
                }
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BookButton("Copy", Modifier.weight(1f)) {
                        val words = verses.firstOrNull { it.n == verse }?.t.orEmpty()
                        clipboard.setText(AnnotatedString("$words\n${book.name} ${chapter + 1}:$verse (${prefs.translation.removePrefix("own-").uppercase()})"))
                        picked = null
                    }
                    val drafting = model.draft != null
                    BookButton(if (drafting) "Add to draft" else "Write a thought", Modifier.weight(1f)) {
                        val reference = "${book.name} ${chapter + 1}:$verse"
                        val d = model.draft
                        // A draft already open takes the reference where the cursor was; it is never replaced.
                        if (d == null) model.write(Thought(body = "$reference\n"))
                        else {
                            model.keep(d.insert(reference))
                            model.side = "Thoughts"
                        }
                        picked = null
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BookButton("‹ Before", Modifier.weight(1f)) { model.turn(bible, -1) }
                BookButton("Next ›", Modifier.weight(1f)) { model.turn(bible, 1) }
            }
        }

        Page.BOOKS -> LazyColumn(Modifier.fillMaxSize()) {
            items(bible.books.size) { i ->
                LedgerRow(bible.books[i].name) { pickedBook = i; model.page = Page.CHAPTERS }
            }
        }

        Page.CHAPTERS -> Column(Modifier.fillMaxSize()) {
            val picked = bible.books[pickedBook.coerceIn(bible.books.indices)]
            Title(picked.name)
            LazyVerticalGrid(
                GridCells.Adaptive(64.dp), Modifier.padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items((1..picked.chapters.size).toList()) { n -> BookButton("$n") { go(pickedBook, n - 1) } }
            }
        }

        Page.SEARCH -> Search(bible) { hit -> go(hit.book, hit.chapter, hit.verse.n) }

        Page.MARKS -> Marks(model, bible) { model.page = Page.READ }

        Page.OPTIONS -> Options(model) { model.page = Page.READ }
    }
}

@Composable
private fun Search(bible: Bible, open: (Hit) -> Unit) {
    var query by remember { mutableStateOf("") }
    val hits by produceState(emptyList<Hit>(), query, bible) {
        value = withContext(Dispatchers.Default) { bible.search(query) }
    }
    Column(Modifier.fillMaxSize()) {
        Field("Words to find", query) { query = it }
        if (hits.size == 200) Text("First 200 shown.", color = Soft)
        LazyColumn {
            items(hits) { h -> LedgerRow("${bible.books[h.book].name} ${h.chapter + 1}:${h.verse.n}", h.verse.t) { open(h) } }
        }
    }
}

private const val ADDING = "adding"

@Composable
private fun Options(model: Model, close: () -> Unit) {
    var said by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val prefs = model.prefs
    val pick = LocalPickFile.current
    LazyColumn(Modifier.fillMaxSize()) {
        item { Heading("Translation") }
        // Read again while adding, so the new one shows.
        items(if (busy == ADDING) TRANSLATIONS else model.library.all()) { t ->
            val have = model.library.installed(t)
            val state = when {
                busy == t.id -> "Downloading…"
                have -> t.license
                else -> "Tap to download · ${t.license}"
            }
            LedgerRow(t.name, state, mark = if (prefs.translation == t.id) "✓" else if (have) "›" else "↓") {
                if (have) {
                    model.update(model.prefs.copy(translation = t.id))
                    close()
                } else if (busy == null) {
                    busy = t.id
                    said = ""
                    scope.launch {
                        val result = withContext(Dispatchers.IO) { runCatching { model.library.download(t) } }
                        result.onSuccess { model.update(model.prefs.copy(translation = t.id)) }
                            .onFailure { said = "Download failed: ${it.message}" }
                        busy = null
                    }
                }
            }
        }
        item {
            if (pick != null) {
                Spacer(Modifier.height(10.dp))
                BookButton(if (busy == ADDING) "Adding…" else "Add your own file", Modifier.fillMaxWidth()) {
                    if (busy == null) pick { name, read ->
                        busy = ADDING
                        said = ""
                        scope.launch {
                            val result = withContext(Dispatchers.IO) { runCatching { model.library.add(name, read()) } }
                            result.onSuccess { model.update(model.prefs.copy(translation = it.id)) }
                                .onFailure { said = "That file did not work: ${it.message}" }
                            busy = null
                        }
                    }
                }
                Text("A Bible you already have, as a .json file. It stays on this device.", color = Soft, fontSize = 15.sp)
            }
            if (said.isNotBlank()) Text(said, color = Accent)
            Heading("Letter size")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BookButton("Smaller") { model.resize(-1) }
                BookButton("Bigger") { model.resize(1) }
            }
            Heading("Paper")
            Tabs(PALETTES.keys.toList(), prefs.palette) { model.update(model.prefs.copy(palette = it)) }
            LocalAbout.current()
            Heading("About")
            val web = LocalUriHandler.current
            LedgerRow("Source code", "Free software, GPL-3.0") { runCatching { web.openUri("https://github.com/flyboy-byte/bible") } }
            Spacer(Modifier.height(16.dp))
            BookButton("Back", Modifier.fillMaxWidth(), onClick = close)
        }
    }
}
