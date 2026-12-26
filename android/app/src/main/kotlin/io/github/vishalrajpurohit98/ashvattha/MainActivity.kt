package io.github.vishalrajpurohit98.ashvattha

import kotlin.concurrent.thread
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import io.github.vishalrajpurohit98.ashvattha.ui.App
import io.github.vishalrajpurohit98.ashvattha.ui.AppTheme
import io.github.vishalrajpurohit98.ashvattha.ui.isDark

class MainActivity : ComponentActivity() {
    private val model: AppModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) follow(intent)
        val app = applicationContext; thread { DailyWidget.refresh(app) }
        setContent {
            val dark = isDark(model.theme)
            LaunchedEffect(dark) {
                val bar = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(bar, bar)
            }
            AppTheme(dark) { App(model) }
        }
    }

    /** The widget and the reminder ask for one card. */
    private fun follow(i: Intent?) { i?.getStringExtra(OPEN)?.let { model.request = it } }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent); follow(intent) }

    override fun onStart() { super.onStart(); model.newDay() }
    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) model.quiet()
    }

    companion object { const val OPEN = "open" }
}
