package com.example.data.remote.streaming

import kotlin.math.max
import kotlin.math.min

/**
 * Fuzzy title normalization and similarity matcher used to map AniList
 * (Romaji / English / Synonyms) titles against scraped Iranian source titles.
 */
object TitleMatcher {

  private val seasonSuffixRegex =
    Regex(
      pattern =
        """\b(season\s*\d+|part\s*\d+|cour\s*\d+|s\d+|the\s+final\s+season|final\s+season|2nd\s+season|3rd\s+season|\d+(st|nd|rd|th)\s+season|ova|ona|special)\b""",
      option = RegexOption.IGNORE_CASE,
    )

  private val trailingRomanNumeralRegex = Regex("""\b(ii|iii|iv|v|vi|vii|viii|ix|x)\s*$""")
  private val punctuationRegex = Regex("""[^\p{L}\p{N}\s]""")
  private val whitespaceRegex = Regex("""\s+""")

  data class MatchResult(
    val candidateTitle: String,
    val score: Double,
  )

  fun normalize(rawTitle: String): String {
    if (rawTitle.isBlank()) return ""
    return rawTitle
      .lowercase()
      .replace(seasonSuffixRegex, " ")
      .replace(punctuationRegex, " ")
      .replace(whitespaceRegex, " ")
      .trim()
      .replace(trailingRomanNumeralRegex, "")
      .trim()
  }

  fun similarity(first: String, second: String): Double {
    val normA = normalize(first)
    val normB = normalize(second)
    if (normA.isEmpty() || normB.isEmpty()) return 0.0
    if (normA == normB) return 1.0

    val distance = levenshteinDistance(normA, normB)
    val maxLen = max(normA.length, normB.length)
    val charSimilarity = 1.0 - (distance.toDouble() / maxLen.toDouble())

    val tokensA = normA.split(' ').filter { it.length > 1 }.toSet()
    val tokensB = normB.split(' ').filter { it.length > 1 }.toSet()
    val tokenSimilarity =
      if (tokensA.isEmpty() || tokensB.isEmpty()) {
        0.0
      } else {
        val intersection = tokensA.intersect(tokensB).size.toDouble()
        val union = tokensA.union(tokensB).size.toDouble()
        intersection / union
      }

    return (charSimilarity * 0.6) + (tokenSimilarity * 0.4)
  }

  fun findBestMatch(
    aniListTitleCandidates: List<String>,
    scrapedTitles: List<String>,
    minThreshold: Double = DEFAULT_MATCH_THRESHOLD,
  ): MatchResult? {
    var bestMatch: MatchResult? = null

    for (scraped in scrapedTitles) {
      for (aniTitle in aniListTitleCandidates) {
        val score = similarity(aniTitle, scraped)
        if (score >= minThreshold && (bestMatch == null || score > bestMatch.score)) {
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

  private const val DEFAULT_MATCH_THRESHOLD = 0.65
}
