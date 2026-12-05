package com.example.data.download

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.util.Log
import com.example.domain.model.DownloadExportFailure
import com.example.domain.model.DownloadExportResult
import com.example.domain.model.DownloadLocation
import java.io.File
import java.io.IOException

/**
 * 1.0.18: moving a finished episode file OUT of the app's private storage.
 *
 * Two callers share this file, so there is exactly one copy of the logic:
 * - the Downloads screen's "Save to phone" button (public Downloads only),
 * - the download worker, which publishes a finished download to the
 *   location the user picked in Settings (public Downloads or a custom
 *   SAF folder) right after the download completes.
 *
 * Everything here is a LOCAL byte copy — no network, no re-download — so
 * the copied file keeps every subtitle and audio track the original
 * carries (downloads are byte copies; see MediaContainer.kt). Copies
 * stream in 64 KB chunks, so a multi-gigabyte file never sits in memory
 * (only the 64 KB buffer is held).
 *
 * Why MediaStore / SAF and not a plain File in the public Downloads
 * folder: on Android 10+ (scoped storage, targetSdk 36) an app cannot
 * create files in shared storage with java.io.File — the write is
 * refused. The supported routes are MediaStore (public Downloads, no
 * permission needed for the app's own files) and the Storage Access
 * Framework (a folder the user picked, with a persisted URI permission).
 * On Android 9 and older (API < 29) MediaStore.Downloads does not exist,
 * so publishing there reports DESTINATION_UNAVAILABLE and the file
 * simply stays in private storage.
 *
 * All functions here do blocking I/O — callers must run them on
 * Dispatchers.IO (the worker already runs there; the repository wraps
 * its call with withContext(Dispatchers.IO)).
 */
private const val TAG = "DownloadPublisher"
private const val COPY_BUFFER_SIZE = 64 * 1024
private const val MAX_NAME_ATTEMPTS = 100

/** 1.0.32: published copies live in `Download/MehrAnime/` (public Downloads). */
const val PUBLIC_DOWNLOADS_SUBFOLDER = "MehrAnime"

/** Subtitle sidecar extensions a download may carry next to the video. */
private val SUBTITLE_SIDECAR_EXTENSIONS = listOf("srt", "vtt", "ass", "ssa")

/**
 * 1.0.32: readable publish name — "$title - قسمت $episode ($quality).$ext".
 * The title is sanitised for filesystems (illegal characters dropped,
 * whitespace collapsed, capped at 100 chars) so the file is safe on the
 * phone, on a USB stick and on a PC. Latin digits: players and file
 * managers sort them predictably, and Persian digits in a file name
 * break some players' subtitle matching.
 */
fun readableDownloadName(
  animeTitle: String,
  episodeNumber: Int,
  qualityLabel: String,
  extension: String,
): String {
  val title = sanitizeFileNameStem(animeTitle).takeIf { it.isNotBlank() } ?: "MehrAnime"
  val quality = qualityLabel.trim().takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
  val ext = extension.trim().trimStart('.').takeIf { it.isNotBlank() } ?: "mp4"
  return "$title - قسمت $episodeNumber$quality.$ext"
}

/** Drops filesystem-illegal characters, collapses whitespace, caps length. */
fun sanitizeFileNameStem(text: String): String {
  return text
    .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "")
    .replace(Regex("\\s+"), " ")
    .trim()
    .take(100)
}

/** The subtitle file sitting next to [video], if one exists (same stem). */
fun findSubtitleSidecar(video: File): File? {
  val dir = video.parentFile ?: return null
  val stem = video.nameWithoutExtension
  for (ext in SUBTITLE_SIDECAR_EXTENSIONS) {
    val candidate = File(dir, "$stem.$ext")
    if (candidate.exists() && candidate.isFile) return candidate
  }
  return null
}

private fun subtitleMimeType(file: File): String =
  when (file.extension.lowercase()) {
    "srt" -> "application/x-subrip"
    "vtt" -> "text/vtt"
    else -> "text/plain"
  }

/**
 * 1.0.70: deletes every subtitle sidecar next to [video] (same stem,
 * .srt/.vtt/.ass/.ssa). Used when a download is deleted or its stream
 * changes, so no orphan subtitle outlives its video.
 */
