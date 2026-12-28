package com.flyboybyte.bible

import kotlinx.serialization.Serializable

/**
 * A thought being written. It lives outside the screen, and on disk in its own file, so looking something up,
 * resizing the window or the app being killed loses nothing. It does not sync until it is saved.
 */
@Serializable
data class Draft(
    /** The thought as it was when writing began. */
    val base: Thought,
    val title: String = base.title,
    val body: String = base.body,
    val kind: String = base.kind,
    /** Where the cursor or selection is in the body. */
    val start: Int = base.body.length,
    val end: Int = start,
    /** How far down the page was scrolled. */
    val scroll: Int = 0,
) {
    val changed get() = title != base.title || body != base.body || kind != base.kind

    /** Puts [text] where the cursor is. */
    fun insert(text: String): Draft {
        val a = minOf(start, end).coerceIn(0, body.length)
        val b = maxOf(start, end).coerceIn(0, body.length)
        return copy(body = body.substring(0, a) + text + body.substring(b), start = a + text.length, end = a + text.length)
    }
}

/** The records to write when [draft] is saved, given what is stored now. Nothing anyone wrote is written over. */
fun commit(draft: Draft, stored: Thought?, now: Long = System.currentTimeMillis()): Thought? {
    val base = draft.base
    // A note started from a verse has words in it before anything is typed.
    val new = stored == null && (draft.title.isNotBlank() || draft.body.isNotBlank())
    if (!draft.changed && !new) return null
    val mine = base.copy(title = draft.title, body = draft.body, kind = draft.kind, updated = now)
    // Changed or deleted elsewhere while this was being written: keep that, and save this beside it.
    val moved = stored != null && stored.updated != base.updated
    return if (moved) mine.copy(id = Thought().id, title = "${draft.title} (your copy)".trim()) else mine
}
