package com.example

import android.app.Application

class MehrAnimeApp : Application() {
  override fun onCreate() {
    super.onCreate()
    CrashLogger.install(this)
  }
}
