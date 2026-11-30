package com.example

import android.content.Context
import android.os.Build
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Saves uncaught crashes to a plain-text file the user can share,
 * without needing Developer options or a computer.
 *
 * File location on the phone (file manager):
 *   Android/data/com.example/files/crash-log.txt
 * A copy is also kept in the app's internal files dir as crash-log.txt.
 * The previous system handler is still called, so the app still closes
 * the way Android normally closes a crashing app.
 */
object CrashLogger {
  const val FILE_NAME = "crash-log.txt"

  fun install(context: Context) {
    val previous = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
      runCatching { writeLog(context, thread, throwable) }
      previous?.uncaughtException(thread, throwable)
        ?: runCatching { android.os.Process.killProcess(android.os.Process.myPid()) }
    }
  }

  fun logFile(context: Context): File = File(context.filesDir, FILE_NAME)

  fun externalLogFile(context: Context): File? =
    runCatching {
      val dir = context.getExternalFilesDir(null) ?: return@runCatching null
      File(dir, FILE_NAME)
    }.getOrNull()

  private fun writeLog(context: Context, thread: Thread, throwable: Throwable) {
    val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
    val text = buildString {
      appendLine("Mehr Anime crash log")
      appendLine("time: $time")
      appendLine("android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
      appendLine("device: ${Build.BRAND} ${Build.MODEL}")
      appendLine("thread: ${thread.name}")
      appendLine("---")
      appendLine(stackTraceText(throwable))
    }
    runCatching { logFile(context).writeText(text) }
    runCatching { externalLogFile(context)?.writeText(text) }
  }

  private fun stackTraceText(throwable: Throwable): String {
    val writer = java.io.StringWriter()
    throwable.printStackTrace(java.io.PrintWriter(writer))
    return writer.toString()
  }
}
