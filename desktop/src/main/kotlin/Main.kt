package com.flyboybyte.bible

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import java.io.File

fun dataDir() = File(System.getenv("XDG_DATA_HOME") ?: "${System.getProperty("user.home")}/.local/share", "bible")

fun main() {
    val model = Model(dataDir())
    application {
        Window(::exitApplication, rememberWindowState(size = DpSize(1100.dp, 800.dp)), title = "Bible") { App(model) }
    }
}
