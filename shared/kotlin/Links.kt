package com.flyboybyte.bible

/** What a tappable piece of a thought points at. */
sealed class Link {
    /** Book by its place in the Bible, so it works in any translation. */
    data class Passage(val book: Int, val chapter: Int, val verse: Int) : Link()
    data class Other(val title: String) : Link()
    data class Web(val url: String) : Link()
}

data class Found(val start: Int, val end: Int, val link: Link)

private val BOOKS = ("Genesis,Exodus,Leviticus,Numbers,Deuteronomy,Joshua,Judges,Ruth,1 Samuel,2 Samuel,1 Kings,2 Kings," +
    "1 Chronicles,2 Chronicles,Ezra,Nehemiah,Esther,Job,Psalms,Proverbs,Ecclesiastes,Song of Songs,Isaiah,Jeremiah," +
    "Lamentations,Ezekiel,Daniel,Hosea,Joel,Amos,Obadiah,Jonah,Micah,Nahum,Habakkuk,Zephaniah,Haggai,Zechariah,Malachi," +
    "Matthew,Mark,Luke,John,Acts,Romans,1 Corinthians,2 Corinthians,Galatians,Ephesians,Philippians,Colossians," +
    "1 Thessalonians,2 Thessalonians,1 Timothy,2 Timothy,Titus,Philemon,Hebrews,James,1 Peter,2 Peter,1 John,2 John," +
    "3 John,Jude,Revelation").split(",").map { it.lowercase() }

private val ALIASES = mapOf("psalm" to "psalms", "song of solomon" to "song of songs", "revelations" to "revelation", "jn" to "john", "mt" to "matthew", "mk" to "mark", "lk" to "luke")

/** Full name, a known short form, or a shortening of three letters or more that fits only one book ("Rom", "1 Cor"). */
private fun bookIndex(name: String): Int? {
    val n = name.lowercase().let { ALIASES[it] ?: it }
    val exact = BOOKS.indexOf(n)
    if (exact >= 0) return exact
    if (n.filter { it.isLetter() }.length < 3) return null
    return BOOKS.indices.singleOrNull { BOOKS[it].startsWith(n) }
}

private val PASSAGE = Regex("""\b((?:[1-3] ?)?(?:Song of (?:Songs|Solomon)|[A-Z][a-z]+))\.? (\d{1,3})(?::(\d{1,3})(?:[-–]\d{1,3})?)?""")
private val OTHER = Regex("""\[\[([^\[\]\n]+)]]""")
private val WEB = Regex("""https?://[^\s<>"]+[^\s<>".,;:!?)\]]""")

fun findLinks(text: String): List<Found> {
    val web = WEB.findAll(text).map { Found(it.range.first, it.range.last + 1, Link.Web(it.value)) }
    val others = OTHER.findAll(text).map { Found(it.range.first, it.range.last + 1, Link.Other(it.groupValues[1].trim())) }
    val passages = PASSAGE.findAll(text).mapNotNull { m ->
        val name = m.groupValues[1].replace(Regex("^([1-3]) ?"), "$1 ")
        val book = bookIndex(name) ?: return@mapNotNull null
        Found(m.range.first, m.range.last + 1, Link.Passage(book, m.groupValues[2].toInt() - 1, m.groupValues[3].toIntOrNull() ?: 0))
    }
    val kept = mutableListOf<Found>()
    (web + others + passages).forEach { f -> if (kept.none { f.start < it.end && it.start < f.end }) kept.add(f) }
    return kept.sortedBy { it.start }
}