fun deleteSubtitleSidecars(video: File) {
  val dir = video.parentFile ?: return
  val stem = video.nameWithoutExtension
  for (ext in SUBTITLE_SIDECAR_EXTENSIONS) {
    File(dir, "$stem.$ext").takeIf { it.exists() }?.delete()
  }
}

/**
 * Collision-safe name: "episode.mkv" stays "episode.mkv" when free, else
 * "episode (2).mkv", "episode (3).mkv", … — the extension is kept intact
 * so players still recognise the container. Never silently overwrites.
 */
fun uniqueFileName(baseName: String, exists: (String) -> Boolean): String {
  if (!exists(baseName)) return baseName
  val dot = baseName.lastIndexOf('.')
  val stem = if (dot > 0) baseName.substring(0, dot) else baseName
  val ext = if (dot > 0) baseName.substring(dot) else ""
  for (i in 2..MAX_NAME_ATTEMPTS) {
    val candidate = "$stem ($i)$ext"
    if (!exists(candidate)) return candidate
  }
  return "$stem (${System.currentTimeMillis()})$ext"
}

/** MIME type from the file's real container first, extension second. */
fun mimeTypeForFile(file: File): String {
  detectContainerOf(file)?.let { return it.mimeType }
  return when (file.extension.lowercase()) {
    "mkv" -> "video/x-matroska"
    "mp4", "m4v" -> "video/mp4"
    "ts", "m2ts" -> "video/mp2t"
    "webm" -> "video/webm"
    else -> "video/mp4"
  }
}

/**
 * Copies [source] into the phone's public Downloads folder (MediaStore),
 * under `Download/MehrAnime/`, so it shows up in the file manager. The
 * copy is named [displayName] when given (the readable 1.0.32 name),
 * else after the source file, with a " (2)" suffix when that name is
 * already taken. A subtitle sidecar next to the source (same stem,
 * .srt/.vtt/.ass/.ssa — when one exists) is copied alongside it with
 * the same readable stem, so the external player finds it.
 */
fun exportToPublicDownloads(
  context: Context,
  source: File,
  displayName: String? = null,
): DownloadExportResult {
  if (!source.exists() || !source.isFile) {
    return DownloadExportResult.Failed(DownloadExportFailure.SOURCE_MISSING)
  }
  if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
    // MediaStore.Downloads (and RELATIVE_PATH) only exist from Android 10.
    return DownloadExportResult.Failed(DownloadExportFailure.DESTINATION_UNAVAILABLE)
  }
  // 1.0.70: lazy backfill — a file downloaded before 1.0.70 has no
  // sidecar yet; extract its Persian track now so the published copy
  // carries the subtitle too. Any failure only logs; the video alone
  // is still published. This runs on Dispatchers.IO (see the file
  // KDoc), like every other function here.
  if (findSubtitleSidecar(source) == null) {
    runCatching { extractPersianSidecar(source) }
  }
  val resolver = context.contentResolver
  val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/$PUBLIC_DOWNLOADS_SUBFOLDER"
  val name =
    uniqueFileName(displayName?.takeIf { it.isNotBlank() } ?: source.name) { candidate ->
      publicDownloadExists(resolver, candidate, relativePath)
    }
  val result = insertPublicDownload(resolver, name, mimeTypeForFile(source), source)
  if (result is DownloadExportResult.Saved) {
    findSubtitleSidecar(source)?.let { sidecar ->
      val stem = name.substringBeforeLast('.')
      val sidecarName =
        uniqueFileName("$stem.${sidecar.extension}") { candidate ->
          publicDownloadExists(resolver, candidate, relativePath)
        }
      insertPublicDownload(resolver, sidecarName, subtitleMimeType(sidecar), sidecar)
    }
  }
  return result
}

