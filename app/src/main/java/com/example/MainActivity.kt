package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.game.GameViewModel
import com.example.ui.game.InkfireApp
import com.example.ui.theme.ArenaThemeMode
import com.example.ui.theme.InkfireTheme

class MainActivity : ComponentActivity() {
    private val gameViewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val themeMode by gameViewModel.themeMode.collectAsStateWithLifecycle()

            LaunchedEffect(themeMode) {
                val style = if (themeMode == ArenaThemeMode.NOIR) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            InkfireTheme(themeMode = themeMode) {
                InkfireApp(viewModel = gameViewModel)
            }
        }
    }
}
