package com.flyboybyte.bible

import kotlinx.serialization.Serializable

// Memory work, in the same file format as CrossLight: references only, so any translation can supply the words.

@Serializable
data class Item(
    val heading: String? = null,
    val note: String? = null,
    val book: String? = null,
    val chapter: Int = 0,
    val verse: Int = 0,
    val end: Int = 0,
) {
    val reference get() = "$book $chapter:$verse" + if (end > verse) "-$end" else ""
}

@Serializable data class Lesson(val title: String, val items: List<Item>)
@Serializable data class Course(val title: String, val subtitle: String = "", val lessons: List<Lesson>)

val COURSE: Course by lazy {
    json.decodeFromString<Course>(Course::class.java.getResourceAsStream("/courses/prep-class.json")!!.bufferedReader().readText())
}

fun Bible.words(item: Item): String {
    val verses = books.firstOrNull { it.name == item.book }?.chapters?.getOrNull(item.chapter - 1) ?: return ""
    return verses.filter { it.n in item.verse..maxOf(item.verse, item.end) }.joinToString(" ") { it.t }
}

/** Keeps each word's first letter: the usual way to practise from memory. */
fun firstLetters(text: String) = Regex("[\\p{L}']+").replace(text) { m -> m.value.take(1) + "_".repeat((m.value.length - 1).coerceAtMost(6)) }
