package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ChatMessage
import com.example.data.model.MusicRoom
import com.example.data.model.MusicTrack
import com.example.data.model.UiState
import com.example.data.repository.MusicSearchRepository
import com.example.data.repository.RoomRepository
import com.example.player.AudioSyncStatus
import com.example.player.SyncedAudioEngine
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RoomViewModel(
  appContext: Context,
  private val roomRepository: RoomRepository,
  private val musicSearchRepository: MusicSearchRepository,
  private val roomCode: String,
  private val currentUserId: String,
) : ViewModel() {

  private var latestRoomSnapshot: MusicRoom? = null

  private val audioEngine =
    SyncedAudioEngine(
      context = appContext,
      scope = viewModelScope,
      onTrackCompleted = { handleTrackCompleted() },
    )

  val syncStatus: StateFlow<AudioSyncStatus> = audioEngine.syncStatus

  val roomState: StateFlow<UiState<MusicRoom?>> =
    roomRepository
      .observeRoom(roomCode)
      .onEach { room ->
        latestRoomSnapshot = room
        if (room != null) {
          audioEngine.applyRoomState(room)
        }
      }
      .map<MusicRoom?, UiState<MusicRoom?>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing room $roomCode", rootError)
        emit(UiState.Error(rootError.localizedMessage ?: "Failed to sync room"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val messagesState: StateFlow<UiState<List<ChatMessage>>> =
    roomRepository
      .observeMessages(roomCode, currentUserId)
      .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing messages in $roomCode", rootError)
        emit(UiState.Error(rootError.localizedMessage ?: "Failed to load chat"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _searchResults = MutableStateFlow<UiState<List<MusicTrack>>>(UiState.Loading)
  val searchResults: StateFlow<UiState<List<MusicTrack>>> = _searchResults.asStateFlow()

  private val _feedbackMessage = MutableStateFlow<String?>(null)
  val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

  private var searchJob: Job? = null

  init {
    audioEngine.connect()
    performSearch("")
  }

  fun clearFeedback() {
    _feedbackMessage.value = null
  }

  fun onSearchQueryChanged(newQuery: String) {
    _searchQuery.value = newQuery
    searchJob?.cancel()
    searchJob =
      viewModelScope.launch {
        delay(350L)
        performSearch(newQuery)
      }
  }

  fun submitSearch() {
    searchJob?.cancel()
    performSearch(_searchQuery.value)
  }

  private fun performSearch(query: String) {
    viewModelScope.launch {
      _searchResults.value = UiState.Loading
      val result =
        if (query.isBlank()) musicSearchRepository.getTrendingMusic()
        else musicSearchRepository.searchMusic(query)
      result
        .onSuccess { tracks -> _searchResults.value = UiState.Success(tracks) }
        .onFailure { err ->
          _searchResults.value = UiState.Error(err.localizedMessage ?: "Music search failed")
        }
    }
  }

  fun playTrackNow(track: MusicTrack) {
    val room = latestRoomSnapshot ?: return
    viewModelScope.launch {
      roomRepository.playTrackNow(room, track).onFailure { err ->
        _feedbackMessage.value = err.localizedMessage ?: "Unable to play track"
      }
    }
  }

  fun addToQueue(track: MusicTrack) {
    val room = latestRoomSnapshot ?: return
    viewModelScope.launch {
      roomRepository
        .addToQueue(room, track)
        .onSuccess {
          _feedbackMessage.value =
            if (room.hasActiveTrack) "Added \"${track.title}\" to queue"
            else "Playing \"${track.title}\""
        }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Unable to queue track"
        }
    }
  }

  fun togglePlayPause() {
    val room = latestRoomSnapshot ?: return
    val pos = audioEngine.currentPlaybackPositionMs()
    viewModelScope.launch {
      roomRepository.togglePlayPause(room, pos).onFailure { err ->
        _feedbackMessage.value = err.localizedMessage ?: "Unable to toggle playback"
      }
    }
  }

  fun seekTo(positionMs: Long) {
    val room = latestRoomSnapshot ?: return
    viewModelScope.launch {
      roomRepository.seekTo(room, positionMs).onFailure { err ->
        _feedbackMessage.value = err.localizedMessage ?: "Unable to seek"
      }
    }
  }

  fun skipToNext() {
    val room = latestRoomSnapshot ?: return
    viewModelScope.launch {
      roomRepository.skipToNext(room).onFailure { err ->
        _feedbackMessage.value = err.localizedMessage ?: "Unable to skip track"
      }
    }
  }

  fun restartTrack() {
    seekTo(0L)
  }

  fun removeFromQueue(index: Int) {
    val room = latestRoomSnapshot ?: return
    viewModelScope.launch {
      roomRepository.removeFromQueue(room, index).onFailure { err ->
        _feedbackMessage.value = err.localizedMessage ?: "Unable to update queue"
      }
    }
  }

  fun sendMessage(text: String) {
    val room = latestRoomSnapshot ?: return
    if (text.isBlank()) return
    viewModelScope.launch {
      roomRepository.sendChatMessage(room, text).onFailure { err ->
        _feedbackMessage.value = err.localizedMessage ?: "Message failed to send"
      }
    }
  }

  fun leaveRoom(onLeft: () -> Unit) {
    val room = latestRoomSnapshot
    if (room == null) {
      audioEngine.release(stopAudio = true)
      onLeft()
      return
    }
    viewModelScope.launch {
      audioEngine.release(stopAudio = true)
      roomRepository.leaveRoom(room)
      onLeft()
    }
  }

  fun deleteRoom(onDeleted: () -> Unit) {
    viewModelScope.launch {
      audioEngine.release(stopAudio = true)
      roomRepository.deleteRoom(roomCode).onFailure { err ->
        _feedbackMessage.value = err.localizedMessage ?: "Could not close room"
      }
      onDeleted()
    }
  }

  private fun handleTrackCompleted() {
    val room = latestRoomSnapshot ?: return
    if (room.queue.isEmpty()) return
    val expectedRev = room.playbackRevision
    viewModelScope.launch {
      // Host advances immediately; non-host waits 1.2s in case host already advanced
      if (room.hostUid != currentUserId) {
        delay(1200L)
      }
      val latest = latestRoomSnapshot ?: return@launch
      if (latest.playbackRevision == expectedRev && latest.queue.isNotEmpty()) {
        roomRepository.skipToNext(latest)
      }
    }
  }

  override fun onCleared() {
    super.onCleared()
    audioEngine.release(stopAudio = true)
  }

  private companion object {
    const val TAG = "RoomVM"
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}
