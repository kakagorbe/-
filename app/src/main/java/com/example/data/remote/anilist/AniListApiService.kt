package com.example.data.remote.anilist

import retrofit2.http.Body
import retrofit2.http.POST

interface AniListApiService {

  @POST(".")
  suspend fun queryPage(
    @Body request: AniListGraphQLRequest,
  ): AniListGraphQLResponse<AniListPageData>

  @POST(".")
  suspend fun queryMediaDetails(
    @Body request: AniListGraphQLRequest,
  ): AniListGraphQLResponse<AniListMediaData>

  // 1.0.5 (group G, wired by coordinator): details extras — trailer +
  // characters, one response type for both queries (see
  // AniListExtrasQueries). Best-effort only; a failure here must never
  // fail the details screen.
  @POST(".")
  suspend fun queryMediaExtras(
    @Body request: AniListGraphQLRequest,
  ): AniListGraphQLResponse<AniListExtrasMediaData>

  companion object {
    const val BASE_URL = "https://graphql.anilist.co/"
  }
}
