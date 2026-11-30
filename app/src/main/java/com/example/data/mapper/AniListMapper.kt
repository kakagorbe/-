package com.example.data.mapper

import com.example.R
import com.example.data.remote.anilist.AniListMedia
import com.example.data.remote.anilist.AniListPage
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

  fun toPagedDomain(page: AniListPage): PagedAnimeResult {
    val pageInfo = page.pageInfo
    return PagedAnimeResult(
      items = page.media.map(::toDomain),
      currentPage = pageInfo?.currentPage ?: 1,
      lastPage = pageInfo?.lastPage ?: 1,
      hasNextPage = pageInfo?.hasNextPage ?: false,
    )
  }

  fun toDomain(media: AniListMedia): Anime {
    val romaji = media.title?.romaji?.takeIf { it.isNotBlank() }.orEmpty()
    val english = media.title?.english?.takeIf { it.isNotBlank() }
    val nativeTitle = media.title?.native?.takeIf { it.isNotBlank() }
    val displayTitle = english ?: romaji

    val nextAiring =
      media.nextAiringEpisode?.let { next ->
        val ep = next.episode ?: return@let null
        val at = next.airingAt ?: return@let null
        NextAiringInfo(
          episode = ep,
          airingAtEpochSec = at,
          timeUntilAiringSec = next.timeUntilAiring ?: 0L,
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
          val relTitle =
            node.title?.english?.takeIf { it.isNotBlank() }
              ?: node.title?.romaji?.takeIf { it.isNotBlank() }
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
      synonyms = media.synonyms,
      description = cleanDescription(media.description),
      format = AnimeFormat.fromRaw(media.format),
      status = AnimeStatus.fromRaw(media.status),
      episodesCount = media.episodes,
      durationMinutes = media.duration,
      season = AnimeSeason.fromRaw(media.season),
      seasonYear = media.seasonYear,
      averageScore = media.averageScore,
      popularity = media.popularity ?: 0,
      genres = media.genres,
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
      media.airingSchedule?.nodes
        ?.mapNotNull { node ->
          val ep = node.episode ?: return@mapNotNull null
          ep to node.airingAt
        }
        ?.toMap()
        .orEmpty()

    val streamingByNumber =
      media.streamingEpisodes.mapIndexed { idx, ep ->
        val parsedNumber = parseEpisodeNumber(ep.title) ?: (idx + 1)
        parsedNumber to ep
      }.toMap()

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
          else -> true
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
      .replace(multiNewlineRegex, "\n\n")
      .trim()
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