/** One MediaStore insert + streamed copy into the public Downloads folder. */
private fun insertPublicDownload(
  resolver: ContentResolver,
  displayName: String,
  mimeType: String,
  source: File,
): DownloadExportResult {
  val values =
    ContentValues().apply {
      put(MediaStore.Downloads.DISPLAY_NAME, displayName)
      put(MediaStore.Downloads.MIME_TYPE, mimeType)
      put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$PUBLIC_DOWNLOADS_SUBFOLDER")
      // IS_PENDING hides the half-written file from the file manager and
      // the media scanner until the copy is done.
      put(MediaStore.Downloads.IS_PENDING, 1)
    }
  val uri =
    runCatching { resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) }
      .getOrNull()
      ?: return DownloadExportResult.Failed(DownloadExportFailure.DESTINATION_UNAVAILABLE)
  return try {
    resolver.openOutputStream(uri)?.use { out ->
      source.inputStream().use { input -> input.copyTo(out, COPY_BUFFER_SIZE) }
    } ?: throw IOException("openOutputStream returned null")
    ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
      .let { done -> resolver.update(uri, done, null, null) }
    DownloadExportResult.Saved(displayName)
  } catch (e: Exception) {
    Log.w(TAG, "Copy to public Downloads failed", e)
    // Never leave a half-copied entry behind.
    runCatching { resolver.delete(uri, null, null) }
    DownloadExportResult.Failed(DownloadExportFailure.COPY_FAILED)
  }
}

/** True when a file with this display name already sits in [relativePath]. */
private fun publicDownloadExists(
  resolver: ContentResolver,
  displayName: String,
  relativePath: String,
): Boolean {
  return runCatching {
    resolver.query(
      MediaStore.Downloads.EXTERNAL_CONTENT_URI,
      arrayOf(MediaStore.Downloads._ID),
      "${MediaStore.Downloads.DISPLAY_NAME} = ? AND " +
        "${MediaStore.MediaColumns.RELATIVE_PATH} = ?",
      arrayOf(displayName, "$relativePath/"),
      null,
    )?.use { cursor -> cursor.count > 0 } ?: false
  }.getOrDefault(false)
}

/**
 * Copies [source] into the user's SAF folder ([treeUriString] is the
 * persisted tree URI string from Settings). The folder may have been
 * deleted or its permission revoked since it was picked — both report
 * DESTINATION_UNAVAILABLE so the caller falls back to private storage.
 */
fun exportToCustomFolder(
  context: Context,
  treeUriString: String,
  source: File,
  displayName: String? = null,
): DownloadExportResult {
  if (!source.exists() || !source.isFile) {
    return DownloadExportResult.Failed(DownloadExportFailure.SOURCE_MISSING)
  }
  val treeUri =
    runCatching { Uri.parse(treeUriString) }.getOrNull()
      ?: return DownloadExportResult.Failed(DownloadExportFailure.DESTINATION_UNAVAILABLE)
  // 1.0.70: lazy backfill, like the public-Downloads copy above — a
  // file downloaded before 1.0.70 gets its Persian sidecar now.
  if (findSubtitleSidecar(source) == null) {
    runCatching { extractPersianSidecar(source) }
  }
  val resolver = context.contentResolver
  val hasWritePermission =
    resolver.persistedUriPermissions.any { it.uri == treeUri && it.isWritePermission }
  if (!hasWritePermission) {
    return DownloadExportResult.Failed(DownloadExportFailure.DESTINATION_UNAVAILABLE)
  }
  return try {
    val treeDocumentUri =
      DocumentsContract.buildDocumentUriUsingTree(
        treeUri,
        DocumentsContract.getTreeDocumentId(treeUri),
      )
    val existingNames = existingChildNames(resolver, treeUri)
    val name =
      uniqueFileName(displayName?.takeIf { it.isNotBlank() } ?: source.name) {
        it in existingNames
      }
    val documentUri =
      DocumentsContract.createDocument(resolver, treeDocumentUri, mimeTypeForFile(source), name)
        ?: return DownloadExportResult.Failed(DownloadExportFailure.DESTINATION_UNAVAILABLE)
    try {
      resolver.openOutputStream(documentUri)?.use { out ->
        source.inputStream().use { input -> input.copyTo(out, COPY_BUFFER_SIZE) }
      } ?: throw IOException("openOutputStream returned null")
    } catch (e: Exception) {
      runCatching { DocumentsContract.deleteDocument(resolver, documentUri) }
      throw e
    }
    // The provider may have adjusted the name; report the real one.
    val savedName = readDisplayName(resolver, documentUri) ?: name
    // 1.0.32: subtitle sidecar (when present) travels with the same
    // readable stem, like the public-Downloads copy above.
    findSubtitleSidecar(source)?.let { sidecar ->
      val stem = savedName.substringBeforeLast('.')
      val sidecarName =
        uniqueFileName("$stem.${sidecar.extension}") {
          it in existingChildNames(resolver, treeUri)
        }
      runCatching {
        DocumentsContract.createDocument(
            resolver,
            treeDocumentUri,
            subtitleMimeType(sidecar),
            sidecarName,
          )
          ?.let { sidecarDoc ->
            resolver.openOutputStream(sidecarDoc)?.use { out ->
              sidecar.inputStream().use { input -> input.copyTo(out, COPY_BUFFER_SIZE) }
            }
          }
      }
    }
    DownloadExportResult.Saved(savedName)
  } catch (e: SecurityException) {
    Log.w(TAG, "Custom folder permission revoked", e)
    DownloadExportResult.Failed(DownloadExportFailure.DESTINATION_UNAVAILABLE)
  } catch (e: java.io.FileNotFoundException) {
    Log.w(TAG, "Custom folder no longer exists", e)
    DownloadExportResult.Failed(DownloadExportFailure.DESTINATION_UNAVAILABLE)
  } catch (e: IllegalArgumentException) {
    Log.w(TAG, "Custom folder URI is no longer valid", e)
    DownloadExportResult.Failed(DownloadExportFailure.DESTINATION_UNAVAILABLE)
  } catch (e: IllegalStateException) {
    Log.w(TAG, "Custom folder is no longer usable", e)
    DownloadExportResult.Failed(DownloadExportFailure.DESTINATION_UNAVAILABLE)
  } catch (e: Exception) {
    Log.w(TAG, "Copy to custom folder failed", e)
    DownloadExportResult.Failed(DownloadExportFailure.COPY_FAILED)
  }
}

