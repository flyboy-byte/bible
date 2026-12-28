package com.flyboybyte.bible

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

val json = Json { ignoreUnknownKeys = true }

/** Write beside, then swap in, so a crash never leaves half a file. */
fun writeSafely(file: File, write: (OutputStream) -> Unit) {
    file.parentFile?.mkdirs()
    val tmp = File(file.path + ".tmp")
    tmp.outputStream().use(write)
    Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
}

@Serializable
data class Thought(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val body: String = "",
    val kind: String = "Other",
    val updated: Long = System.currentTimeMillis(),
    /** Kept as a marker so the delete reaches the other device. */
    val deleted: Boolean = false,
)

@Serializable
data class Prefs(
    val translation: String = "kjv",
    val book: Int = 42,
    val chapter: Int = 0,
    val textSize: Int = 19,
    val palette: String = "Paper",
    val learned: Set<String> = emptySet(),
    /** Chapters in a day's reading: 4 finishes the Bible in under a year. */
    val perDay: Int = 4,
    /** Minutes of the day for verse notifications; none is off. */
    val times: List<Int> = emptyList(),
    val themesOff: Set<String> = emptySet(),
    val pinned: String = "",
    val stay: Int = 4,
    val testament: String = "Both",
    val syncUrl: String = "",
    val syncCode: String = "",
)

/** Newest change to each thought wins. */
fun merge(a: List<Thought>, b: List<Thought>): List<Thought> =
    (a + b).groupBy { it.id }.map { (_, versions) -> versions.maxBy { it.updated } }.sortedByDescending { it.updated }

class Store(private val dir: File) {
    private val thoughtsFile = File(dir, "thoughts.json")
    private val prefsFile = File(dir, "prefs.json")

    // A damaged file must stop the app loudly, never read as "no notes" and get saved over.
    private val draftFile = File(dir, "draft.json")

    // Like the thoughts, a damaged draft stops the app and is not thrown away.
    fun draft(): Draft? = if (draftFile.exists()) json.decodeFromString<Draft>(draftFile.readText()) else null

    fun save(draft: Draft?) {
        if (draft == null) draftFile.delete()
        else writeSafely(draftFile) { it.write(json.encodeToString(draft).toByteArray()) }
    }

    fun thoughts(): List<Thought> = if (thoughtsFile.exists()) json.decodeFromString(thoughtsFile.readText()) else emptyList()

    fun add(vararg changed: Thought): List<Thought> = synchronized(LOCK) {
        merge(thoughts(), changed.toList()).also(::save)
    }

    private companion object {
        val LOCK = Any()
    }

    private fun save(thoughts: List<Thought>) = writeSafely(thoughtsFile) { it.write(json.encodeToString(thoughts).toByteArray()) }

    fun prefs(): Prefs = runCatching { json.decodeFromString<Prefs>(prefsFile.readText()) }.getOrDefault(Prefs())

    fun save(prefs: Prefs) = writeSafely(prefsFile) { it.write(json.encodeToString(prefs).toByteArray()) }
}

/** Sends our thoughts, gets everyone's back. Blocking; call off the main thread. */
fun exchange(url: String, code: String, mine: List<Thought>): List<Thought> {
    require(url.startsWith("https://") || url.startsWith("http://127.0.0.1")) { "The server address must start with https://" }
    require(code.length >= 16) { "The join code needs 16 characters or more" }
    val c = URL(url.trimEnd('/') + "/sync").openConnection() as HttpURLConnection
    c.connectTimeout = 15_000
    c.readTimeout = 30_000
    c.requestMethod = "POST"
    c.doOutput = true
    c.setRequestProperty("Authorization", "Bearer $code")
    c.setRequestProperty("Content-Type", "application/json")
    c.outputStream.use { it.write(json.encodeToString(mine).toByteArray()) }
    check(c.responseCode == 200) { "Server answered ${c.responseCode}" }
    return c.inputStream.bufferedReader().use { json.decodeFromString(it.readText()) }
}
