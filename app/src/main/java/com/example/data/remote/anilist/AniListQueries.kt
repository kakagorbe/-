package com.example.data.remote.anilist

object AniListQueries {

  private const val MEDIA_CARD_FIELDS = """
    id
    idMal
    title {
      romaji
      english
      native
    }
    synonyms
    format
    status
    episodes
    duration
    season
    seasonYear
    averageScore
    popularity
    genres
    coverImage {
      extraLarge
      large
      medium
      color
    }
    bannerImage
    nextAiringEpisode {
      airingAt
      timeUntilAiring
      episode
    }
  """

  val FEED_QUERY = """
    query AnimeFeed(
      ${'$'}page: Int,
      ${'$'}perPage: Int,
      ${'$'}sort: [MediaSort],
      ${'$'}status: MediaStatus,
      ${'$'}format: MediaFormat,
      ${'$'}seasonYear: Int,
      ${'$'}season: MediaSeason,
      ${'$'}genreIn: [String],
      ${'$'}genreNotIn: [String]
    ) {
      Page(page: ${'$'}page, perPage: ${'$'}perPage) {
        pageInfo {
          total
          currentPage
          lastPage
          hasNextPage
          perPage
        }
        media(
          type: ANIME,
          sort: ${'$'}sort,
          status: ${'$'}status,
          format: ${'$'}format,
          seasonYear: ${'$'}seasonYear,
          season: ${'$'}season,
          genre_in: ${'$'}genreIn,
          genre_not_in: ${'$'}genreNotIn
        ) {
          $MEDIA_CARD_FIELDS
        }
      }
    }
  """.trimIndent()

  val SEARCH_ANIME_QUERY = """
    query SearchAnime(
      ${'$'}search: String,
      ${'$'}genre: String,
      ${'$'}format: MediaFormat,
      ${'$'}status: MediaStatus,
      ${'$'}seasonYear: Int,
      ${'$'}page: Int,
      ${'$'}perPage: Int,
      ${'$'}sort: [MediaSort]
    ) {
      Page(page: ${'$'}page, perPage: ${'$'}perPage) {
        pageInfo {
          total
          currentPage
          lastPage
          hasNextPage
          perPage
        }
        media(
          type: ANIME,
          search: ${'$'}search,
          genre: ${'$'}genre,
          format: ${'$'}format,
          status: ${'$'}status,
          seasonYear: ${'$'}seasonYear,
          sort: ${'$'}sort
        ) {
          $MEDIA_CARD_FIELDS
        }
      }
    }
  """.trimIndent()

  val ANIME_DETAILS_QUERY = """
    query AnimeDetails(${'$'}id: Int!) {
      Media(id: ${'$'}id, type: ANIME) {
        $MEDIA_CARD_FIELDS
        description(asHtml: false)
        startDate {
          year
          month
          day
        }
        airingSchedule(perPage: 50) {
          nodes {
            id
            airingAt
            episode
          }
        }
        streamingEpisodes {
          title
          thumbnail
          url
          site
        }
        studios(isMain: true) {
          nodes {
            id
            name
            isAnimationStudio
          }
        }
        relations {
          edges {
            relationType
            node {
              id
              type
              format
              episodes
              seasonYear
              title {
                romaji
                english
                native
              }
              coverImage {
                extraLarge
                large
                medium
                color
              }
            }
          }
        }
      }
    }
  """.trimIndent()
}
