package com.example

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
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
 * Since 1.0.7 the latest log is also copied to the Downloads folder as
 * crash-log.txt on every launch, because Android/data is not browsable
 * with a normal file manager on modern Android.
 * The previous system handler is still called, so the app still closes
 * the way Android normally closes a crashing app.
 */
object CrashLogger {
  const val FILE_NAME = "crash-log.txt"

  fun install(context: Context) {
    // 1.0.7: make the latest crash log reachable — copy it to Downloads
    // on every launch (Android/data is not browsable). Never throws.
    runCatching { copyLogToDownloads(context) }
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

  /**
   * Copies the latest crash log (if any) into the phone's Downloads folder
   * as crash-log.txt, so the user can find and share it with a normal file
   * manager. Runs on every launch from [install]; deletes any older copy
   * first so there is always exactly one file. MediaStore (API 29+) needs
   * no permission. Never throws.
   */
  fun copyLogToDownloads(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
    return runCatching {
      val source = logFile(context)
      if (!source.exists()) return@runCatching false
      val resolver = context.contentResolver
      val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
      // Delete any older copy so Downloads keeps exactly one crash-log.txt.
      resolver.query(
        collection,
        arrayOf(MediaStore.Downloads._ID),
        "${MediaStore.Downloads.DISPLAY_NAME} = ?",
        arrayOf(FILE_NAME),
        null,
      )?.use { cursor ->
        while (cursor.moveToNext()) {
          val id = cursor.getLong(0)
          resolver.delete(
            Uri.withAppendedPath(collection, id.toString()),
            null,
            null,
          )
        }
      }
      val values = ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, FILE_NAME)
        put(MediaStore.Downloads.MIME_TYPE, "text/plain")
        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
      }
      val uri = resolver.insert(collection, values) ?: return@runCatching false
      resolver.openOutputStream(uri)?.use { out ->
        source.inputStream().use { input -> input.copyTo(out) }
      } ?: return@runCatching false
      true
    }.getOrDefault(false)
  }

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
