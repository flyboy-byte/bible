package com.flyboybyte.bible

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ClassWork(model: Model, bible: Bible) {
    var lesson by remember { mutableStateOf<Int?>(null) }
    var item by remember { mutableStateOf<Item?>(null) }
    val learned = model.prefs.learned
    val verse = item
    val open = lesson?.let { COURSE.lessons[it] }
    when {
        verse != null -> {
            val all = open?.items.orEmpty().filter { it.book != null }
            Practise(model, bible, verse, turn = { step -> all.getOrNull(all.indexOf(verse) + step)?.let { item = it } }) { item = null }
        }
        open != null -> {
            LocalBack.current { lesson = null }
            Column(Modifier.fillMaxSize()) {
                Title(open.title)
                LazyColumn(Modifier.weight(1f)) {
                    items(open.items) { i ->
                        when {
                            i.heading != null -> Heading(i.heading)
                            i.note != null -> Text(i.note, Modifier.padding(vertical = 8.dp), color = Soft, fontSize = 17.sp)
                            else -> LedgerRow(i.reference, mark = if (i.reference in learned) "✓" else "›") { item = i }
                        }
                    }
                }
                BookButton("All lessons", Modifier.fillMaxWidth()) { lesson = null }
            }
        }
        else -> LazyColumn(Modifier.fillMaxSize()) {
            item {
                Title(COURSE.title)
                Text(COURSE.subtitle, Modifier.padding(top = 6.dp), color = Soft, fontSize = 16.sp)
            }
            items(COURSE.lessons.indices.toList()) { n ->
                val verses = COURSE.lessons[n].items.filter { it.book != null }
                val done = verses.count { it.reference in learned }
                LedgerRow(COURSE.lessons[n].title, "$done of ${verses.size} learned") { lesson = n }
            }
        }
    }
}

/** Read it, then with only first letters, then from nothing. */
@Composable
private fun Practise(model: Model, bible: Bible, item: Item, turn: (Int) -> Unit, close: () -> Unit) {
    var step by remember(item) { mutableStateOf("Read") }
    var peek by remember(item, step) { mutableStateOf(false) }
    val text = bible.words(item)
    val learned = item.reference in model.prefs.learned
    LocalBack.current(close)
    Column(Modifier.fillMaxSize().swipePages(turn)) {
        Title(item.reference)
        Box(Modifier.padding(vertical = 10.dp)) { Tabs(listOf("Read", "Letters", "Hidden"), step) { step = it } }
        val shown = when {
            text.isEmpty() -> "This translation does not have this verse."
            peek || step == "Read" -> text
            step == "Letters" -> firstLetters(text)
            else -> "Say it, then tap to check."
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth().clickable { peek = !peek }) {
            item { Text(shown, fontSize = (model.prefs.textSize + 3).sp, lineHeight = ((model.prefs.textSize + 3) * 1.5f).sp) }
        }
        BookButton(if (learned) "✓ Learned" else "Mark as learned", Modifier.fillMaxWidth(), primary = learned) {
            val all = model.prefs.learned
            model.update(model.prefs.copy(learned = if (learned) all - item.reference else all + item.reference))
        }
        Spacer(Modifier.height(8.dp))
        BookButton("Back", Modifier.fillMaxWidth(), onClick = close)
    }
}
