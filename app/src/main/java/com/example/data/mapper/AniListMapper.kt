package com.example.data.mapper

import com.example.R
import com.example.data.remote.anilist.AniListMedia
import com.example.data.remote.anilist.AniListPage
import com.example.data.remote.anilist.AniListStreamingEpisode
import com.example.domain.model.Anime
import com.example.domain.model.AnimeFormat
import com.example.domain.model.AnimeSeason
import com.example.domain.model.AnimeStatus
import com.example.domain.model.Episode
import com.example.domain.model.NextAiringInfo
import com.example.domain.model.PagedAnimeResult
import com.example.domain.model.RelatedAnime

object AniListMapper {

  private val htmlTagRegex = Regex("<[^>]*>")
  private val multiNewlineRegex = Regex("\n{3,}")
  private val numericEntityRegex = Regex("&#(\\d+);")
  private val hexEntityRegex = Regex("&#[xX]([0-9a-fA-F]+);")

  fun toPagedDomain(page: AniListPage): PagedAnimeResult {
    val pageInfo = page.pageInfo
    return PagedAnimeResult(
      // M-D4: an explicit JSON null for media is now a nullable list.
      // m-D5: de-duplicate across pages — the same id must not appear twice.
      items = page.media.orEmpty().map(::toDomain).distinctBy { it.id },
      currentPage = pageInfo?.currentPage ?: 1,
      lastPage = pageInfo?.lastPage ?: 1,
      hasNextPage = pageInfo?.hasNextPage ?: false,
    )
  }

  fun toDomain(media: AniListMedia): Anime {
    val romaji = media.title?.romaji?.takeIf { it.isNotBlank() }.orEmpty()
    val english = media.title?.english?.takeIf { it.isNotBlank() }
    val nativeTitle = media.title?.native?.takeIf { it.isNotBlank() }
    // M-D8: fall back to the native title (parsed but never used before "Untitled").
    val displayTitle = english ?: romaji.takeIf { it.isNotBlank() } ?: nativeTitle ?: "Untitled"

    val nextAiring =
      media.nextAiringEpisode?.let { next ->
        val ep = next.episode ?: return@let null
        val at = next.airingAt ?: return@let null
        NextAiringInfo(
          episode = ep,
          airingAtEpochSec = at,
          // m-D6: null stays null — a missing value is "unknown", never "airing now".
          timeUntilAiringSec = next.timeUntilAiring,
        )
      }

    val studioName =
      media.studios?.nodes?.firstOrNull { it.isAnimationStudio == true }?.name
        ?: media.studios?.nodes?.firstOrNull()?.name

    val relations =
      media.relations?.edges
        ?.mapNotNull { edge ->
          val node = edge.node ?: return@mapNotNull null
          if (!node.type.equals("ANIME", ignoreCase = true)) return@mapNotNull null
          // m-D11: native title is a valid fallback before giving up on the relation.
          val relTitle =
            node.title?.english?.takeIf { it.isNotBlank() }
              ?: node.title?.romaji?.takeIf { it.isNotBlank() }
              ?: node.title?.native?.takeIf { it.isNotBlank() }
              ?: return@mapNotNull null
          RelatedAnime(
            id = node.id,
            relationType = edge.relationType.orEmpty(),
            relationLabelRes = relationToLabelRes(edge.relationType),
            title = relTitle,
            coverImageUrl = node.coverImage?.extraLarge ?: node.coverImage?.large,
            format = AnimeFormat.fromRaw(node.format),
            episodesCount = node.episodes,
            seasonYear = node.seasonYear,
          )
        }
        .orEmpty()

    return Anime(
      id = media.id,
      idMal = media.idMal,
      romajiTitle = romaji,
      englishTitle = english,
      nativeTitle = nativeTitle,
      displayTitle = displayTitle,
      synonyms = media.synonyms.orEmpty(),
      description = cleanDescription(media.description),
      format = AnimeFormat.fromRaw(media.format),
      status = AnimeStatus.fromRaw(media.status),
      episodesCount = media.episodes,
      durationMinutes = media.duration,
      season = AnimeSeason.fromRaw(media.season),
      seasonYear = media.seasonYear,
      averageScore = media.averageScore,
      popularity = media.popularity ?: 0,
      genres = media.genres.orEmpty(),
      coverImageUrl =
        media.coverImage?.extraLarge ?: media.coverImage?.large ?: media.coverImage?.medium,
      bannerImageUrl = media.bannerImage,
      accentColorHex = media.coverImage?.color,
      nextAiringEpisode = nextAiring,
      studioName = studioName,
      episodes = buildEpisodes(media, nextAiring),
      relations = relations,
    )
  }