/** Display names of the documents already in the SAF tree (best effort). */
private fun existingChildNames(resolver: ContentResolver, treeUri: Uri): Set<String> {
  return runCatching {
    val childrenUri =
      DocumentsContract.buildChildDocumentsUriUsingTree(
        treeUri,
        DocumentsContract.getTreeDocumentId(treeUri),
      )
    val names = mutableSetOf<String>()
    resolver.query(
      childrenUri,
      arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
      null,
      null,
      null,
    )?.use { cursor ->
      val index = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
      if (index >= 0) {
        while (cursor.moveToNext()) {
          cursor.getString(index)?.let { names.add(it) }
        }
      }
    }
    names
  }.getOrDefault(emptySet())
}

/** The display name of one SAF document (best effort). */
private fun readDisplayName(resolver: ContentResolver, documentUri: Uri): String? {
  return runCatching {
    resolver.query(
      documentUri,
      arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
      null,
      null,
      null,
    )?.use { cursor ->
      if (!cursor.moveToFirst()) {
        null
      } else {
        val index = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        if (index >= 0) cursor.getString(index) else null
      }
    }
  }.getOrNull()
}

/**
 * Publishes a finished download to the location in Settings. Returns null
 * when there is nothing to do (PRIVATE — the file already lives there).
 * Callers that must never fail (the download worker) treat any [Failed]
 * as "keep the private file": the download stays COMPLETED and the user
 * can export it by hand from Downloads.
 */
fun publishFinishedDownload(
  context: Context,
  finishedFile: File,
  location: DownloadLocation,
  customFolderUri: String?,
  displayName: String? = null,
): DownloadExportResult? {
  return when (location) {
    DownloadLocation.PRIVATE -> null
    DownloadLocation.PUBLIC_DOWNLOADS ->
      exportToPublicDownloads(context, finishedFile, displayName)
    DownloadLocation.CUSTOM_FOLDER -> {
      val uriString = customFolderUri?.takeIf { it.isNotBlank() }
        ?: return DownloadExportResult.Failed(DownloadExportFailure.DESTINATION_UNAVAILABLE)
      exportToCustomFolder(context, uriString, finishedFile, displayName)
    }
  }
}
