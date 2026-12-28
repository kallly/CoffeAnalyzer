package io.github.kallly.coffeeanalyzer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kallly.coffeeanalyzer.ui.AppNav
import io.github.kallly.coffeeanalyzer.ui.theme.CoffeeTheme
import io.github.kallly.coffeeanalyzer.ui.theme.palette

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as CoffeeApp).container
        setContent {
            val settings by container.settings.flow.collectAsStateWithLifecycle(null)
            val s = settings ?: return@setContent
            val dark = palette(s.theme, isSystemInDarkTheme()).dark
            LaunchedEffect(dark) {
                val clear = android.graphics.Color.TRANSPARENT
                val style = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
                enableEdgeToEdge(style, style)
            }
            CoffeeTheme(s.theme) { AppNav(container, s) }
        }
    }
}
