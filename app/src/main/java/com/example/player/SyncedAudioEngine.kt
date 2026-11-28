package com.example.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.model.MusicRoom
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

data class AudioSyncStatus(
  val isBuffering: Boolean = false,
  val isPlayingLocally: Boolean = false,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val syncOffsetMs: Long = 0L,
  val playerError: String? = null,
)

/**
 * Manages smooth, stutter-free MediaController synchronization against live Firestore room state.
 */
class SyncedAudioEngine(
  context: Context,
  private val scope: CoroutineScope,
  private val onTrackCompleted: () -> Unit,
) {
  private val appContext = context.applicationContext
  private var controllerFuture: ListenableFuture<MediaController>? = null
  private var controller: MediaController? = null

  private var latestRoom: MusicRoom? = null
  private var activeTrackId: String = ""
  private var activeStreamUrl: String = ""
  private var lastAppliedRevision: Long = -1L
  private var tickerJob: Job? = null
  private var completedReportedForTrackRevision: Long = -1L

  private val _syncStatus = MutableStateFlow(AudioSyncStatus())
  val syncStatus: StateFlow<AudioSyncStatus> = _syncStatus.asStateFlow()

  private val playerListener =
    object : Player.Listener {
      override fun onPlaybackStateChanged(playbackState: Int) {
        updateStatusFromController()
        if (playbackState == Player.STATE_ENDED) {
          val rev = latestRoom?.playbackRevision ?: -1L
          if (rev != completedReportedForTrackRevision && latestRoom?.activePlaybackPlaying == true) {
            completedReportedForTrackRevision = rev
            onTrackCompleted()
          }
        }
      }

      override fun onIsPlayingChanged(isPlaying: Boolean) {
        updateStatusFromController()
      }

      override fun onPlayerError(error: PlaybackException) {
        Log.e(TAG, "Audio playback error: ${error.errorCodeName}", error)
        _syncStatus.value =
          _syncStatus.value.copy(
            isBuffering = false,
            playerError = "Audio stream unavailable. Try another track.",
          )
      }
    }

  fun connect() {
    if (controllerFuture != null) return
    val token = SessionToken(appContext, ComponentName(appContext, BhonduPlaybackService::class.java))
    val future = MediaController.Builder(appContext, token).buildAsync()
    controllerFuture = future
    future.addListener(
      {
        try {
          val mc = future.get()
          controller = mc
          mc.addListener(playerListener)
          startTicker()
          latestRoom?.let { applyRoomState(it) }
        } catch (e: Exception) {
          Log.e(TAG, "Failed to connect MediaController", e)
        }
      },
      MoreExecutors.directExecutor(),
    )
  }

  fun applyRoomState(room: MusicRoom) {
    latestRoom = room
    val mc = controller ?: return

    if (!room.hasActiveTrack) {
      if (activeTrackId.isNotEmpty()) {
        mc.stop()
        mc.clearMediaItems()
        activeTrackId = ""
        activeStreamUrl = ""
      }
      _syncStatus.value = AudioSyncStatus()
      return
    }

    val expectedPos = room.expectedPositionMs()
    val trackChanged =
      room.currentTrackId != activeTrackId || room.currentTrackStreamUrl != activeStreamUrl
    val revisionChanged = room.playbackRevision != lastAppliedRevision

    if (trackChanged) {
      activeTrackId = room.currentTrackId
      activeStreamUrl = room.currentTrackStreamUrl
      lastAppliedRevision = room.playbackRevision
      completedReportedForTrackRevision = -1L

      val metadata =
        MediaMetadata.Builder()
          .setTitle(room.currentTrackTitle)
          .setArtist(room.currentTrackArtist)
          .apply {
            if (room.currentTrackArtworkUrl.isNotBlank()) {
              setArtworkUri(Uri.parse(room.currentTrackArtworkUrl))
            }
          }
          .build()

      val mediaItem =
        MediaItem.Builder()
          .setMediaId(room.currentTrackId)
          .setUri(room.currentTrackStreamUrl)
          .setMediaMetadata(metadata)
          .build()

      _syncStatus.value = _syncStatus.value.copy(playerError = null, isBuffering = true)
      mc.setMediaItem(mediaItem, expectedPos)
      mc.prepare()
      mc.playWhenReady = room.activePlaybackPlaying
    } else {
      val currentPos = mc.currentPosition.coerceAtLeast(0L)
      val drift = abs(currentPos - expectedPos)

      // Smooth drift correction: never seek for minor <1.8s jitter so audio plays undisturbed
      if ((revisionChanged && drift > EXPLICIT_SYNC_THRESHOLD_MS) || drift > CONTINUOUS_DRIFT_THRESHOLD_MS) {
        mc.seekTo(expectedPos)
      }
      lastAppliedRevision = room.playbackRevision

      if (mc.playWhenReady != room.activePlaybackPlaying) {
        mc.playWhenReady = room.activePlaybackPlaying
      }
    }

    updateStatusFromController()
  }

  fun currentPlaybackPositionMs(): Long {
    val mc = controller ?: return latestRoom?.expectedPositionMs() ?: 0L
    return mc.currentPosition.coerceAtLeast(0L)
  }

  private fun startTicker() {
    tickerJob?.cancel()
    tickerJob =
      scope.launch(Dispatchers.Main.immediate) {
        while (isActive) {
          updateStatusFromController()
          // Periodic gentle drift check against room anchor
          val room = latestRoom
          val mc = controller
          if (room != null && mc != null && room.activePlaybackPlaying && mc.playbackState == Player.STATE_READY) {
            val expected = room.expectedPositionMs()
            val actual = mc.currentPosition.coerceAtLeast(0L)
            val drift = abs(actual - expected)
            if (drift > CONTINUOUS_DRIFT_THRESHOLD_MS) {
              mc.seekTo(expected)
            }
          }
          delay(250L)
        }
      }
  }

  private fun updateStatusFromController() {
    val mc = controller ?: return
    val room = latestRoom
    val pos = mc.currentPosition.coerceAtLeast(0L)
    val dur =
      when {
        mc.duration > 0L -> mc.duration
        room != null && room.currentTrackDurationMs > 0L -> room.currentTrackDurationMs
        else -> 0L
      }
    val expected = room?.expectedPositionMs() ?: pos
    _syncStatus.value =
      _syncStatus.value.copy(
        isBuffering = mc.playbackState == Player.STATE_BUFFERING,
        isPlayingLocally = mc.isPlaying,
        positionMs = pos,
        durationMs = dur,
        syncOffsetMs = abs(pos - expected),
      )
  }

  fun release(stopAudio: Boolean = true) {
    tickerJob?.cancel()
    tickerJob = null
    controller?.let { mc ->
      mc.removeListener(playerListener)
      if (stopAudio) {
        mc.pause()
      }
    }
    controller = null
    controllerFuture?.let { MediaController.releaseFuture(it) }
    controllerFuture = null
  }

  private companion object {
    const val TAG = "SyncedAudioEngine"
    const val EXPLICIT_SYNC_THRESHOLD_MS = 1_500L
    const val CONTINUOUS_DRIFT_THRESHOLD_MS = 3_000L
  }
}
