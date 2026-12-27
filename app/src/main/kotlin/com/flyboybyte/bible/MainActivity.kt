package com.flyboybyte.bible

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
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
        val remind: (Int) -> Unit = { minutes ->
            if (minutes >= 0 && Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            Reminders.schedule(this, minutes)
        }
        Reminders.schedule(this, model.prefs.remindAt)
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
            ) { App(model) }
        }
    }
}
