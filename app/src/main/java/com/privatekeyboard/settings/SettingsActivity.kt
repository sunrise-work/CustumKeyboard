package com.privatekeyboard.settings

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.privatekeyboard.toolbar.ToolbarConfig
import com.privatekeyboard.ui.settings.SettingsScreen
import androidx.compose.foundation.layout.fillMaxSize
import com.privatekeyboard.ui.theme.KeyboardTheme

class SettingsActivity : ComponentActivity() {

    private lateinit var toolbarConfig: ToolbarConfig

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        KeyboardSettings.init(this)
        toolbarConfig = ToolbarConfig(this)

        setContent {
            KeyboardTheme(mode = KeyboardSettings.themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    SettingsScreen(toolbarConfig = toolbarConfig)
                }
            }
        }
    }
}
