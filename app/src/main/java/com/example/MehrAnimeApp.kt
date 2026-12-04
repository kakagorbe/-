package com.example

import android.app.Application
import android.content.Context
import com.example.data.remote.common.AdultProxyJvmAuthenticator
import com.example.data.remote.common.DiagLogger
import com.example.data.remote.common.NetworkModule

class MehrAnimeApp : Application() {

  // Apply the saved language to the application context as well, so strings
  // read through applicationContext (e.g. the Settings toasts) use the
  // language the user picked, not the system language. See LocaleHelper
  // in MainActivity.kt for why this is done without AppCompatDelegate.
  override fun attachBaseContext(base: Context) {
    super.attachBaseContext(LocaleHelper.wrap(base))
  }

  override fun onCreate() {
    super.onCreate()
    CrashLogger.install(this)
    // 1.0.46: reads the persisted diagnostics flag — the logger is
    // OFF unless the user turned it on in Settings.
    DiagLogger.init(this)
    // 1.0.41: same adult-proxy selector as the JVM default, so
    // HttpURLConnection users (HanimeWebSigner's homepage fetch) route
    // adult hosts through the proxy too. Non-adult hosts are unaffected.
    NetworkModule.installDefaultProxySelector()
    // 1.0.41: JVM default authenticator for SOCKS5 proxy logins
    // (OkHttp never asks its own authenticator for SOCKS). Answers
    // only for known proxy hosts — everything else gets null.
    AdultProxyJvmAuthenticator.install()
  }
}