  private fun buildEpisodes(media: AniListMedia, nextAiring: NextAiringInfo?): List<Episode> {
    val scheduleMap =
      (media.airingSchedule?.nodes).orEmpty()
        .mapNotNull { node ->
          val ep = node.episode ?: return@mapNotNull null
          ep to node.airingAt
        }
        .toMap()

    // M-D5: never invent an episode number — only titles that actually parse to a
    // number are kept. putIfAbsent keeps the FIRST entry on duplicate keys.
    val streamingByNumber = LinkedHashMap<Int, AniListStreamingEpisode>()
    for (ep in media.streamingEpisodes.orEmpty()) {
      val parsedNumber = parseEpisodeNumber(ep.title) ?: continue
      streamingByNumber.putIfAbsent(parsedNumber, ep)
    }

    val maxScheduledEp = scheduleMap.keys.maxOrNull() ?: 0
    val airedFromNext = nextAiring?.let { (it.episode - 1).coerceAtLeast(0) } ?: 0
    val totalCount =
      maxOf(
        media.episodes ?: 0,
        maxScheduledEp,
        airedFromNext,
        streamingByNumber.keys.maxOrNull() ?: 0,
      )

    if (totalCount <= 0) return emptyList()

    val nowEpochSec = System.currentTimeMillis() / 1000L
    return (1..totalCount).map { number ->
      val streaming = streamingByNumber[number]
      val airingAt = scheduleMap[number]
      val isAired =
        when {
          airingAt != null -> airingAt <= nowEpochSec
          nextAiring != null -> number < nextAiring.episode
          // m-D7: with no schedule and no next-airing info, only FINISHED means aired.
          else -> media.status == "FINISHED"
        }
      val rawTitle = streaming?.title?.takeIf { it.isNotBlank() }
      Episode(
        animeId = media.id,
        episodeNumber = number,
        title = rawTitle.orEmpty(),
        thumbnailUrl = streaming?.thumbnail ?: media.bannerImage ?: media.coverImage?.large,
        airingAtEpochSec = airingAt,
        isAired = isAired,
        externalSiteUrl = streaming?.url,
      )
    }
  }

  private fun parseEpisodeNumber(title: String?): Int? {
    if (title.isNullOrBlank()) return null
    val match = Regex("""(?:Episode|Ep\.?)\s*(\d+)""", RegexOption.IGNORE_CASE).find(title)
    return match?.groupValues?.getOrNull(1)?.toIntOrNull()
  }

  private fun cleanDescription(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    return raw
      .replace("<br>", "\n", ignoreCase = true)
      .replace("<br/>", "\n", ignoreCase = true)
      .replace("<br />", "\n", ignoreCase = true)
      .replace(htmlTagRegex, "")
      .replace("&quot;", "\"")
      .replace("&amp;", "&")
      .replace("&lt;", "<")
      .replace("&gt;", ">")
      // m-D10: entities the old version left visible in the UI.
      .replace("&nbsp;", " ")
      .replace("&#39;", "'")
      .replace("&apos;", "'")
      .replace(numericEntityRegex) { match ->
        val code = match.groupValues[1].toIntOrNull()
        decodeCodePoint(code) ?: match.value
      }
      .replace(hexEntityRegex) { match ->
        val code = match.groupValues[1].toIntOrNull(16)
        decodeCodePoint(code) ?: match.value
      }
      .replace(multiNewlineRegex, "\n\n")
      .trim()
  }

  private fun decodeCodePoint(code: Int?): String? {
    // Surrogates (0xD800–0xDFFF) are not valid code points: Character.toChars
    // throws on them, so they must be rejected, not decoded.
    if (code == null || code !in 0..0x10FFFF || code in 0xD800..0xDFFF) return null
    return String(Character.toChars(code))
  }

  private fun relationToLabelRes(relationType: String?): Int =
    when (relationType?.uppercase()) {
      "SEQUEL" -> R.string.relation_sequel
      "PREQUEL" -> R.string.relation_prequel
      "SIDE_STORY" -> R.string.relation_side_story
      "SPIN_OFF" -> R.string.relation_spin_off
      "ALTERNATIVE" -> R.string.relation_alternative
      "SUMMARY" -> R.string.relation_summary
      "PARENT" -> R.string.relation_parent
      "OTHER" -> R.string.relation_other
      else -> R.string.relation_other
    }
}
