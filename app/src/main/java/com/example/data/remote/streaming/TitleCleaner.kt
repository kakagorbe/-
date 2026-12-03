package com.example.data.remote.streaming

/**
 * 1.0.29 — display-only title cleaner.
 *
 * Strips season markers from a catalog title for DISPLAY (hero, rows,
 * search display) so "X Season 2" / "X فصل ۲" / "X 2" all show as "X"
 * and the season lives in the in-page season selector instead. Applies
 * to normal anime AND adult titles.
 *
 * Display-only on purpose: [cleanTitleForDisplay] must NEVER feed
 * [TitleNormalizer.normalizeSearchText] / [TitleNormalizer.score] /
 * [TitleNormalizer.isDuplicate] or
 * `AnimeRepositoryImpl.verifyResolvedIdentity` — those keep using the
 * raw title, where a season marker is load-bearing (a known-season
 * mismatch vetoes a fuzzy match, and the identity proof compares the
 * raw `displayTitle` against the served `matchedTitle`). Cleaning here
 * changes what the user reads, never what gets matched or proven.
 *
 * Stripping never empties a title: a blank result returns the trimmed
 * input (e.g. a title that is only a number stays as-is).
 */
object TitleCleaner {

  private const val PERSIAN_DIGITS = "۰۱۲۳۴۵۶۷۸۹"
  private const val ARABIC_INDIC_DIGITS = "٠١٢٣٤٥٦٧٨٩"

  /**
   * Persian ordinals, longest first — "دهم" is a suffix of "یازدهم" /
   * "دوازدهم", so the alternation must try the longer words first.
   * Mirrors `AnimexApiClient.PERSIAN_ORDINALS` (فصل اول..دوازدهم).
   */
  private val persianOrdinals =
    mapOf(
      "دوازدهم" to 12,
      "یازدهم" to 11,
      "دهم" to 10,
      "نهم" to 9,
      "هشتم" to 8,
      "هفتم" to 7,
      "ششم" to 6,
      "پنجم" to 5,
      "چهارم" to 4,
      "سوم" to 3,
      "دوم" to 2,
      "اول" to 1,
    )

  private val romanNumerals =
    mapOf(
      "i" to 1,
      "ii" to 2,
      "iii" to 3,
      "iv" to 4,
      "v" to 5,
      "vi" to 6,
      "vii" to 7,
      "viii" to 8,
      "ix" to 9,
      "x" to 10,
    )

  /** Any Latin, Persian or Arabic-Indic digit, for the suffix patterns. */
  private const val DIGIT_CLASS = "0-9۰-۹٠-٩"

  /**
   * Trailing season suffixes, in strip order. The loop repeats the list
   * until nothing changes, so stacked suffixes ("X Season 2 Part 1")
   * are all removed.
   *
   * The bare trailing number is deliberately NOT in this list: applied
   * in the same pass it would eat the number off "Season 2" ("Naruto
   * Season 2 Part 1" → "Naruto Season") before the next pass could
   * strip the word "Season". It runs on its own, after the word
   * patterns have settled (see [cleanTitleForDisplay]).
   */
  private val trailingSuffixes =
    listOf(
      // "– Episode N" / "- Episode 3" (WatchHentai video titles).
      Regex("""[\s\-–—:]+Episode\s*[$DIGIT_CLASS]{1,3}\s*$""", RegexOption.IGNORE_CASE),
      // "The Final Season" (no number — the whole marker goes).
      Regex("""\s+(?:the\s+)?final\s+season\s*$""", RegexOption.IGNORE_CASE),
      // "2nd Season".
      Regex("""\s+[$DIGIT_CLASS]{1,2}(?:st|nd|rd|th)\s+season\s*$""", RegexOption.IGNORE_CASE),
      // "Season N".
      Regex("""\s+season\s*[$DIGIT_CLASS]{1,2}\s*$""", RegexOption.IGNORE_CASE),
      // "Part N" / "Cour N" (digits or Roman numerals: "Part II").
      Regex(
        """\s+(?:part|cour)\s*(?:[$DIGIT_CLASS]{1,2}|[ivx]{1,4})\s*$""",
        RegexOption.IGNORE_CASE,
      ),
      // "S2" / "S02".
      Regex("""\s+s[$DIGIT_CLASS]{1,2}\s*$""", RegexOption.IGNORE_CASE),
      // "فصل N" — Latin, Persian and Arabic-Indic digits; "فصل 3",
      // "فصل ۳", "فصل‌۳" (ZWNJ form, as in animex group titles).
      Regex("""[\s\-–—]*فصل[‌\s]*[$DIGIT_CLASS]{1,2}\s*$"""),
      // "فصل اول" .. "فصل دوازدهم" (ordinals, longest first).
      Regex(
        """[\s\-–—]*فصل[‌\s]*(${persianOrdinals.keys.joinToString("|")})\s*$""",
      ),
      // Trailing Roman numeral: "… II".
      Regex("""\s+(i|ii|iii|iv|v|vi|vii|viii|ix|x)\s*$""", RegexOption.IGNORE_CASE),
    )

