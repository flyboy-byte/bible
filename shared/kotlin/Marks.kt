package com.flyboybyte.bible

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Favorites and bookmarks are stored as records beside the thoughts, so they save, sync and delete the same way.
const val FAVORITE = "Favorite"
const val BOOKMARK = "Bookmark"

data class Place(val book: Int, val chapter: Int, val verse: Int)

private fun markId(kind: String, p: Place) = "$kind:${p.book}:${p.chapter}:${p.verse}"

fun Model.marked(kind: String, p: Place) = thoughts.any { it.id == markId(kind, p) && !it.deleted }

fun Model.toggle(kind: String, p: Place) = put(Thought(id = markId(kind, p), kind = kind, deleted = marked(kind, p)))

/** In Bible order. */
fun Model.marks(kind: String): List<Place> = thoughts.filter { !it.deleted && it.kind == kind }
    .map { t -> t.id.split(":").let { Place(it[1].toInt(), it[2].toInt(), it[3].toInt()) } }
    .sortedWith(compareBy({ it.book }, { it.chapter }, { it.verse }))

@Composable
fun Marks(model: Model, bible: Bible, close: () -> Unit) {
    var shelf by remember { mutableStateOf("Favorites") }
    val places = model.marks(if (shelf == "Favorites") FAVORITE else BOOKMARK)
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.padding(vertical = 8.dp)) { Tabs(listOf("Favorites", "Bookmarks"), shelf) { shelf = it } }
        LazyColumn(Modifier.weight(1f)) {
            if (places.isEmpty()) item { Text("Nothing here yet. Tap a verse to save it.", color = Soft, fontSize = 18.sp) }
            items(places) { p ->
                val book = bible.books.getOrNull(p.book) ?: return@items
                val words = book.chapters.getOrNull(p.chapter)?.firstOrNull { it.n == p.verse }?.t.orEmpty()
                LedgerRow("${book.name} ${p.chapter + 1}:${p.verse}", words) { model.read(p.book, p.chapter, p.verse) }
            }
        }
        BookButton("Back", Modifier.fillMaxWidth(), onClick = close)
    }
}
