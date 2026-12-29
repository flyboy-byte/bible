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
        model.put(
            Thought(id = "c", title = "1. Peace among brethren", kind = "Constitution", body = "Be slow to speak. James 1:19. See [[1. The new birth]].", updated = 1),
            Thought(id = "b", title = "2. Baptism", kind = "Faith", body = "On confession of faith, after [[1. The new birth]]. Acts 2:38", updated = 2),
            Thought(id = "a", title = "1. The new birth", kind = "Faith", body = "A man must be born again: John 3:3, 2 Cor 5:17.\nIt shows in the life that follows, Galatians 5:22-23.\n\nSee [[2. Baptism]].", updated = 3),
        )
        model.setup()
        ImageComposeScene(width * 2, height * 2, Density(2f)) { App(model) }.use { scene ->
            repeat(30) { scene.render(it * 16_000_000L); Thread.sleep(100) }
            File(out, "$name.png").writeBytes(scene.render(1_000_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes)
        }
    }
    shot("phone-thoughts", 390, 800) {}
    shot("phone-thought", 390, 800) { open = thoughts.first { it.title == "1. The new birth" } }
    shot("phone-read", 390, 800) { read(42, 2, 16) }
    shot("phone-marks", 390, 800) { toggle(FAVORITE, Place(42, 2, 16)); toggle(BOOKMARK, Place(42, 2, 17)); read(42, 2, 16) }
    shot("phone-daily", 390, 800) { toggleRead(0, 0); toggleRead(0, 1); side = "Bible"; bibleTab = "Daily" }
    shot("phone-reading", 390, 800) { side = "Bible"; bibleTab = "Daily"; update(prefs.copy(pinned = "Peace")) }
    shot("phone-writing", 390, 800) { write(thoughts.first { it.id == "a" }); keep(draft!!.insert(" Romans 6:4")) }
    shot("phone-options", 390, 800) { side = "Bible"; page = Page.OPTIONS }
    shot("phone-class", 390, 800) { side = "Bible"; bibleTab = "Class" }
    shot("desktop", 1100, 760) { open = thoughts.first { it.title == "1. The new birth" }; read(42, 2) }
}
