package com.example.data.remote.streaming

import kotlin.math.max
import kotlin.math.min

/**
 * Fuzzy title normalization and similarity matcher used to map AniList
 * (Romaji / English / Synonyms) titles against scraped Iranian source titles.
 *
 * Season/part/cour markers are NOT stripped: [normalize] keeps them so that
 * "X Season 2" and "X" stay distinguishable, and [extractSeasonKey] exposes
 * the marker so [findBestMatch] can require agreement between the two sides
 * (a missing marker means "unknown", not a mismatch).
 */
object TitleMatcher {

  private val punctuationRegex = Regex("""[^\p{L}\p{N}\s]""")
  private val whitespaceRegex = Regex("""\s+""")

  private val seasonNumberRegex = Regex("""\bseason\s*(\d+)""", RegexOption.IGNORE_CASE)
  private val partNumberRegex = Regex("""\bpart\s*(\d+)""", RegexOption.IGNORE_CASE)
  private val courNumberRegex = Regex("""\bcour\s*(\d+)""", RegexOption.IGNORE_CASE)
  private val ordinalSeasonRegex =
    Regex("""\b(\d+)(?:st|nd|rd|th)\s+season\b""", RegexOption.IGNORE_CASE)
  private val shortSeasonRegex = Regex("""\bs(\d+)\b""", RegexOption.IGNORE_CASE)
  private val finalSeasonRegex =
    Regex("""\b(?:the\s+)?final\s+season\b""", RegexOption.IGNORE_CASE)
  private val kindSuffixRegex = Regex("""\b(ova|ona|special)\b""", RegexOption.IGNORE_CASE)
  private val trailingRomanNumeralRegex =
    Regex("""\b(i|ii|iii|iv|v|vi|vii|viii|ix|x)\s*$""", RegexOption.IGNORE_CASE)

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

  data class MatchResult(
    val candidateTitle: String,
    val score: Double,
  )

  /**
   * Normalizes a title for comparison. Keeps season/part/cour/Roman-numeral /
   * OVA/ONA/special markers (see [extractSeasonKey]); maps Arabic letter forms
   * to Persian ones, ZWNJ to a space, and Persian/Arabic-Indic digits to Latin.
   * Fuzzy matching cannot bridge scripts on its own (e.g. a Persian title will
   * not match its Romaji spelling) — that is a known limit, not something
   * normalization can fix.
   */
  fun normalize(rawTitle: String): String {
    if (rawTitle.isBlank()) return ""
    val scriptNormalized =
      rawTitle
        .replace('ي', 'ی')
        .replace('ك', 'ک')
        .replace('\u200C', ' ')
        .map { ch ->
          when (ch) {
            in '۰'..'۹' -> '0' + (ch - '۰')
            in '٠'..'٩' -> '0' + (ch - '٠')
            else -> ch
          }
        }
        .joinToString("")
    return scriptNormalized
      .lowercase()
      .replace(punctuationRegex, " ")
      .replace(whitespaceRegex, " ")
      .trim()
  }

  /**
   * Extracts a comparable season/part marker from a title, or null when the
   * title carries no such marker (null = unknown, never a mismatch).
   * "season 2", "2nd season" and "s2" all yield "s2"; "part 2" yields "p2";
   * "cour 1" yields "c1"; a trailing Roman numeral yields "s<n>"; OVA/ONA/
   * special yield "ova"/"ona"/"special"; "final season" yields "final".
   */
  fun extractSeasonKey(rawTitle: String): String? {
    val lower = rawTitle.lowercase()
    seasonNumberRegex.find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return "s$it" }
    ordinalSeasonRegex.find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return "s$it" }
    partNumberRegex.find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return "p$it" }
    courNumberRegex.find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return "c$it" }
    shortSeasonRegex.find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return "s$it" }
    if (finalSeasonRegex.containsMatchIn(lower)) return "final"
    kindSuffixRegex.find(lower)?.groupValues?.getOrNull(1)?.let { return it.lowercase() }
    trailingRomanNumeralRegex.find(lower)?.groupValues?.getOrNull(1)?.lowercase()?.let { numeral ->
      romanNumerals[numeral]?.let { return "s$it" }
    }
    return null
  }

  fun similarity(first: String, second: String): Double {
    val normA = normalize(first)
    val normB = normalize(second)
    if (normA.isEmpty() || normB.isEmpty()) return 0.0
    if (normA == normB) return 1.0

    val distance = levenshteinDistance(normA, normB)
    val maxLen = max(normA.length, normB.length)
    val charSimilarity = 1.0 - (distance.toDouble() / maxLen.toDouble())

    val tokenSimilarity = tokenSimilarity(normA, normB)

    return (charSimilarity * 0.6) + (tokenSimilarity * 0.4)
  }

  /** Jaccard similarity over tokens longer than one character. */
  fun tokenSimilarity(normA: String, normB: String): Double {
    val tokensA = normA.split(' ').filter { it.length > 1 }.toSet()
    val tokensB = normB.split(' ').filter { it.length > 1 }.toSet()
    if (tokensA.isEmpty() || tokensB.isEmpty()) return 0.0
    val intersection = tokensA.intersect(tokensB).size.toDouble()
    val union = tokensA.union(tokensB).size.toDouble()
    return intersection / union
  }

  /** Tokens of length >= 3, used for the shared-token gate in [findBestMatch]. */
  private fun significantTokens(normalized: String): Set<String> =
    normalized.split(' ').filter { it.length >= 3 }.toSet()

  fun findBestMatch(
    aniListTitleCandidates: List<String>,
    scrapedTitles: List<String>,
    minThreshold: Double = DEFAULT_MATCH_THRESHOLD,
  ): MatchResult? {
    var bestMatch: MatchResult? = null

    for (scraped in scrapedTitles) {
      for (aniTitle in aniListTitleCandidates) {
        // Season agreement: both sides known and different => not a match.
        // Either side unknown (null) is not a mismatch.
        val seasonA = extractSeasonKey(aniTitle)
        val seasonB = extractSeasonKey(scraped)
        if (seasonA != null && seasonB != null && seasonA != seasonB) continue

        val score = similarity(aniTitle, scraped)
        if (score < minThreshold) continue

        // Guard against short/generic accidental matches: at least one shared
        // token of length >= 3 and a token similarity of at least 0.5.
        val normA = normalize(aniTitle)
        val normB = normalize(scraped)
        if (significantTokens(normA).intersect(significantTokens(normB)).isEmpty()) continue
        if (tokenSimilarity(normA, normB) < MIN_TOKEN_SIMILARITY) continue

        if (bestMatch == null || score > bestMatch.score) {
          bestMatch = MatchResult(candidateTitle = scraped, score = score)
        }
      }
    }
    return bestMatch
  }

  private fun levenshteinDistance(a: String, b: String): Int {
    if (a == b) return 0
    if (a.isEmpty()) return b.length
    if (b.isEmpty()) return a.length

    var previousRow = IntArray(b.length + 1) { it }
    var currentRow = IntArray(b.length + 1)

    for (i in a.indices) {
      currentRow[0] = i + 1
      for (j in b.indices) {
        val cost = if (a[i] == b[j]) 0 else 1
        currentRow[j + 1] = min(min(currentRow[j] + 1, previousRow[j + 1] + 1), previousRow[j] + cost)
      }
      val temp = previousRow
      previousRow = currentRow
      currentRow = temp
    }
    return previousRow[b.length]
  }

  private const val DEFAULT_MATCH_THRESHOLD = 0.80
  private const val MIN_TOKEN_SIMILARITY = 0.5
}
