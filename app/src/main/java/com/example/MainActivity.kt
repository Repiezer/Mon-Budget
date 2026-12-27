package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.example.ui.AppNavigation
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.ThemePreferences

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    ThemePreferences.init(applicationContext)
    enableEdgeToEdge()
    setContent {
      val selectedTheme by ThemePreferences.selectedTheme.collectAsState()
      MyApplicationTheme(appTheme = selectedTheme) {
        AppNavigation()
      }
    }
  }
}