  /**
   * Bare trailing number: "… N" / " - N" (HStream "Bible Black - 1",
   * 94.5% of the Hanime catalog). One or two digits only, so a year
   * ("X 2024") is never stripped; a title that IS only a number ("86")
   * has no leading separator and never matches either. Runs only after
   * the word patterns above have settled — see [trailingSuffixes].
   */
  private val bareTrailingNumberRegex =
    Regex("""[\s\-–—:]+[$DIGIT_CLASS]{1,2}\s*$""")

  /** What is left when a title was nothing but a season marker ("Season 2"). */
  private val danglingMarkerWords = setOf("season", "part", "cour", "فصل", "episode")

  /** The cleaned title for display, or the trimmed input when stripping would blank it. */
  fun cleanTitleForDisplay(rawTitle: String): String {
    val trimmed = rawTitle.trim()
    if (trimmed.isBlank()) return trimmed
    var cleaned = trimmed
    for (pass in 0 until MAX_STRIP_PASSES) {
      val before = cleaned
      for (suffix in trailingSuffixes) {
        cleaned = suffix.replace(cleaned, "")
      }
      cleaned = cleaned.trim().trimEnd('-', '–', '—', ':', ',').trim()
      if (cleaned == before) break
    }
    // Bare trailing number(s) last, on their own: the word patterns
    // above have already taken their numbers with them.
    for (pass in 0 until MAX_BARE_NUMBER_PASSES) {
      val stripped = bareTrailingNumberRegex.replace(cleaned, "").trim()
      if (stripped == cleaned) break
      cleaned = stripped
    }
    cleaned = WHITESPACE_REGEX.replace(cleaned, " ").trim()
    // Never empty a title, and never leave a dangling marker word
    // behind: a title that was only a season marker stays as-is.
    if (cleaned.isBlank() || cleaned.lowercase() in danglingMarkerWords) return trimmed
    return cleaned
  }

  /**
   * Season number carried by a title, or null when it carries none
   * (null = unknown, never "season 1").
   *
   * Latin patterns reuse [TitleMatcher.extractSeasonKey]'s shapes
   * (`season N`, `Nth season`, `part N`, `cour N`, `sN`, trailing Roman
   * numeral); the فصل patterns mirror
   * `AnimexApiClient.seasonNumberFromGroupTitle` (Latin digits, Persian
   * digits, ordinals اول..دوازدهم — that logic is private to the animex
   * client, so it is mirrored here, not duplicated blindly: the same
   * three legs, same order, same ZWNJ form). "The Final Season" has no
   * number and yields null.
   *
   * Deliberately NOT parsed: a bare trailing number ("X 2") — in the
   * adult catalog that is an EPISODE number, not a season, so it must
   * never be read as one here.
   */
  fun extractSeasonNumber(title: String): Int? {
    val text = title.trim()
    if (text.isBlank()) return null
    // فصل + Latin digits: «فصل 3».
    Regex("""فصل\s*(\d+)""").find(text)?.groupValues?.getOrNull(1)
      ?.toIntOrNull()?.let { return it }
    // فصل + Persian digits: «فصل ۳».
    Regex("""فصل\s*([۰-۹]+)""").find(text)?.groupValues?.getOrNull(1)?.let { digits ->
      val latin = digits.map { c -> PERSIAN_DIGITS.indexOf(c).takeIf { it >= 0 } ?: -1 }
      if (latin.all { it >= 0 }) {
        latin.joinToString("").toIntOrNull()?.let { return it }
      }
    }
    // فصل + Persian ordinal: «فصل اول»، «فصل دوم»… (space or ZWNJ).
    for ((word, number) in persianOrdinals) {
      if (text.contains("فصل $word") || text.contains("فصل‌$word")) return number
    }
    val lower = text.lowercase()
    Regex("""\bseason\s*(\d+)""", RegexOption.IGNORE_CASE)
      .find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
    Regex("""\b(\d+)(?:st|nd|rd|th)\s+season\b""", RegexOption.IGNORE_CASE)
      .find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
    Regex("""\bpart\s*(\d+)""", RegexOption.IGNORE_CASE)
      .find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
    Regex("""\bcour\s*(\d+)""", RegexOption.IGNORE_CASE)
      .find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
    Regex("""\bs(\d+)\b""", RegexOption.IGNORE_CASE)
      .find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
    Regex("""\b(i|ii|iii|iv|v|vi|vii|viii|ix|x)\s*$""", RegexOption.IGNORE_CASE)
      .find(lower)?.groupValues?.getOrNull(1)?.lowercase()?.let { numeral ->
        romanNumerals[numeral]?.let { return it }
      }
    return null
  }

  private val WHITESPACE_REGEX = Regex("""\s+""")

  private const val MAX_STRIP_PASSES = 8
  private const val MAX_BARE_NUMBER_PASSES = 4
}
