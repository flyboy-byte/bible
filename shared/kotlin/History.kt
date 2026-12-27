package com.flyboybyte.bible

import java.time.LocalDate

// What has been shown is kept as records beside the thoughts, so it saves and syncs with them.
const val SEEN = "Seen"
const val READING = "Reading"

fun Prefs.taste() = Taste(themesOff, pinned, stay, testament)

/** Kind, date, slot → what was shown. */
private fun history(records: List<Thought>, kind: String): Map<Pair<LocalDate, Int>, Shown> =
    records.filter { !it.deleted && it.kind == kind }.associate { t ->
        val p = t.id.split(":")
        (LocalDate.parse(p[1]) to p[2].toInt()) to Shown.decode(t.title)
    }

fun verseHistory(records: List<Thought>) = history(records, SEEN)

private fun themes(records: List<Thought>): Map<LocalDate, String> =
    (history(records, SEEN) + history(records, READING)).entries.filter { it.key.second < REPLACED }.sortedByDescending { it.key.second }.associate { it.key.first to it.value.theme }

/** The verse for this date and slot, choosing and recording it the first time it is asked for. */
fun Store.verse(date: LocalDate, slot: Int): Shown {
    val records = thoughts()
    val seen = history(records, SEEN)
    seen[date to slot]?.let { return it }
    val taste = prefs().taste()
    val pick = pickVerse(date, slot, themeFor(date, themes(records), taste), seen.values.toList(), taste)
    add(Thought(id = "$SEEN:$date:$slot", title = pick.encode(), kind = SEEN))
    return pick
}

fun Store.reading(date: LocalDate, bible: Bible): Shown {
    val records = thoughts()
    val seen = history(records, READING)
    seen[date to 0]?.let { return it }
    val taste = prefs().taste()
    val pick = pickReading(date, themeFor(date, themes(records), taste), seen.values.toList(), taste, bible)
    add(Thought(id = "$READING:$date:0", title = pick.encode(), kind = READING))
    return pick
}

/** Where a choice that was replaced is kept: it was on screen, so it must still never come up again. */
private const val REPLACED = 100

/** Set today's choices aside, after the theme or its rules change, so new ones are picked. */
fun Model.chooseAgain(date: LocalDate = LocalDate.now()) {
    val now = System.currentTimeMillis()
    val changed = thoughts.filter { !it.deleted && (it.id == "$SEEN:$date:0" || it.id == "$READING:$date:0") }.flatMap { t ->
        val free = generateSequence(REPLACED) { it + 1 }.first { n -> thoughts.none { it.id == "${t.kind}:$date:$n" } }
        listOf(t.copy(id = "${t.kind}:$date:$free", updated = now), t.copy(deleted = true, updated = now))
    }
    put(*changed.toTypedArray())
}

fun Bible.reference(s: Shown) = "${books[s.book].name} ${s.chapter + 1}:${s.from}" + if (s.to > s.from) "-${s.to}" else ""

fun Bible.verses(s: Shown) = books.getOrNull(s.book)?.chapters?.getOrNull(s.chapter)?.filter { it.n in s.from..s.to }.orEmpty()

fun Bible.words(s: Shown) = verses(s).joinToString(" ") { it.t }
