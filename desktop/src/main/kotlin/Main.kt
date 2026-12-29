package com.flyboybyte.bible

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

fun dataDir() = File(System.getenv("XDG_DATA_HOME") ?: "${System.getProperty("user.home")}/.local/share", "bible")

private fun pickFile(window: Frame, then: (String, () -> String) -> Unit) {
    val dialog = FileDialog(window, "Add a Bible (.json)", FileDialog.LOAD)
    dialog.isVisible = true
    val name = dialog.file ?: return
    then(name) { File(dialog.directory, name).readText() }
}

fun main(args: Array<String>) {
    val model = Model(dataDir())
    // `--notify` shows today's verse and leaves; run it from a timer.
    if ("--notify" in args) {
        val bible = model.library.load(model.prefs.translation)
        val v = model.store.verse(java.time.LocalDate.now(), 0)
        ProcessBuilder("notify-send", "-a", "Bible", "${bible.reference(v)} · ${v.theme}", bible.words(v)).inheritIO().start().waitFor()
        return
    }
    application {
        Window(
            ::exitApplication, rememberWindowState(size = DpSize(1100.dp, 800.dp)), title = "Bible",
            // Only keys nothing else used, so arrows still move the cursor while typing.
            onKeyEvent = { key ->
                val step = when (key.key) { Key.DirectionLeft -> -1; Key.DirectionRight -> 1; else -> 0 }
                val turning = step != 0 && key.type == KeyEventType.KeyDown && model.page == Page.READ && model.bibleTab == "Read"
                if (turning) model.turn(model.library.load(model.prefs.translation), step)
                turning
            },
        ) {
            CompositionLocalProvider(LocalPickFile provides { then -> pickFile(window, then) }) { App(model) }
        }
    }
}
