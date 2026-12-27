package com.flyboybyte.bible

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import org.jetbrains.skia.EncodedImageFormat
import java.io.File

/** `./gradlew :desktop:shots -Pout=<dir>` draws the screens to PNG files, to look at without a window. */
fun main(args: Array<String>) {
    val out = File(args.single()).apply { mkdirs() }
    fun shot(name: String, width: Int, height: Int, setup: Model.() -> Unit) {
        val model = Model(File(out, "data-$name").apply { deleteRecursively() })
        val first = Thought(title = "The new birth", kind = "Faith", body = "Example text. Born again: John 3:3, 2 Cor 5:17.\nSee [[Baptism]] and https://example.org")
        model.put(first, Thought(title = "Baptism", kind = "Faith", body = "After [[The new birth]]. Acts 2:38"))
        model.setup()
        ImageComposeScene(width * 2, height * 2, Density(2f)) { App(model) }.use { scene ->
            repeat(30) { scene.render(it * 16_000_000L); Thread.sleep(100) }
            File(out, "$name.png").writeBytes(scene.render(1_000_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes)
        }
    }
    shot("phone-thoughts", 390, 800) {}
    shot("phone-thought", 390, 800) { open = thoughts.first { it.title == "The new birth" } }
    shot("phone-read", 390, 800) { read(42, 2, 16) }
    shot("phone-marks", 390, 800) { toggle(FAVORITE, Place(42, 2, 16)); toggle(BOOKMARK, Place(42, 2, 17)); read(42, 2, 16) }
    shot("phone-daily", 390, 800) { toggleRead(0, 0); toggleRead(0, 1); side = "Bible"; bibleTab = "Daily" }
    shot("phone-reading", 390, 800) { side = "Bible"; bibleTab = "Daily"; update(prefs.copy(pinned = "Peace")) }
    shot("phone-class", 390, 800) { side = "Bible"; bibleTab = "Class" }
    shot("desktop", 1100, 760) { open = thoughts.first { it.title == "The new birth" }; read(42, 2) }
}
