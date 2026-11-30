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

  companion object {
    const val BASE_URL = "https://graphql.anilist.co/"
  }
}
