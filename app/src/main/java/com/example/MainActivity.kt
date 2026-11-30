package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.SettingsDataStoreRepository
import com.example.data.remote.anilist.CoilImageConfig
import com.example.domain.model.AppLanguage
import com.example.ui.navigation.MainShell
import com.example.ui.theme.MehrAnimeTheme
import com.example.ui.viewmodel.ThemeViewModel

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    CrashLogger.install(applicationContext)
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    CoilImageConfig.install(applicationContext)

    val settingsRepository = SettingsDataStoreRepository(applicationContext)

    setContent {
      val themeViewModel: ThemeViewModel =
        viewModel(factory = ThemeViewModel.Factory(settingsRepository))
      val userSettings by themeViewModel.settings.collectAsStateWithLifecycle()

      SideEffect {
        CoilImageConfig.isDataSaverEnabled = userSettings.dataSaverEnabled
      }

      MehrAnimeTheme(
        themeMode = userSettings.themeMode,
        fontStyle = userSettings.fontStyle,
        layoutDirection =
          if (userSettings.language == AppLanguage.ENGLISH) LayoutDirection.Ltr
          else LayoutDirection.Rtl,
        numberFormatMode = userSettings.numberFormatMode,
        language = userSettings.language,
      ) {
        MainShell(
          settings = userSettings,
          onSelectTheme = themeViewModel::setThemeMode,
        )
      }
    }
  }
}
