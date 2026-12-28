@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
package com.flyboybyte.bible

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.dp
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

/** Writing must survive leaving the editor: it was lost on switching to the Bible to look something up. */
class DraftTest {
    private val words = "Unsaved words about the new birth"
    private fun body() = hasSetTextAction() and hasText("Thought")

    @Test
    fun survivesLookingUpAVerseResizingAndRestarting() {
        val dir = Files.createTempDirectory("bible").toFile()
        var model = Model(dir)
        var width by mutableStateOf(390.dp)
        var run by mutableStateOf(0)
        runDesktopComposeUiTest(width = 1100, height = 800) {
            setContent { key(run) { Box(Modifier.width(width)) { App(model) } } }
            onNodeWithText("Write").performClick()
            onNode(body()).performTextInput(words)

            onNodeWithText("Bible").performClick()
            onNodeWithText("Thoughts").performClick()
            onNode(body()).assertTextContains(words)

            width = 1000.dp
            onNode(body()).assertTextContains(words)
            width = 390.dp
            onNode(body()).assertTextContains(words)

            model = Model(dir) // as after the app was killed
            run++
            onNode(body()).assertTextContains(words)
        }
    }

    @Test
    fun savingKeepsBothWhenTheThoughtChangedElsewhere() {
        val model = Model(Files.createTempDirectory("bible").toFile())
        model.put(Thought(id = "a", title = "Baptism", body = "first", updated = 1))
        model.write(model.thoughts.single())
        model.keep(model.draft!!.copy(body = "mine"))
        model.absorb(listOf(Thought(id = "a", title = "Baptism", body = "theirs", updated = 2))) // a sync
        model.finish()
        assertEquals(setOf("theirs", "mine"), model.thoughts.map { it.body }.toSet())
    }

    @Test
    fun aDraftOfADeletedThoughtComesBackAsACopy() {
        val model = Model(Files.createTempDirectory("bible").toFile())
        model.put(Thought(id = "a", title = "Baptism", body = "first", updated = 1))
        model.write(model.thoughts.single())
        model.keep(model.draft!!.insert(" and more"))
        model.put(Thought(id = "a", deleted = true, updated = 2))
        model.finish()
        assertEquals("first and more", model.thoughts.single { !it.deleted }.body)
    }
}
