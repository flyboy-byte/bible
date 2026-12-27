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

/** Where a translation's words come from. A new source (USFM, SWORD, another site) is one more subclass. */
sealed class Source {
    /** Shipped inside the app, so it works with no internet. */
    data object Bundled : Source()
    /** Downloaded once from api.getbible.net (the CrossWire SWORD modules as JSON). */
    data object GetBible : Source()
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
    Translation("tyndale", "Tyndale Bible (1525/1530)", "Public domain"),
)

class Library(private val dir: File) {
    private val cache = mutableMapOf<String, Bible>()

    private fun file(t: Translation) = File(dir, "translations/${t.id}.json.gz")

    fun installed(t: Translation) = t.source == Source.Bundled || file(t).exists()

    @Synchronized
    fun load(id: String): Bible = cache.getOrPut(id) {
        val t = TRANSLATIONS.firstOrNull { it.id == id && installed(it) } ?: TRANSLATIONS.first()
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
        val root = c.inputStream.bufferedReader().use { json.parseToJsonElement(it.readText()).jsonObject }
        val books = root.getValue("books").jsonArray.map { b ->
            Book(
                b.jsonObject.getValue("name").jsonPrimitive.content,
                b.jsonObject.getValue("chapters").jsonArray.map { ch ->
                    ch.jsonObject.getValue("verses").jsonArray.map { v ->
                        Verse(v.jsonObject.getValue("verse").jsonPrimitive.int, v.jsonObject.getValue("text").jsonPrimitive.content.trim())
                    }
                },
            )
        }
        check(books.isNotEmpty()) { "That download had no books in it" }
        writeSafely(file(t)) { out -> GZIPOutputStream(out).use { it.write(json.encodeToString(Bible(books)).toByteArray()) } }
    }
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
