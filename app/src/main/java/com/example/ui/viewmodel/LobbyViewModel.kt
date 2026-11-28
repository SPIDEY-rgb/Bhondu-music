package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.MusicRoom
import com.example.data.model.MusicTrack
import com.example.data.model.UiState
import com.example.data.repository.MusicSearchRepository
import com.example.data.repository.RoomRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LobbyViewModel(
  private val roomRepository: RoomRepository,
  private val musicSearchRepository: MusicSearchRepository,
  private val currentUserId: String,
) : ViewModel() {

  val roomsState: StateFlow<UiState<List<MusicRoom>>> =
    roomRepository
      .observeMyRooms(currentUserId)
      .map<List<MusicRoom>, UiState<List<MusicRoom>>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing rooms", rootError)
        emit(UiState.Error(rootError.localizedMessage ?: "Failed to load rooms"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  private val _trendingTracks = MutableStateFlow<List<MusicTrack>>(emptyList())
  val trendingTracks: StateFlow<List<MusicTrack>> = _trendingTracks.asStateFlow()

  private val _isBusy = MutableStateFlow(false)
  val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

  private val _feedbackMessage = MutableStateFlow<String?>(null)
  val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

  init {
    loadTrendingTracks()
  }

  private fun loadTrendingTracks() {
    viewModelScope.launch {
      musicSearchRepository.getTrendingMusic().onSuccess { tracks ->
        _trendingTracks.value = tracks
      }
    }
  }

  fun clearFeedback() {
    _feedbackMessage.value = null
  }

  fun createRoom(
    name: String,
    vibe: String,
    starterTrack: MusicTrack? = null,
    onRoomReady: (String) -> Unit,
  ) {
    if (_isBusy.value) return
    val trimmedName = name.trim()
    if (trimmedName.length < 2) {
      _feedbackMessage.value = "Room name must be at least 2 characters."
      return
    }
    viewModelScope.launch {
      _isBusy.value = true
      val result = roomRepository.createRoom(trimmedName, vibe, starterTrack)
      _isBusy.value = false
      result
        .onSuccess { code -> onRoomReady(code) }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Could not create room."
        }
    }
  }

  fun joinRoom(
    code: String,
    onRoomReady: (String) -> Unit,
  ) {
    if (_isBusy.value) return
    val normalized = code.trim().uppercase()
    if (!normalized.matches(Regex("^[A-Z0-9]{6}$"))) {
      _feedbackMessage.value = "Enter a 6-character room code (letters & numbers)."
      return
    }
    viewModelScope.launch {
      _isBusy.value = true
      val result = roomRepository.joinRoomByCode(normalized)
      _isBusy.value = false
      result
        .onSuccess { room -> onRoomReady(room.roomCode) }
        .onFailure { err ->
          _feedbackMessage.value = err.localizedMessage ?: "Could not join room."
        }
    }
  }

  private companion object {
    const val TAG = "LobbyVM"
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}
