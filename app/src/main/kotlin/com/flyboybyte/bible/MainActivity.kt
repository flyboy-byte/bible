package com.flyboybyte.bible

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.core.view.WindowCompat

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val model = Model(filesDir)
        setContent {
            // Dark status bar icons on paper, light ones on the lamp page.
            LaunchedEffect(model.prefs.palette) {
                val light = model.prefs.palette != "Lamp"
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = light
                    isAppearanceLightNavigationBars = light
                }
            }
            CompositionLocalProvider(LocalBack provides { back -> BackHandler(onBack = back) }) { App(model) }
        }
    }
}
