package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.Url

@JsonClass(generateAdapter = true)
data class AudiusHostsResponse(
  val data: List<String> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class AudiusTracksResponse(
  val data: List<AudiusTrackDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class AudiusTrackDto(
  val id: String = "",
  val title: String = "",
  val duration: Long = 0L,
  val genre: String? = null,
  val user: AudiusUserDto? = null,
  val artwork: Map<String, String>? = null,
  @Json(name = "is_streamable") val streamable: Boolean = true,
)

@JsonClass(generateAdapter = true)
data class AudiusUserDto(
  val name: String = "",
  val handle: String = "",
)

interface AudiusDiscoveryDirectoryApi {
  @GET("https://api.audius.co")
  suspend fun getHosts(): AudiusHostsResponse
}

interface AudiusMusicApi {
  @GET
  suspend fun searchTracks(
    @Url url: String,
    @Query("query") query: String,
    @Query("app_name") appName: String = "BhonduMusic",
  ): AudiusTracksResponse

  @GET
  suspend fun getTrendingTracks(
    @Url url: String,
    @Query("time") time: String = "week",
    @Query("app_name") appName: String = "BhonduMusic",
  ): AudiusTracksResponse
}

@JsonClass(generateAdapter = true)
data class ITunesSearchResponse(
  val results: List<ITunesTrackDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class ITunesTrackDto(
  val trackId: Long = 0L,
  val trackName: String? = null,
  val artistName: String? = null,
  val artworkUrl100: String? = null,
  val previewUrl: String? = null,
  val trackTimeMillis: Long? = null,
  val kind: String? = null,
  val primaryGenreName: String? = null,
)

interface ITunesSearchApi {
  @GET("search")
  suspend fun searchMusic(
    @Query("term") term: String,
    @Query("media") media: String = "music",
    @Query("entity") entity: String = "song",
    @Query("limit") limit: Int = 25,
  ): ITunesSearchResponse
}
