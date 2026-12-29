package com.flyboybyte.bible

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

@Serializable data class Verse(val n: Int, val t: String)
@Serializable data class Book(val name: String, val chapters: List<List<Verse>>)
@Serializable data class Bible(val books: List<Book>)

/** The books every translation is lined up on, by position. Any apocrypha come after them. */
const val CANON = 66

/** Where a translation's words come from. A new source (USFM, SWORD, another site) is one more subclass. */
sealed class Source {
    /** Shipped inside the app, so it works with no internet. */
    data object Bundled : Source()
    /** Downloaded once from api.getbible.net (the CrossWire SWORD modules as JSON). */
    data object GetBible : Source()
    /** A file the reader added. */
    data object Own : Source()
}

data class Translation(val id: String, val name: String, val license: String, val source: Source = Source.GetBible)

/** Open translations only. Adding one is one line here. */
val TRANSLATIONS = listOf(
    Translation("kjv", "King James Version", "Public domain text (SWORD module: GPL)", Source.Bundled),
    Translation("web", "World English Bible", "Public domain"),
    Translation("asv", "American Standard Version", "Public domain"),
    Translation("ylt", "Young's Literal Translation", "Public domain"),
    Translation("basicenglish", "Basic English Bible", "Public domain"),
    Translation("wb", "Webster's Bible", "Public domain"),
    Translation("douayrheims", "Douay Rheims", "Public domain"),
    Translation("tyndale", "Tyndale Bible (1525/1530)", "Public domain · books he did not finish shown from the KJV"),
    Translation("akjv", "American King James Version", "Copyrighted; free non-commercial distribution"),
    Translation("kjva", "King James with Apocrypha", "Public domain text (SWORD module: GPL)"),
    Translation("weymouth", "Weymouth New Testament", "Public domain · Old Testament shown from the KJV"),
    Translation("wycliffe", "Wycliffe Bible (c.1395), with Apocrypha", "CC BY-SA 4.0"),
)

class Library(private val dir: File) {
    private val cache = mutableMapOf<String, Bible>()

    private fun file(t: Translation) = File(dir, "translations/${t.id}$SUFFIX")

    fun installed(t: Translation) = t.source == Source.Bundled || file(t).exists()

    /** The open translations, then any files the reader added. */
    fun all(): List<Translation> = TRANSLATIONS + File(dir, "translations").listFiles().orEmpty()
        .filter { it.name.startsWith(OWN) && it.name.endsWith(SUFFIX) }.sortedBy { it.name }
        .map { it.name.removeSuffix(SUFFIX) }
        .map { Translation(it, it.removePrefix(OWN).uppercase(), "Your own file, on this device only", Source.Own) }

    @Synchronized
    fun load(id: String): Bible = cache.getOrPut(id) {
        val t = all().firstOrNull { it.id == id && installed(it) } ?: TRANSLATIONS.first()
        val raw = if (t.source == Source.Bundled) {
            Library::class.java.getResourceAsStream("/translations/${t.id}.json.gz")!!
        } else {
            file(t).inputStream()
        }
        GZIPInputStream(raw).bufferedReader().use { json.decodeFromString<Bible>(it.readText()) }
    }

    /** Blocking; call off the main thread. */
    fun download(t: Translation) {
        val c = URL("https://api.getbible.net/v2/${t.id}.json").openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 60_000
        check(c.responseCode == 200) { "Server answered ${c.responseCode}" }
        keep(t, c.inputStream.bufferedReader().use { it.readText() })
    }

    /** A Bible the reader already has, as JSON: {"books":[{"name", "chapters":[{"verses":[{"verse","text"}]}]}]}. */
    @Synchronized
    fun add(fileName: String, text: String): Translation {
        val name = fileName.substringBeforeLast('.').lowercase().filter { it.isLetterOrDigit() }.take(12)
        val id = OWN + name.ifEmpty { "mine" }
        val t = Translation(id, id.removePrefix(OWN).uppercase(), "", Source.Own)
        keep(t, text)
        cache.remove(id)
        return t
    }

    private fun keep(t: Translation, text: String) {
        val bible = lineUp(json.parseToJsonElement(text).jsonObject, load("kjv"))
        writeSafely(file(t)) { out -> GZIPOutputStream(out).use { it.write(json.encodeToString(bible).toByteArray()) } }
    }
}

private const val OWN = "own-"
private const val SUFFIX = ".v2.json.gz"

/**
 * Puts a download or a file in the standard order, so a book is in the same place in every translation: links,
 * favorites and reading progress rely on it. A book the translation does not have is filled from [base].
 */
fun lineUp(root: JsonObject, base: Bible): Bible {
    val names = base.books.mapIndexed { i, b -> b.name.lowercase() to i }.toMap() +
        mapOf("song of solomon" to 21, "psalm" to 18, "revelation of john" to 65)
    val canon = arrayOfNulls<Book>(CANON)
    val extra = mutableListOf<Book>()
    root.getValue("books").jsonArray.forEach { element ->
        val b = element.jsonObject
        val name = b.getValue("name").jsonPrimitive.content
        val chapters = b.getValue("chapters").jsonArray.map { ch ->
            ch.jsonObject.getValue("verses").jsonArray.map { v ->
                Verse(v.jsonObject.getValue("verse").jsonPrimitive.int, v.jsonObject.getValue("text").jsonPrimitive.content.trim())
            }.filter { it.t.isNotEmpty() }
        }
        // getBible numbers its books (above 66 is apocrypha); other files are matched by name.
        val at = b["nr"]?.jsonPrimitive?.int?.minus(1) ?: names[name.lowercase()] ?: CANON
        if (at in 0 until CANON) canon[at] = Book(base.books[at].name, chapters) else extra.add(Book(name, chapters))
    }
    check(canon.any { it != null }) { "No books of the Bible were found in that" }
    return Bible(canon.mapIndexed { i, book ->
        val whole = base.books[i]
        if (book == null) whole
        // A missing or empty chapter also comes from the base, so no chapter is ever blank.
        else Book(whole.name, List(maxOf(book.chapters.size, whole.chapters.size)) { c ->
            book.chapters.getOrNull(c)?.takeIf { it.isNotEmpty() } ?: whole.chapters.getOrElse(c) { listOf(Verse(1, "")) }
        })
    } + extra.filter { book -> book.chapters.isNotEmpty() && book.chapters.all { it.isNotEmpty() } })
}

data class Hit(val book: Int, val chapter: Int, val verse: Verse)

fun Bible.search(query: String, limit: Int = 200): List<Hit> {
    val q = query.trim()
    if (q.length < 3) return emptyList()
    return books.asSequence().flatMapIndexed { b, book ->
        book.chapters.asSequence().flatMapIndexed { c, verses ->
            verses.asSequence().filter { it.t.contains(q, ignoreCase = true) }.map { Hit(b, c, it) }
        }
    }.take(limit).toList()
}
