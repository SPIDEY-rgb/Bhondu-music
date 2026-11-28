package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>

  data class Success<T>(val data: T) : UiState<T>

  data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val photoUrl: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class QueueTrack(
  val trackId: String = "",
  val title: String = "",
  val artist: String = "",
  val artworkUrl: String = "",
  val streamUrl: String = "",
  val durationMs: Long = 0L,
  val addedByName: String = "",
  val sourceLabel: String = "Full Track",
) {
  fun toMap(): Map<String, Any> =
    mapOf(
      "trackId" to trackId.take(128),
      "title" to title.take(150),
      "artist" to artist.take(120),
      "artworkUrl" to artworkUrl.take(600),
      "streamUrl" to streamUrl.take(600),
      "durationMs" to durationMs.coerceIn(0L, 36_000_000L),
      "addedByName" to addedByName.take(60),
      "sourceLabel" to sourceLabel.take(30),
    )

  fun toMusicTrack(): MusicTrack =
    MusicTrack(
      id = trackId,
      title = title,
      artist = artist,
      artworkUrl = artworkUrl,
      streamUrl = streamUrl,
      durationMs = durationMs,
      sourceLabel = sourceLabel,
    )
}

data class MusicTrack(
  val id: String,
  val title: String,
  val artist: String,
  val artworkUrl: String,
  val streamUrl: String,
  val durationMs: Long,
  val sourceLabel: String = "Full Track",
) {
  fun toQueueTrack(addedByName: String): QueueTrack =
    QueueTrack(
      trackId = id.take(128),
      title = title.take(150),
      artist = artist.take(120),
      artworkUrl = artworkUrl.take(600),
      streamUrl = streamUrl.take(600),
      durationMs = durationMs.coerceIn(0L, 36_000_000L),
      addedByName = addedByName.take(60),
      sourceLabel = sourceLabel.take(30),
    )
}

@Keep
@IgnoreExtraProperties
data class MusicRoom(
  @DocumentId val id: String = "",
  val roomCode: String = "",
  val name: String = "",
  val vibe: String = "",
  val hostUid: String = "",
  val hostName: String = "",
  val memberUids: List<String> = emptyList(),
  val memberNames: Map<String, String> = emptyMap(),
  val currentTrackId: String = "",
  val currentTrackTitle: String = "",
  val currentTrackArtist: String = "",
  val currentTrackArtworkUrl: String = "",
  val currentTrackStreamUrl: String = "",
  val currentTrackDurationMs: Long = 0L,
  val playbackStatus: String = "paused",
  val positionAtAnchorMs: Long = 0L,
  @ServerTimestamp val playbackAnchorServerTime: Timestamp? = null,
  val playbackRevision: Long = 0L,
  val updatedByUid: String = "",
  val updatedByName: String = "",
  val queue: List<QueueTrack> = emptyList(),
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val hasActiveTrack: Boolean
    get() = currentTrackId.isNotBlank() && currentTrackStreamUrl.isNotBlank()

  val activePlaybackPlaying: Boolean
    get() = playbackStatus == "playing" && hasActiveTrack

  fun expectedPositionMs(nowMillis: Long = System.currentTimeMillis()): Long {
    if (!hasActiveTrack) return 0L
    if (playbackStatus != "playing") {
      return positionAtAnchorMs.coerceAtLeast(0L)
    }
    val anchorMs = playbackAnchorServerTime?.toDate()?.time ?: nowMillis
    val elapsed = (nowMillis - anchorMs).coerceAtLeast(0L)
    val raw = positionAtAnchorMs + elapsed
    return if (currentTrackDurationMs > 0L) raw.coerceIn(0L, currentTrackDurationMs) else raw.coerceAtLeast(0L)
  }
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
  @DocumentId val id: String = "",
  val roomId: String = "",
  val senderUid: String = "",
  val senderName: String = "",
  val text: String = "",
  val messageType: String = "chat",
  val memberUids: List<String> = emptyList(),
  @ServerTimestamp val createdAt: Timestamp? = null,
)
