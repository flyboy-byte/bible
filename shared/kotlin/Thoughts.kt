package com.flyboybyte.bible

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

val KINDS = listOf("Faith", "Constitution", "Other")

private fun number(title: String) = title.trimStart().takeWhile { it.isDigit() }.toIntOrNull() ?: Int.MAX_VALUE

@Composable
fun Thoughts(model: Model) {
    var syncing by remember { mutableStateOf(false) }
    val open = model.open
    val draft = model.draft
    when {
        draft != null -> Editor(model, draft)
        open != null -> ReadThought(model, open)
        syncing -> SyncScreen(model) { syncing = false }
        else -> Column(Modifier.fillMaxSize()) {
            Title("Thoughts")
            Box(Modifier.padding(top = 10.dp)) { Tabs(listOf("All") + KINDS.take(2), model.shelf) { model.shelf = it } }
            var query by remember { mutableStateOf("") }
            val shelved = model.thoughts.filter {
                !it.deleted && it.kind in KINDS && (model.shelf == "All" || it.kind == model.shelf) &&
                    (it.title.contains(query.trim(), ignoreCase = true) || it.body.contains(query.trim(), ignoreCase = true))
            }
            // A confession or constitution reads in its own order ("2. …" before "10. …"); everything else, newest first.
            val live = if (model.shelf == "All") shelved else shelved.sortedWith(compareBy({ number(it.title) }, { it.title.lowercase() }))
            Field("Search thoughts", query) { query = it }
            LazyColumn(Modifier.weight(1f).padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (live.isEmpty()) item { Text(if (query.isBlank()) "Nothing written yet." else "No thought has those words.", color = Soft, fontSize = 18.sp) }
                items(live, key = { it.id }) { t ->
                    Column(Modifier.fillMaxWidth().border(1.dp, Line, Square).clickable { model.open = t }.padding(12.dp)) {
                        if (t.kind != "Other") Text(t.kind.uppercase(), color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(t.title.ifBlank { "Untitled" }, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Rule()
                        Text(t.body, Modifier.padding(top = 6.dp), fontSize = 17.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BookButton("Write", Modifier.weight(1f), primary = true) {
                    model.write(Thought(kind = if (model.shelf in KINDS) model.shelf else "Other"))
                }
                BookButton("Sync") { syncing = true }
            }
        }
    }
}

/** A thought as it reads, with its links live, and the thoughts that point back at it. */
@Composable
private fun ReadThought(model: Model, thought: Thought) {
    val web = LocalUriHandler.current
    var missing by remember(thought.id) { mutableStateOf("") }
    LocalBack.current { model.open = null }
    val accent = Accent
    val text = buildAnnotatedString {
        append(thought.body)
        findLinks(thought.body).forEach { f ->
            val style = TextLinkStyles(SpanStyle(color = accent, textDecoration = TextDecoration.Underline))
            addLink(
                LinkAnnotation.Clickable("link", style) {
                    when (val l = f.link) {
                        is Link.Passage -> model.read(l.book, l.chapter, l.verse)
                        is Link.Web -> runCatching { web.openUri(l.url) }
                        is Link.Other -> {
                            val found = model.thoughts.firstOrNull { !it.deleted && it.title.trim().equals(l.title, ignoreCase = true) }
                            if (found != null) model.open = found else missing = l.title
                        }
                    }
                },
                f.start, f.end,
            )
        }
    }
    val back = if (thought.title.isBlank()) emptyList() else model.thoughts.filter { o ->
        !o.deleted && o.id != thought.id &&
            findLinks(o.body).any { (it.link as? Link.Other)?.title.equals(thought.title.trim(), ignoreCase = true) }
    }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Title(thought.title.ifBlank { "Untitled" })
            if (thought.kind != "Other") Heading(thought.kind)
            Text(text, Modifier.padding(top = 10.dp), fontSize = 19.sp, lineHeight = 29.sp)
            if (missing.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                BookButton("Write “$missing”") {
                    model.write(Thought(title = missing, kind = thought.kind))
                }
            }
            if (back.isNotEmpty()) Heading("Linked from")
            back.forEach { o -> LedgerRow(o.title.ifBlank { "Untitled" }) { model.open = o } }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BookButton("Edit", Modifier.weight(1f), primary = true) { model.write(thought) }
            BookButton("All thoughts") { model.open = null }
        }
    }
}

@Composable
private fun Editor(model: Model, draft: Draft) {
    var sure by remember(draft.base.id) { mutableStateOf("") }
    // Kept here for the keyboard's sake (composing text), and copied to the draft on every change.
    var body by remember(draft.base.id) {
        mutableStateOf(TextFieldValue(draft.body, TextRange(draft.start.coerceIn(0, draft.body.length), draft.end.coerceIn(0, draft.body.length))))
    }
    val scroll = remember(draft.base.id) { ScrollState(draft.scroll) }
    fun keep(change: (Draft) -> Draft) {
        model.draft?.let { model.keep(change(it).copy(scroll = scroll.value)) }
        sure = ""
    }
    DisposableEffect(draft.base.id) {
        onDispose { model.draft?.takeIf { it.base.id == draft.base.id }?.let { model.keep(it.copy(scroll = scroll.value)) } }
    }
    val stored = model.thoughts.firstOrNull { it.id == draft.base.id }
    LocalBack.current { model.finish() }
    Column(Modifier.fillMaxSize().imePadding()) {
        Column(Modifier.weight(1f).padding(top = 8.dp).verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Tabs(KINDS, draft.kind) { kind -> keep { it.copy(kind = kind) } }
            Field("Title", draft.title) { title -> keep { it.copy(title = title) } }
            OutlinedTextField(
                body,
                { v ->
                    body = v
                    if (v.text != draft.body || v.selection.start != draft.start || v.selection.end != draft.end) {
                        keep { it.copy(body = v.text, start = v.selection.start, end = v.selection.end) }
                    }
                },
                Modifier.fillMaxWidth(), label = { Text("Thought") }, shape = Square, minLines = 10,
            )
            Text("Links: John 3:16 · [[another title]] · https://…", color = Soft, fontSize = 15.sp)
            if (draft.changed) Text("Draft kept on this device. Not saved yet.", color = Soft, fontSize = 15.sp)
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BookButton("Save", Modifier.weight(1f), primary = true) { model.finish() }
            BookButton(if (sure == "discard") "Really discard?" else "Discard") {
                if (draft.changed && sure != "discard") {
                    sure = "discard"
                } else {
                    model.keep(null)
                    model.open = stored?.takeUnless { it.deleted }
                }
            }
            if (stored != null && !stored.deleted) BookButton(if (sure == "delete") "Really delete?" else "Delete") {
                if (sure != "delete") {
                    sure = "delete"
                } else {
                    model.put(stored.copy(title = "", body = "", deleted = true, updated = System.currentTimeMillis()))
                    model.keep(null)
                    model.open = null
                }
            }
        }
    }
}

@Composable
private fun SyncScreen(model: Model, close: () -> Unit) {
    var url by remember { mutableStateOf(model.prefs.syncUrl) }
    var code by remember { mutableStateOf(model.prefs.syncCode) }
    var said by remember { mutableStateOf("Put the same server and join code on each device.") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LocalBack.current(close)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Title("Sync")
        Field("Server (https://…)", url) { url = it }
        Field("Join code", code) { code = it }
        Text(said, color = Soft, fontSize = 17.sp)
        BookButton(if (busy) "Working…" else "Sync now", Modifier.fillMaxWidth(), primary = true) {
            if (busy) return@BookButton
            busy = true
            model.update(model.prefs.copy(syncUrl = url.trim(), syncCode = code.trim()))
            val mine = model.thoughts
            scope.launch {
                val result = withContext(Dispatchers.IO) { runCatching { exchange(url.trim(), code.trim(), mine) } }
                result.onSuccess { model.absorb(it); said = "Synced." }
                    .onFailure { said = "Did not sync: ${it.message}" }
                busy = false
            }
        }
        BookButton("Back", Modifier.fillMaxWidth(), onClick = close)
    }
}
