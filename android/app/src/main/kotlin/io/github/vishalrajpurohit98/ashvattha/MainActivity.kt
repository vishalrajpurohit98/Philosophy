package io.github.vishalrajpurohit98.ashvattha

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
        setContent {
            val dark = isDark(model.theme)
            LaunchedEffect(dark) {
                val bar = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(bar, bar)
            }
            AppTheme(dark) { App(model) }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) model.quiet()
    }
}
