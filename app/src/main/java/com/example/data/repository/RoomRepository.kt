package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.ChatMessage
import com.example.data.model.MusicRoom
import com.example.data.model.MusicTrack
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class RoomRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(
    context: Context,
  ) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id),
    ),
  )

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

  fun currentDisplayName(): String {
    val user = auth.currentUser
    return user?.displayName?.trim()?.takeIf { it.isNotBlank() }
      ?: user?.email?.substringBefore('@')?.takeIf { it.isNotBlank() }
      ?: "Listener"
  }

  suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
    val uid = user.uid
    val path = "users/$uid"
    return try {
      val docRef = db.collection("users").document(uid)
      val snap = docRef.get().await()
      val safeName =
        user.displayName?.trim()?.takeIf { it.isNotBlank() }
          ?: user.email?.substringBefore('@')?.takeIf { it.isNotBlank() }
          ?: "Bhondu Listener"
      val photo = user.photoUrl?.toString()?.take(500)
      if (!snap.exists()) {
        val payload =
          mutableMapOf<String, Any>(
              "userId" to uid,
              "displayName" to safeName.take(60),
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
            .apply {
              if (!photo.isNullOrBlank()) put("photoUrl", photo)
            }
        docRef.set(payload).await()
      } else {
        val updates =
          mutableMapOf<String, Any>(
              "displayName" to safeName.take(60),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
            .apply {
              if (!photo.isNullOrBlank()) put("photoUrl", photo)
            }
        docRef.update(updates).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  fun observeMyRooms(userId: String): Flow<List<MusicRoom>> = flow {
    if (userId.isBlank()) {
      emit(emptyList())
      return@flow
    }
    val path = "rooms"
    emitAll(
      db.collection(path)
        .whereArrayContains("memberUids", userId)
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(MusicRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        },
    )
  }

  fun observeRoom(roomCode: String): Flow<MusicRoom?> = flow {
    val uid = requireUserId()
    val normalized = roomCode.trim().uppercase()
    val docRef = db.collection("rooms").document(normalized)
    emitAll(
      docRef
        .snapshots()
        .map { snapshot ->
          if (!snapshot.exists()) null
          else snapshot.toObject(MusicRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
          }
          throw error
        },
    )
  }

  fun observeMessages(roomCode: String, userId: String): Flow<List<ChatMessage>> = flow {
    if (userId.isBlank() || roomCode.isBlank()) {
      emit(emptyList())
      return@flow
    }
    val normalized = roomCode.trim().uppercase()
    val path = "rooms/$normalized/messages"
    emitAll(
      db.collection("rooms")
        .document(normalized)
        .collection("messages")
        .whereArrayContains("memberUids", userId)
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.createdAt ?: Timestamp.now() }
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        },
    )
  }

  suspend fun createRoom(
    name: String,
    vibe: String,
    initialTrack: MusicTrack? = null,
  ): Result<String> {
    var docPath = "rooms"
    return try {
      val uid = requireUserId()
      val safeName = name.trim().take(50)
      val safeVibe = vibe.trim().ifBlank { "Chill Vibes" }.take(30)
      require(safeName.length >= 2) { "Room name must be at least 2 characters" }
      val displayName = currentDisplayName().take(60)

      var chosenCode = generateRoomCode()
      for (attempt in 0 until 4) {
        val candidateRef = db.collection("rooms").document(chosenCode)
        if (!candidateRef.get().await().exists()) break
        chosenCode = generateRoomCode()
      }

      val roomRef = db.collection("rooms").document(chosenCode)
      docPath = roomRef.path

      val payload =
        mapOf(
          "roomCode" to chosenCode,
          "name" to safeName,
          "vibe" to safeVibe,
          "hostUid" to uid,
          "hostName" to displayName,
          "memberUids" to listOf(uid),
          "memberNames" to mapOf(uid to displayName),
          "currentTrackId" to (initialTrack?.id?.take(128) ?: ""),
          "currentTrackTitle" to (initialTrack?.title?.take(150) ?: ""),
          "currentTrackArtist" to (initialTrack?.artist?.take(120) ?: ""),
          "currentTrackArtworkUrl" to (initialTrack?.artworkUrl?.take(600) ?: ""),
          "currentTrackStreamUrl" to (initialTrack?.streamUrl?.take(600) ?: ""),
          "currentTrackDurationMs" to (initialTrack?.durationMs?.coerceIn(0L, 36_000_000L) ?: 0L),
          "playbackStatus" to if (initialTrack != null) "playing" else "paused",
          "positionAtAnchorMs" to 0L,
          "playbackAnchorServerTime" to FieldValue.serverTimestamp(),
          "playbackRevision" to 1L,
          "updatedByUid" to uid,
          "updatedByName" to displayName,
          "queue" to emptyList<Map<String, Any>>(),
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )

      roomRef.set(payload).await()

      // Post initial welcome message in room chat
      sendSystemMessageInternal(
        roomCode = chosenCode,
        senderUid = uid,
        senderName = displayName,
        memberUids = listOf(uid),
        text = "created the room • Share code $chosenCode to listen together",
      )

      Result.success(chosenCode)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun joinRoomByCode(rawCode: String): Result<MusicRoom> {
    val code = rawCode.trim().uppercase()
    val docPath = "rooms/$code"
    return try {
      val uid = requireUserId()
      require(code.matches(ROOM_CODE_REGEX)) { "Enter a valid 6-character room code (A-Z, 0-9)." }
      val displayName = currentDisplayName().take(60)
      val roomRef = db.collection("rooms").document(code)
      val snap = roomRef.get().await()
      if (!snap.exists()) {
        return Result.failure(IllegalArgumentException("No room found with code $code"))
      }
      val room =
        snap.toObject(MusicRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: return Result.failure(IllegalStateException("Unable to load room $code"))

      if (uid in room.memberUids) {
        return Result.success(room)
      }
      if (room.memberUids.size >= 30) {
        return Result.failure(IllegalStateException("This room has reached the 30 listener limit."))
      }

      val updatedMembers = room.memberUids + uid
      val updatedNames = room.memberNames.toMutableMap().apply { put(uid, displayName) }

      roomRef
        .update(
          mapOf(
            "memberUids" to updatedMembers,
            "memberNames" to updatedNames,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        .await()

      sendSystemMessageInternal(
        roomCode = code,
        senderUid = uid,
        senderName = displayName,
        memberUids = updatedMembers,
        text = "joined the room",
      )

      Result.success(room.copy(memberUids = updatedMembers, memberNames = updatedNames))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun leaveRoom(room: MusicRoom): Result<Unit> {
    val docPath = "rooms/${room.roomCode}"
    return try {
      val uid = requireUserId()
      val displayName = currentDisplayName().take(60)
      if (uid !in room.memberUids) return Result.success(Unit)
      if (room.hostUid == uid && room.memberUids.size <= 1) {
        // Solo host leaving deletes the empty room
        return deleteRoom(room.roomCode)
      }
      val remainingMembers = room.memberUids.filterNot { it == uid }
      if (remainingMembers.isEmpty()) {
        return deleteRoom(room.roomCode)
      }
      val remainingNames = room.memberNames.filterKeys { it != uid }
      db.collection("rooms")
        .document(room.roomCode)
        .update(
          mapOf(
            "memberUids" to remainingMembers,
            "memberNames" to remainingNames,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        .await()

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteRoom(roomCode: String): Result<Unit> {
    val normalized = roomCode.trim().uppercase()
    val docPath = "rooms/$normalized"
    return try {
      requireUserId()
      db.collection("rooms").document(normalized).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  suspend fun playTrackNow(room: MusicRoom, track: MusicTrack): Result<Unit> {
    val docPath = "rooms/${room.roomCode}"
    return try {
      val uid = requireUserId()
      val displayName = currentDisplayName().take(60)
      val payload =
        mapOf(
          "currentTrackId" to track.id.take(128),
          "currentTrackTitle" to track.title.take(150),
          "currentTrackArtist" to track.artist.take(120),
          "currentTrackArtworkUrl" to track.artworkUrl.take(600),
          "currentTrackStreamUrl" to track.streamUrl.take(600),
          "currentTrackDurationMs" to track.durationMs.coerceIn(0L, 36_000_000L),
          "playbackStatus" to "playing",
          "positionAtAnchorMs" to 0L,
          "playbackAnchorServerTime" to FieldValue.serverTimestamp(),
          "playbackRevision" to room.playbackRevision + 1L,
          "updatedByUid" to uid,
          "updatedByName" to displayName,
          "queue" to room.queue.map { it.toMap() },
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      db.collection("rooms").document(room.roomCode).update(payload).await()
      sendSystemMessageInternal(
        roomCode = room.roomCode,
        senderUid = uid,
        senderName = displayName,
        memberUids = room.memberUids,
        text = "started playing \"${track.title.take(60)}\" by ${track.artist.take(40)}",
      )
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun togglePlayPause(room: MusicRoom, currentPositionMs: Long): Result<Unit> {
    val docPath = "rooms/${room.roomCode}"
    return try {
      val uid = requireUserId()
      if (!room.hasActiveTrack) {
        return Result.failure(IllegalStateException("Pick a song first to start playback."))
      }
      val displayName = currentDisplayName().take(60)
      val nextStatus = if (room.playbackStatus == "playing") "paused" else "playing"
      val clampedPos = currentPositionMs.coerceIn(0L, 36_000_000L)
      val payload =
        mapOf(
          "playbackStatus" to nextStatus,
          "positionAtAnchorMs" to clampedPos,
          "playbackAnchorServerTime" to FieldValue.serverTimestamp(),
          "playbackRevision" to room.playbackRevision + 1L,
          "updatedByUid" to uid,
          "updatedByName" to displayName,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      db.collection("rooms").document(room.roomCode).update(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun seekTo(room: MusicRoom, targetPositionMs: Long): Result<Unit> {
    val docPath = "rooms/${room.roomCode}"
    return try {
      val uid = requireUserId()
      if (!room.hasActiveTrack) return Result.success(Unit)
      val displayName = currentDisplayName().take(60)
      val clampedPos = targetPositionMs.coerceIn(0L, 36_000_000L)
      val payload =
        mapOf(
          "positionAtAnchorMs" to clampedPos,
          "playbackAnchorServerTime" to FieldValue.serverTimestamp(),
          "playbackRevision" to room.playbackRevision + 1L,
          "updatedByUid" to uid,
          "updatedByName" to displayName,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      db.collection("rooms").document(room.roomCode).update(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun addToQueue(room: MusicRoom, track: MusicTrack): Result<Unit> {
    if (!room.hasActiveTrack) {
      return playTrackNow(room, track)
    }
    val docPath = "rooms/${room.roomCode}"
    return try {
      val uid = requireUserId()
      val displayName = currentDisplayName().take(60)
      if (room.queue.size >= 25) {
        return Result.failure(IllegalStateException("Queue is full (maximum 25 songs)."))
      }
      val updatedQueue = (room.queue + track.toQueueTrack(displayName)).map { it.toMap() }
      val payload =
        mapOf(
          "queue" to updatedQueue,
          "playbackRevision" to room.playbackRevision + 1L,
          "updatedByUid" to uid,
          "updatedByName" to displayName,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      db.collection("rooms").document(room.roomCode).update(payload).await()
      sendSystemMessageInternal(
        roomCode = room.roomCode,
        senderUid = uid,
        senderName = displayName,
        memberUids = room.memberUids,
        text = "queued \"${track.title.take(60)}\"",
      )
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun skipToNext(room: MusicRoom): Result<Unit> {
    val docPath = "rooms/${room.roomCode}"
    return try {
      val uid = requireUserId()
      val displayName = currentDisplayName().take(60)
      val nextItem = room.queue.firstOrNull()
      if (nextItem == null) {
        // Restart current track or pause if queue is empty
        return seekTo(room, 0L)
      }
      val remainingQueue = room.queue.drop(1).map { it.toMap() }
      val payload =
        mapOf(
          "currentTrackId" to nextItem.trackId.take(128),
          "currentTrackTitle" to nextItem.title.take(150),
          "currentTrackArtist" to nextItem.artist.take(120),
          "currentTrackArtworkUrl" to nextItem.artworkUrl.take(600),
          "currentTrackStreamUrl" to nextItem.streamUrl.take(600),
          "currentTrackDurationMs" to nextItem.durationMs.coerceIn(0L, 36_000_000L),
          "playbackStatus" to "playing",
          "positionAtAnchorMs" to 0L,
          "playbackAnchorServerTime" to FieldValue.serverTimestamp(),
          "playbackRevision" to room.playbackRevision + 1L,
          "updatedByUid" to uid,
          "updatedByName" to displayName,
          "queue" to remainingQueue,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      db.collection("rooms").document(room.roomCode).update(payload).await()
      sendSystemMessageInternal(
        roomCode = room.roomCode,
        senderUid = uid,
        senderName = displayName,
        memberUids = room.memberUids,
        text = "skipped to \"${nextItem.title.take(60)}\"",
      )
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun removeFromQueue(room: MusicRoom, index: Int): Result<Unit> {
    val docPath = "rooms/${room.roomCode}"
    return try {
      val uid = requireUserId()
      if (index !in room.queue.indices) return Result.success(Unit)
      val displayName = currentDisplayName().take(60)
      val updatedQueue = room.queue.filterIndexed { i, _ -> i != index }.map { it.toMap() }
      db.collection("rooms")
        .document(room.roomCode)
        .update(
          mapOf(
            "queue" to updatedQueue,
            "playbackRevision" to room.playbackRevision + 1L,
            "updatedByUid" to uid,
            "updatedByName" to displayName,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun sendChatMessage(room: MusicRoom, rawText: String): Result<Unit> {
    val trimmed = rawText.trim().take(500)
    if (trimmed.isEmpty()) return Result.success(Unit)
    val docRef = db.collection("rooms").document(room.roomCode).collection("messages").document()
    return try {
      val uid = requireUserId()
      val displayName = currentDisplayName().take(60)
      val payload =
        mapOf(
          "roomId" to room.roomCode,
          "senderUid" to uid,
          "senderName" to displayName,
          "text" to trimmed,
          "messageType" to "chat",
          "memberUids" to room.memberUids,
          "createdAt" to FieldValue.serverTimestamp(),
        )
      docRef.set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docRef.path)
      Result.failure(e)
    }
  }

  private suspend fun sendSystemMessageInternal(
    roomCode: String,
    senderUid: String,
    senderName: String,
    memberUids: List<String>,
    text: String,
  ) {
    try {
      val msgRef = db.collection("rooms").document(roomCode).collection("messages").document()
      val payload =
        mapOf(
          "roomId" to roomCode,
          "senderUid" to senderUid,
          "senderName" to senderName.take(60),
          "text" to text.take(500),
          "messageType" to "system",
          "memberUids" to memberUids,
          "createdAt" to FieldValue.serverTimestamp(),
        )
      msgRef.set(payload).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      // System feed notices are best-effort and never fail playback actions
      handleFirestoreError(e, OperationType.CREATE, "rooms/$roomCode/messages")
    }
  }

  private fun generateRoomCode(): String {
    val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    return buildString(6) {
      repeat(6) { append(chars[Random.nextInt(chars.length)]) }
    }
  }

  private companion object {
    val ROOM_CODE_REGEX = Regex("^[A-Z0-9]{6}$")
  }
}
