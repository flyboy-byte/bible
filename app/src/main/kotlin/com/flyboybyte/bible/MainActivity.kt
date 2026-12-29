package com.flyboybyte.bible

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.core.view.WindowCompat

class MainActivity : ComponentActivity() {
    private var current: Model? = null

    override fun onResume() {
        super.onResume()
        current?.refresh()
        Updater.check(this)
    }

    /** A tapped notification while the app is already running. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        current?.let { openVerse(it, intent) }
    }

    private fun openVerse(model: Model, intent: Intent) {
        val book = intent.getIntExtra("book", -1)
        if (book >= 0) model.read(book, intent.getIntExtra("chapter", 0), intent.getIntExtra("verse", 0))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val model = Model(filesDir)
        if (savedInstanceState == null) openVerse(model, intent)
        current = model
        val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
        val remind: (List<Int>) -> Unit = { times ->
            if (times.isNotEmpty() && Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            Reminders.schedule(this, times)
        }
        Reminders.schedule(this, model.prefs.times)
        var chosen: ((String, () -> String) -> Unit)? = null
        val opener = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                val name = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "mine.json"
                chosen?.invoke(name) { contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() } }
            }
        }
        val pick: ((String, () -> String) -> Unit) -> Unit = { then ->
            chosen = then
            opener.launch(arrayOf("*/*"))
        }
        Updater.load(this)
        Updater.schedule(this)
        setContent {
            // Dark status bar icons on paper, light ones on the lamp page.
            LaunchedEffect(model.prefs.palette) {
                val light = model.prefs.palette != "Lamp"
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = light
                    isAppearanceLightNavigationBars = light
                }
            }
            CompositionLocalProvider(
                LocalBack provides { back -> BackHandler(onBack = back) },
                LocalReminder provides remind,
                LocalPickFile provides pick,
                LocalBanner provides { UpdateBanner() },
                LocalAbout provides { UpdateSettings() },
            ) { App(model) }
        }
    }
}
