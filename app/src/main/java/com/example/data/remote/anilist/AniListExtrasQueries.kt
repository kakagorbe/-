package com.example.data.remote.anilist

import com.example.domain.model.AnimeCharacter
import com.example.domain.model.AnimeTrailer
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * 1.0.5 — extra AniList queries for the details screen (trailer +
 * characters). Kept in this file on purpose: [AniListQueries] and
 * [AniListRemoteDataSource] belong to the browse/search round (group F)
 * and must not be touched here.
 *
 * Why two separate queries instead of extending ANIME_DETAILS_QUERY:
 * the characters connection is a second, paged connection that would
 * bloat every details load, and the trailer is absent for most titles
 * — both are nice-to-have extras that may fail or come back empty
 * without breaking the details screen. Both queries take only the
 * AniList id and return only what the details UI shows.
 *
 * WIRING (not done here — the data source is group F's file):
 * 1. `AniListApiService`: add
 *    `@POST(".") suspend fun queryMediaExtras(@Body request:
 *    AniListGraphQLRequest): AniListGraphQLResponse<AniListExtrasMediaData>`
 *    (same POST as the other two methods, new response type).
 * 2. `AniListRemoteDataSource`: add `fetchAnimeTrailer(animeId)` and
 *    `fetchAnimeCharacters(animeId)` (or one `fetchAnimeExtras`
 *    running both queries) using the two query strings below, then
 *    map with [AniListTrailerDto.toDomain] /
 *    [List<AniListCharacterEdge>.toDomainCharacters]. No cache is
 *    prescribed here — the details cache already covers the main
 *    query; extras may be fetched fresh on each details open, or
 *    cached the same way, at the wiring author's choice.
 * 3. `AnimeRepository` / `AnimeRepositoryImpl`: expose the extras and
 *    attach them to the `Anime` returned by `getAnimeDetails`
 *    (`Anime.trailer` / `Anime.characters` — both default to
 *    absent, so the UI hides the sections until the data arrives).
 * On any extras failure the UI must keep the rest of the details
 * screen — a missing trailer is never a details error.
 */
object AniListExtrasQueries {

  /**
   * Trailer only. AniList `Media.trailer` is `{ id, site, thumbnail }`
   * — `id` is the video id on that site (e.g. the YouTube video id),
   * not a URL; [AnimeTrailer.watchUrl] builds the watch link.
   */
  val ANIME_TRAILER_QUERY = """
    query AnimeTrailer(${'$'}id: Int!) {
      Media(id: ${'$'}id, type: ANIME) {
        id
        trailer {
          id
          site
          thumbnail
        }
      }
    }
  """.trimIndent()

  /**
   * Characters only, main roles first, at most 10. The Japanese voice
   * actor is included because it is the one the audience of this app
   * expects; other languages are not requested.
   */
  val ANIME_CHARACTERS_QUERY = """
    query AnimeCharacters(${'$'}id: Int!) {
      Media(id: ${'$'}id, type: ANIME) {
        id
        characters(sort: ROLE, perPage: 10) {
          edges {
            role
            node {
              id
              name {
                full
                native
              }
              image {
                large
              }
            }
            voiceActors(language: JAPANESE) {
              id
              name {
                full
              }
            }
          }
        }
      }
    }
  """.trimIndent()
}

@JsonClass(generateAdapter = true)
data class AniListExtrasMediaData(
  @Json(name = "Media") val media: AniListExtrasMedia? = null,
)

@JsonClass(generateAdapter = true)
data class AniListExtrasMedia(
  @Json(name = "id") val id: Int,
  @Json(name = "trailer") val trailer: AniListTrailerDto? = null,
  @Json(name = "characters") val characters: AniListCharactersConnection? = null,
)

@JsonClass(generateAdapter = true)
data class AniListTrailerDto(
  @Json(name = "id") val id: String? = null,
  @Json(name = "site") val site: String? = null,
  @Json(name = "thumbnail") val thumbnail: String? = null,
)

@JsonClass(generateAdapter = true)
data class AniListCharactersConnection(
  @Json(name = "edges") val edges: List<AniListCharacterEdge>? = null,
)

@JsonClass(generateAdapter = true)
data class AniListCharacterEdge(
  @Json(name = "role") val role: String? = null,
  @Json(name = "node") val node: AniListCharacterNode? = null,
  @Json(name = "voiceActors") val voiceActors: List<AniListVoiceActor>? = null,
)

@JsonClass(generateAdapter = true)
data class AniListCharacterNode(
  @Json(name = "id") val id: Int,
  @Json(name = "name") val name: AniListCharacterName? = null,
  @Json(name = "image") val image: AniListCharacterImage? = null,
)

@JsonClass(generateAdapter = true)
data class AniListCharacterName(
  @Json(name = "full") val full: String? = null,
  @Json(name = "native") val native: String? = null,
)

@JsonClass(generateAdapter = true)
data class AniListCharacterImage(
  @Json(name = "large") val large: String? = null,
  @Json(name = "medium") val medium: String? = null,
)

@JsonClass(generateAdapter = true)
data class AniListVoiceActor(
  @Json(name = "id") val id: Int? = null,
  @Json(name = "name") val name: AniListCharacterName? = null,
)

/** Pure mapping: null / blank trailer (or an unopenable site) is "no trailer". */
fun AniListTrailerDto?.toDomain(): AnimeTrailer? {
  val videoId = this?.id?.takeIf { it.isNotBlank() } ?: return null
  val site = this.site?.takeIf { it.isNotBlank() } ?: return null
  val trailer = AnimeTrailer(site = site, videoId = videoId, thumbnailUrl = thumbnail)
  // Unknown site = no watch URL = nothing to show; drop it here so the
  // UI never has to guess whether a trailer is playable.
  return trailer.takeIf { it.watchUrl != null }
}

/** Pure mapping: edges without a node or without a name are dropped. */
fun List<AniListCharacterEdge>?.toDomainCharacters(): List<AnimeCharacter> =
  this.orEmpty().mapNotNull { edge ->
    val node = edge.node ?: return@mapNotNull null
    val name = node.name?.full?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
    AnimeCharacter(
      id = node.id,
      name = name,
      nativeName = node.name.native?.takeIf { it.isNotBlank() },
      role = edge.role?.takeIf { it.isNotBlank() } ?: "SUPPORTING",
      imageUrl = node.image?.large ?: node.image?.medium,
      voiceActorName =
        edge.voiceActors?.firstOrNull()?.name?.full?.takeIf { it.isNotBlank() },
    )
  }
