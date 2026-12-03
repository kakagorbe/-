package com.example.data.download

import android.media.MediaMetadataRetriever
import java.io.File

/**
 * 1.0.16: the real container of a downloaded episode file.
 *
 * What the sources actually serve (verified by reading the first bytes
 * of live files on 2026-12-03, NOT by trusting the URL or the
 * Content-Type):
 * - Filmjoo direct links end in ".mp4" but the bytes are Matroska
 *   (EBML magic 1A 45 DF A3, DocType "matroska") — both hard-sub and
 *   soft-sub files. The soft-sub file carries an embedded S_TEXT/UTF8
 *   subtitle track and one Vorbis audio track (language "jpn").
 * - animex links are .mkv x265 with the Persian soft-sub already
 *   embedded in the file.
 * - Bolbol Jan links are real MP4 (ftyp "isom"), with no embedded
 *   subtitle track in the header sample.
 *
 * The download worker used to save EVERYTHING as ".mp4" — so an mkv
 * file reached MX Player / VLC wearing a .mp4 name, and players that
 * key their track detection off the extension (MX Player does) never
 * offered the embedded subtitle or audio tracks. This helper sniffs
 * the container from the file's own magic bytes so the saved file gets
 * its true extension and the external-player intent gets its true MIME
 * type.
 *
 * No re-encode, no remux, no new dependency: downloads are byte
 * copies, so every audio track the source file carries is preserved
 * exactly as-is. That is also why no muxing step exists in 1.0.16 —
 * every source file that HAS a subtitle already carries it inside
 * the container (see the per-source table in the 1.0.16 manifest).
 */
enum class MediaContainer(val extension: String, val mimeType: String) {
  MATROSKA("mkv", "video/x-matroska"),
  MP4("mp4", "video/mp4"),
}

/** Sniffs the container from the first bytes of a file; null when unknown. */
fun detectContainerFromHeader(header: ByteArray): MediaContainer? {
  // EBML: 1A 45 DF A3 — Matroska / WebM.
  if (header.size >= 4 &&
    header[0] == 0x1A.toByte() &&
    header[1] == 0x45.toByte() &&
    header[2] == 0xDF.toByte() &&
    header[3] == 0xA3.toByte()
  ) {
    return MediaContainer.MATROSKA
  }
  // ISO BMFF: "ftyp" at offset 4 — MP4 / fMP4.
  if (header.size >= 8 &&
    header[4] == 'f'.code.toByte() &&
    header[5] == 't'.code.toByte() &&
    header[6] == 'y'.code.toByte() &&
    header[7] == 'p'.code.toByte()
  ) {
    return MediaContainer.MP4
  }
  return null
}

/** Reads the first bytes of [file] and sniffs its container; null on any error. */
fun detectContainerOf(file: File): MediaContainer? {
  return runCatching {
    file.inputStream().use { input ->
      val header = ByteArray(12)
      var filled = 0
      while (filled < header.size) {
        val read = input.read(header, filled, header.size - filled)
        if (read == -1) break
        filled += read
      }
      if (filled < 8) null else detectContainerFromHeader(header.copyOf(filled))
    }
  }.getOrNull()
}

/** Canonical quality label for a video height, or null when it maps to nothing known. */
fun qualityLabelForHeight(height: Int?): String? =
  when {
    height == null || height <= 0 -> null
    height >= 2160 -> "4K"
    height >= 1080 -> "1080p"
    height >= 720 -> "720p"
    height >= 480 -> "480p"
    height >= 360 -> "360p"
    else -> null
  }

/**
 * Probes the REAL video height of a finished local file with
 * [MediaMetadataRetriever] and returns its canonical quality label.
 * Never throws: any failure (unsupported container, missing metadata)
 * returns null and the caller keeps the source-reported label.
 */
fun probeVideoQualityLabel(file: File): String? {
  if (!file.exists()) return null
  return runCatching {
    val retriever = MediaMetadataRetriever()
    try {
      retriever.setDataSource(file.absolutePath)
      val height = retriever
        .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
        ?.toIntOrNull()
      qualityLabelForHeight(height)
    } finally {
      runCatching { retriever.release() }
    }
  }.getOrNull()
}
