package com.flyboybyte.bible

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.sqrt
import kotlin.random.Random

// What to show each day. Verses and their topic scores are from openbible.info (CC BY); the idea of a daily
// verse notification is Bible Notify's (GPL-3.0).
//
//  - A theme holds for a few days, then moves to a neighbour: one that shares chapters with it, so the change
//    reads as one subject leading to the next. Recent themes are left alone.
//  - A verse is never shown twice, and a reading never repeats. Both are checked against the saved history.
//  - The choice is seeded by the date, so two devices with the same history agree.

data class Entry(val theme: String, val book: Int, val chapter: Int, val from: Int, val to: Int, val score: Int)

/** One thing that was shown: a verse (or two or three together), or a day's longer reading. */
data class Shown(val theme: String, val book: Int, val chapter: Int, val from: Int, val to: Int) {
    fun encode() = "$theme|$book|$chapter|$from|$to"

    companion object {
        fun decode(s: String) = s.split("|").let { Shown(it[0], it[1].toInt(), it[2].toInt(), it[3].toInt(), it[4].toInt()) }
    }
}

val ENTRIES: List<Entry> by lazy {
    Library::class.java.getResourceAsStream("/daily/themes.tsv")!!.bufferedReader().readLines().filter { it.isNotBlank() }.map {
        val p = it.split("\t")
        Entry(p[0], p[1].toInt(), p[2].toInt(), p[3].toInt(), p[4].toInt(), p[5].toInt())
    }
}

val THEMES: List<String> by lazy { ENTRIES.map { it.theme }.distinct() }

private val BY_THEME by lazy { ENTRIES.groupBy { it.theme } }

/** For each theme, the others that live in the same chapters, closest first. */
private val NEIGHBOURS: Map<String, List<Pair<String, Int>>> by lazy {
    val chapters = BY_THEME.mapValues { (_, list) -> list.map { it.book to it.chapter }.toSet() }
    THEMES.associateWith { a ->
        THEMES.filter { it != a }.map { b -> b to chapters.getValue(a).count { it in chapters.getValue(b) } }.sortedByDescending { it.second }
    }
}

data class Taste(
    val off: Set<String> = emptySet(),
    /** Stay on this theme until told otherwise. */
    val pinned: String = "",
    /** Days a theme holds before it moves on. */
    val stay: Int = 4,
    /** "Both", "Old" or "New". */
    val testament: String = "Both",
) {
    fun allows(book: Int) = testament == "Both" || (book >= 39) == (testament == "New")
}

private fun <T> Random.weighted(items: List<T>, weight: (T) -> Double): T {
    var at = nextDouble() * items.sumOf(weight)
    return items.firstOrNull { at -= weight(it); at <= 0 } ?: items.last()
}

private fun seed(date: LocalDate, salt: Int) = Random(date.toEpochDay() * 31 + salt)

/** The theme for [date], given the dated themes already used (any order). */
fun themeFor(date: LocalDate, past: Map<LocalDate, String>, taste: Taste): String {
    if (taste.pinned in THEMES) return taste.pinned
    past[date]?.takeIf { it !in taste.off }?.let { return it }
    val open = THEMES.filter { it !in taste.off }.ifEmpty { THEMES }
    val days = past.filterKeys { it < date }.toSortedMap(reverseOrder())
    val last = days.entries.firstOrNull() ?: return open[seed(date, 1).nextInt(open.size)]
    val run = days.entries.takeWhile { it.value == last.value }
    // A long gap starts the count again, so coming back after a month does not resume a stale theme.
    val stale = ChronoUnit.DAYS.between(last.key, date) > taste.stay
    if (!stale && run.size < taste.stay && last.value in open) return last.value
    val recent = days.values.distinct().take(open.size / 2).toSet()
    val near = NEIGHBOURS[last.value].orEmpty().filter { it.first in open && it.first !in recent }.take(5)
    if (near.isEmpty()) return (open - recent).ifEmpty { open }.let { it[seed(date, 2).nextInt(it.size)] }
    return seed(date, 3).weighted(near) { it.second + 1.0 }.first
}

/** A verse never shown before: on [theme] if any are left, otherwise from any theme. */
fun pickVerse(date: LocalDate, slot: Int, theme: String, seen: List<Shown>, taste: Taste): Shown {
    val used = seen.flatMap { s -> (s.from..s.to).map { Triple(s.book, s.chapter, it) } }.toSet()
    fun fresh(e: Entry) = e.to - e.from < 3 && taste.allows(e.book) && (e.from..e.to).none { Triple(e.book, e.chapter, it) in used }
    val pool = BY_THEME[theme].orEmpty().filter(::fresh)
        .ifEmpty { ENTRIES.filter { it.theme !in taste.off && fresh(it) } }
        .ifEmpty { ENTRIES.filter(::fresh) }
        // Thousands of verses: years away. Then, and only then, start round again.
        .ifEmpty { ENTRIES.filter { it.to - it.from < 3 } }
    // Better-voted verses come sooner, without the best dozen always going first.
    // Score 0 means reached by cross reference only: kept for depth, shown much less often.
    val e = seed(date, 10 + slot).weighted(pool) { if (it.score == 0) 1.0 else 12 * sqrt(it.score.toDouble()) }
    return Shown(e.theme, e.book, e.chapter, e.from, e.to)
}

private const val SHORT_CHAPTER = 45
private const val LONG_PASSAGE = 30

/** The day's longer reading: the chapter richest in the theme, or the best 30 verses of a long one. */
fun pickReading(date: LocalDate, theme: String, seen: List<Shown>, taste: Taste, bible: Bible): Shown {
    fun read(b: Int, c: Int, from: Int, to: Int) = seen.any { it.book == b && it.chapter == c && it.from <= to && from <= it.to }
    fun passages(list: List<Entry>): List<Pair<Shown, Int>> = list.filter { taste.allows(it.book) }.groupBy { it.book to it.chapter }
        .mapNotNull { (at, entries) ->
            val verses = bible.books.getOrNull(at.first)?.chapters?.getOrNull(at.second)?.map { it.n }.orEmpty()
            if (verses.isEmpty()) return@mapNotNull null
            fun worth(from: Int, to: Int) = entries.filter { it.from <= to && from <= it.to }.sumOf { it.score }
            val windows = if (verses.size <= SHORT_CHAPTER) {
                listOf(verses.first() to verses.last())
            } else {
                verses.windowed(LONG_PASSAGE, 5).map { it.first() to it.last() }
            }
            windows.filter { !read(at.first, at.second, it.first, it.second) }.maxByOrNull { worth(it.first, it.second) }
                ?.let { Shown(theme, at.first, at.second, it.first, it.second) to worth(it.first, it.second) }
        }
    val best = passages(BY_THEME[theme].orEmpty()).ifEmpty { passages(ENTRIES) }.sortedByDescending { it.second }.take(10)
        .ifEmpty {
            // Every themed chapter has been read: any chapter not yet given, so it still never repeats.
            bible.books.take(CANON).indices.filter { taste.allows(it) }.flatMap { b -> bible.books[b].chapters.indices.map { b to it } }
                .mapNotNull { (b, c) ->
                    val v = bible.books[b].chapters[c]
                    if (read(b, c, v.first().n, v.last().n)) null else Shown(theme, b, c, v.first().n, v.last().n) to 1
                }
        }
    if (best.isEmpty()) return Shown(theme, 18, 0, 1, 6)
    return seed(date, 50).weighted(best) { sqrt(it.second.toDouble()) }.first
}
