package com.example

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.SettingsDataStoreRepository
import com.example.data.remote.anilist.CoilImageConfig
import com.example.domain.model.AppLanguage
import com.example.domain.model.toLocale
import com.example.ui.navigation.MainShell
import com.example.ui.theme.MehrAnimeTheme
import com.example.ui.viewmodel.ThemeViewModel
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Applies the language the user picked in Settings to every [Context].
 *
 * Why this exists: the saved language used to be written to DataStore and
 * nothing ever read it back into a [Locale] — MainActivity only flipped the
 * layout direction, so every string stayed in the old language (and, with a
 * single Persian strings.xml, stayed Persian). There is no androidx.appcompat
 * dependency in this project and adding one is out of scope, so the locale is
 * applied with the plain framework API instead of
 * AppCompatDelegate.setApplicationLocales:
 *
 *  - [wrap] is called from [Application.attachBaseContext] /
 *    [ComponentActivity.attachBaseContext] and returns a context whose
 *    configuration carries the saved locale, so all resources (strings,
 *    layouts, drawables) load in that language from the first frame.
 *  - When the user changes the language while the app is running, MainActivity
 *    observes the new value and calls [ComponentActivity.recreate] once; the
 *    next creation goes through [wrap] again with the new locale.
 *
 * The saved language is read synchronously with a 1.5 s cap because
 * attachBaseContext runs before any coroutine scope exists. DataStore reads
 * its file on Dispatchers.IO, so this only blocks briefly on a local file;
 * any failure (or timeout) falls back to Persian, the app default.
 */
internal object LocaleHelper {

  fun loadSavedLanguage(context: Context): AppLanguage {
    return try {
      runBlocking {
        withTimeoutOrNull(1_500L) {
          SettingsDataStoreRepository(context.applicationContext ?: context)
            .settingsFlow
            .first()
            .language
        } ?: AppLanguage.PERSIAN
      }
    } catch (_: Exception) {
      AppLanguage.PERSIAN
    }
  }

  fun wrap(context: Context): Context {
    val locale = loadSavedLanguage(context).toLocale()
    Locale.setDefault(locale)
    val config = Configuration(context.resources.configuration)
    config.setLocale(locale)
    config.setLayoutDirection(locale)
    return context.createConfigurationContext(config)
  }

  fun currentLocale(context: Context): Locale {
    val locales = context.resources.configuration.locales
    return if (locales.isEmpty) Locale.getDefault() else locales[0] ?: Locale.getDefault()
  }
}

class MainActivity : ComponentActivity() {

  override fun attachBaseContext(newBase: Context) {
    super.attachBaseContext(LocaleHelper.wrap(newBase))
  }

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

      // Language change while running: the activity was created with the old
      // locale, so recreate once. attachBaseContext then wraps the new
      // creation with the new locale and every stringResource reloads.
      // On a fresh start the locale already matches (attachBaseContext ran),
      // so this is a no-op and never loops. The splash does not replay:
      // splashFinished is rememberSaveable and survives the recreation.
      // Note: recreation resets the navigation back stack to Home.
      LaunchedEffect(userSettings.language) {
        val current = LocaleHelper.currentLocale(this@MainActivity)
        if (current.language != userSettings.language.toLocale().language) {
          recreate()
        }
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
