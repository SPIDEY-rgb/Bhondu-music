package com.example.data.repository

import android.util.Log
import com.example.data.model.MusicTrack
import com.example.data.remote.AudiusDiscoveryDirectoryApi
import com.example.data.remote.AudiusMusicApi
import com.example.data.remote.AudiusTrackDto
import com.example.data.remote.ITunesSearchApi
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class MusicSearchRepository {
  private val okHttpClient: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(10, TimeUnit.SECONDS)
      .readTimeout(15, TimeUnit.SECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .build()

  private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

  private val audiusDirectoryApi: AudiusDiscoveryDirectoryApi =
    Retrofit.Builder()
      .baseUrl("https://api.audius.co/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(AudiusDiscoveryDirectoryApi::class.java)

  private val audiusMusicApi: AudiusMusicApi =
    Retrofit.Builder()
      .baseUrl("https://discoveryprovider.audius.co/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(AudiusMusicApi::class.java)

  private val itunesApi: ITunesSearchApi =
    Retrofit.Builder()
      .baseUrl("https://itunes.apple.com/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(ITunesSearchApi::class.java)

  @Volatile private var cachedAudiusHost: String? = null

  private suspend fun resolveAudiusHost(): String {
    cachedAudiusHost?.let { return it }
    return try {
      val hosts = audiusDirectoryApi.getHosts().data
      val picked =
        hosts.firstOrNull { it.startsWith("https://") }?.trimEnd('/')
          ?: FALLBACK_AUDIUS_HOST
      cachedAudiusHost = picked
      picked
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.w(TAG, "Failed to resolve Audius host, using fallback", e)
      FALLBACK_AUDIUS_HOST
    }
  }

  suspend fun getTrendingMusic(): Result<List<MusicTrack>> =
    withContext(Dispatchers.IO) {
      try {
        val host = resolveAudiusHost()
        val tracks =
          audiusMusicApi
            .getTrendingTracks(url = "$host/v1/tracks/trending")
            .data
            .mapNotNull { it.toMusicTrackOrNull(host) }
            .take(25)

        if (tracks.isNotEmpty()) {
          Result.success(tracks)
        } else {
          // Fallback to upbeat curated query via iTunes if Audius trending returned empty
          searchItunes("lofi chill beats")
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.w(TAG, "Audius trending failed, falling back to iTunes", e)
        searchItunes("lofi chill beats")
      }
    }

  suspend fun searchMusic(query: String): Result<List<MusicTrack>> =
    withContext(Dispatchers.IO) {
      val trimmed = query.trim()
      if (trimmed.isEmpty()) {
        return@withContext getTrendingMusic()
      }

      try {
        coroutineScope {
          val audiusDeferred = async { searchAudius(trimmed) }
          val itunesDeferred = async { searchItunes(trimmed).getOrDefault(emptyList()) }

          val audiusTracks = audiusDeferred.await()
          val itunesTracks = itunesDeferred.await()

          // Prioritize full-length Audius tracks, then fill with audio-only catalog matches
          val combined =
            (audiusTracks + itunesTracks)
              .distinctBy { "${it.title.lowercase()}|${it.artist.lowercase()}" }
              .take(35)

          Result.success(combined)
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Music search failed", e)
        Result.failure(e)
      }
    }

  private suspend fun searchAudius(query: String): List<MusicTrack> {
    return try {
      val host = resolveAudiusHost()
      audiusMusicApi
        .searchTracks(url = "$host/v1/tracks/search", query = query)
        .data
        .mapNotNull { it.toMusicTrackOrNull(host) }
        .take(20)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.w(TAG, "Audius search failed for '$query'", e)
      cachedAudiusHost = null
      emptyList()
    }
  }

  private suspend fun searchItunes(query: String): Result<List<MusicTrack>> {
    return try {
      val results =
        itunesApi
          .searchMusic(term = query)
          .results
          .filter { dto ->
            dto.kind == "song" &&
              !dto.previewUrl.isNullOrBlank() &&
              !dto.trackName.isNullOrBlank()
          }
          .map { dto ->
            val artwork =
              dto.artworkUrl100
                ?.replace("100x100bb", "600x600bb")
                ?.replace("100x100", "600x600")
                .orEmpty()
            MusicTrack(
              id = "itunes_${dto.trackId}",
              title = dto.trackName.orEmpty().trim(),
              artist = dto.artistName.orEmpty().ifBlank { "Unknown Artist" }.trim(),
              artworkUrl = artwork,
              streamUrl = dto.previewUrl.orEmpty(),
              durationMs = 30_000L,
              sourceLabel = "30s Preview",
            )
          }
      Result.success(results)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.w(TAG, "iTunes search failed for '$query'", e)
      Result.failure(e)
    }
  }

  private fun AudiusTrackDto.toMusicTrackOrNull(host: String): MusicTrack? {
    if (id.isBlank() || title.isBlank() || !streamable) return null
    val art =
      artwork?.get("480x480")
        ?: artwork?.get("1000x1000")
        ?: artwork?.get("150x150")
        ?: ""
    val artistName =
      user?.name?.takeIf { it.isNotBlank() }
        ?: user?.handle?.takeIf { it.isNotBlank() }
        ?: "Independent Artist"
    return MusicTrack(
      id = "audius_$id",
      title = title.trim(),
      artist = artistName.trim(),
      artworkUrl = art,
      streamUrl = "$host/v1/tracks/$id/stream?app_name=BhonduMusic",
      durationMs = (duration * 1000L).coerceAtLeast(0L),
      sourceLabel = "Full Track",
    )
  }

  private companion object {
    const val TAG = "MusicSearchRepo"
    const val FALLBACK_AUDIUS_HOST = "https://discoveryprovider.audius.co"
  }
}
