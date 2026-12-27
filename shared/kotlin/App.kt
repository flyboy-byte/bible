package com.flyboybyte.bible

import androidx.compose.foundation.layout.*
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.io.File

/** How the platform's own Back button reaches a screen. */
val LocalBack = staticCompositionLocalOf<@Composable (() -> Unit) -> Unit> { { } }

/** The platform's "a new version is ready" banner and its settings, where it has one. */
val LocalBanner = staticCompositionLocalOf<@Composable () -> Unit> { { } }
val LocalAbout = staticCompositionLocalOf<@Composable () -> Unit> { { } }

/** Everything both screens share. Kept above the layout so a window resize loses nothing. */
class Model(dir: File) {
    val library = Library(dir)
    val store = Store(dir)
    var thoughts by mutableStateOf(store.thoughts())
        private set
    var prefs by mutableStateOf(store.prefs())
        private set
    /** The thought on screen, and whether it is being written or read. */
    var open by mutableStateOf<Thought?>(null)
    var writing by mutableStateOf(false)
    var shelf by mutableStateOf("All")

    // Which screen is showing lives here so a link can change it from anywhere.
    var side by mutableStateOf("Thoughts")
    var bibleTab by mutableStateOf("Read")
    var page by mutableStateOf(Page.READ)
    var targetVerse by mutableStateOf(0)

    fun read(book: Int, chapter: Int, verse: Int = 0) {
        update(prefs.copy(book = book, chapter = chapter.coerceAtLeast(0)))
        targetVerse = verse
        page = Page.READ
        bibleTab = "Read"
        side = "Bible"
    }

    fun update(p: Prefs) {
        prefs = p
        store.save(p)
    }

    /** Adds, changes or (with deleted = true) removes; also folds in what a sync brought back. */
    fun put(vararg changed: Thought) = absorb(changed.toList())

    fun absorb(incoming: List<Thought>) {
        thoughts = store.add(*incoming.toTypedArray())
    }

    /** Picks up what was written while the app was in the background. */
    fun refresh() {
        thoughts = store.thoughts()
    }
}

@Composable
fun App(model: Model) {
    AppTheme(model.prefs.palette) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            if (maxWidth >= 840.dp) {
                // Desktop and tablets: notes beside the book.
                Row(Modifier.fillMaxSize()) {
                    Box(Modifier.width(360.dp).fillMaxHeight().padding(horizontal = 16.dp, vertical = 8.dp)) { Thoughts(model) }
                    VerticalDivider(color = Line)
                    Box(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 24.dp, vertical = 8.dp)) { BibleSide(model) }
                }
            } else {
                Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    LocalBanner.current()
                    Tabs(listOf("Thoughts", "Bible"), model.side) { model.side = it }
                    Box(Modifier.weight(1f)) { if (model.side == "Thoughts") Thoughts(model) else BibleSide(model) }
                }
            }
        }
    }
}
