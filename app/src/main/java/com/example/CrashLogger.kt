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
 * 1.0.30: the log is written at crash time into the public Downloads
 * folder as `mehr-anime-crash-yyyyMMdd-HHmmss.txt` (MediaStore Downloads
 * collection, API 29+ — no permission needed for the app's own files),
 * so Amin can find it in his file manager and send it. The latest 3
 * public files are kept; older ones are deleted. On API < 29 (minSdk 24)
 * the public copy goes to the app-specific external Downloads dir
 * instead (no WRITE_EXTERNAL_STORAGE is requested for the modern path).
 * The latest log is also kept in the app's internal files dir as
 * crash-log.txt (latest 3 kept: crash-log.txt, crash-log-2.txt,
 * crash-log-3.txt) — the About screen's share button falls back to it.
 * The previous system handler is still called, so the app still closes
 * the way Android normally closes a crashing app.
 *
 * 1.0.31: the catcher is OFF by default — Amin turns it on in Settings
 * (see [isEnabled]/[setEnabled]) only when a crash needs diagnosing.
 * When off, no log file is created at all: turn it on, reproduce the
 * crash, and the file appears in Downloads.
 */
object CrashLogger {
  const val FILE_NAME = "crash-log.txt"
  private const val PUBLIC_FILE_PREFIX = "mehr-anime-crash-"
  private const val MAX_KEPT_LOGS = 3

  // 1.0.31: one flag in SharedPreferences — a synchronous read fits
  // Application.onCreate (DataStore's async read does not), and no new
  // dependency is introduced. Default OFF.
  private const val PREFS_NAME = "crash_logger_prefs"
  private const val KEY_ENABLED = "crash_log_enabled"

  @Volatile
  private var installed = false

  @Volatile
  private var previousHandler: Thread.UncaughtExceptionHandler? = null

  /** Synchronous read — safe from Application.onCreate. Default OFF. */
  fun isEnabled(context: Context): Boolean =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .getBoolean(KEY_ENABLED, false)

  /**
   * 1.0.31: called from the Settings toggle. ON installs the handler
   * immediately (no restart); OFF restores the previous default handler
   * immediately. The flag is persisted first, so an install() in a fresh
   * process sees the new value.
   */
  fun setEnabled(context: Context, enabled: Boolean) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit().putBoolean(KEY_ENABLED, enabled).apply()
    if (enabled) install(context) else uninstall()
  }

  fun install(context: Context) {
    // 1.0.30: install() is called from both MehrAnimeApp and MainActivity —
    // installing twice would run the handler twice per crash (two log
    // files, rotation churn). The second call is a no-op.
    if (installed) return
    // 1.0.31: default OFF — install only when the user opted in via
    // Settings. This gates BOTH call sites (MehrAnimeApp + MainActivity)
    // in one place. (apply() updates the in-memory prefs synchronously,
    // so setEnabled(true) -> install() sees the new value.)
    if (!isEnabled(context)) return
    installed = true
    // 1.0.31: the handler lives in this static object — never capture an
    // Activity context (setEnabled is called from Settings with one).
    val appContext = context.applicationContext
    previousHandler = Thread.getDefaultUncaughtExceptionHandler()
    val previous = previousHandler
    Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
      runCatching { writeLog(appContext, thread, throwable) }
      previous?.uncaughtException(thread, throwable)
        ?: runCatching { android.os.Process.killProcess(android.os.Process.myPid()) }
    }
  }

  /**
   * 1.0.31: restores the handler that was active before install().
   * No-op when not installed.
   */
  fun uninstall() {
    if (!installed) return
    installed = false
    Thread.setDefaultUncaughtExceptionHandler(previousHandler)
    previousHandler = null
  }

  fun logFile(context: Context): File = File(context.filesDir, FILE_NAME)

  fun externalLogFile(context: Context): File? =
    runCatching {
      val dir = context.getExternalFilesDir(null) ?: return@runCatching null
      File(dir, FILE_NAME)
    }.getOrNull()

  /**
   * 1.0.30: the newest public crash file in Downloads, if any — the file
   * the About screen shares. API 29+: MediaStore Downloads; older
   * Android returns null and the caller falls back to [logFile] shared
   * through the FileProvider. Never throws.
   */
  fun latestPublicLogUri(context: Context): Uri? =
    runCatching {
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@runCatching null
      val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
      context.contentResolver.query(
        collection,
        arrayOf(MediaStore.Downloads._ID),
        "${MediaStore.Downloads.DISPLAY_NAME} LIKE ?",
        arrayOf("$PUBLIC_FILE_PREFIX%"),
        "${MediaStore.Downloads.DATE_ADDED} DESC",
      )?.use { cursor ->
        if (cursor.moveToFirst()) {
          Uri.withAppendedPath(collection, cursor.getLong(0).toString())
        } else {
          null
        }
      }
    }.getOrNull()

  private fun writeLog(context: Context, thread: Thread, throwable: Throwable) {
    val now = Date()
    val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(now)
    val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(now)
    val text = buildString {
      appendLine("Mehr Anime crash log")
      appendLine("time: $time")
      appendLine("app: ${BuildConfig.VERSION_NAME} (versionCode ${BuildConfig.VERSION_CODE})")
      appendLine("android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
      appendLine("device: ${Build.BRAND} ${Build.MODEL}")
      appendLine("thread: ${thread.name}")
      appendLine("---")
      appendLine(stackTraceText(throwable))
    }
    // Internal latest-3 rotation (the About share fallback reads crash-log.txt).
    runCatching {
      val dir = context.filesDir
      File(dir, "crash-log-3.txt").delete()
      File(dir, "crash-log-2.txt").renameTo(File(dir, "crash-log-3.txt"))
      File(dir, FILE_NAME).renameTo(File(dir, "crash-log-2.txt"))
      File(dir, FILE_NAME).writeText(text)
    }
    runCatching { externalLogFile(context)?.writeText(text) }
    // Public Downloads copy — the file Amin sends. Never throws.
    runCatching { writePublicLog(context, text, stamp) }
  }

  /**
   * 1.0.30: one timestamped file in the public Downloads folder, so the
   * crash is findable in a normal file manager. API 29+ uses MediaStore
   * (no permission); older Android uses the app-specific external
   * Downloads dir. Keeps only the latest [MAX_KEPT_LOGS] public files.
   */
  private fun writePublicLog(context: Context, text: String, stamp: String) {
    val fileName = "$PUBLIC_FILE_PREFIX$stamp.txt"
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val resolver = context.contentResolver
      val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
      val values = ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, fileName)
        put(MediaStore.Downloads.MIME_TYPE, "text/plain")
        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
      }
      val uri = resolver.insert(collection, values) ?: return
      resolver.openOutputStream(uri)?.use { out ->
        out.write(text.toByteArray(Charsets.UTF_8))
      } ?: return
      prunePublicLogs(context)
    } else {
      val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return
      File(dir, fileName).writeText(text)
    }
  }

  private fun prunePublicLogs(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
    val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
    context.contentResolver.query(
      collection,
      arrayOf(MediaStore.Downloads._ID),
      "${MediaStore.Downloads.DISPLAY_NAME} LIKE ?",
      arrayOf("$PUBLIC_FILE_PREFIX%"),
      "${MediaStore.Downloads.DATE_ADDED} DESC",
    )?.use { cursor ->
      var index = 0
      while (cursor.moveToNext()) {
        if (index >= MAX_KEPT_LOGS) {
          context.contentResolver.delete(
            Uri.withAppendedPath(collection, cursor.getLong(0).toString()),
            null,
            null,
          )
        }
        index++
      }
    }
  }

  private fun stackTraceText(throwable: Throwable): String {
    val writer = java.io.StringWriter()
    throwable.printStackTrace(java.io.PrintWriter(writer))
    return writer.toString()
  }
}
