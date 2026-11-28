package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.MusicRoom
import com.example.data.model.MusicTrack
import com.example.data.model.UiState
import com.example.ui.components.AnimatedEqualizerBars
import com.example.ui.components.TrackArtwork
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.ElectricCoralSoft
import com.example.ui.theme.WarmAmber
import com.example.ui.viewmodel.LobbyViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LobbyScreen(
  viewModel: LobbyViewModel,
  userDisplayName: String,
  onOpenRoom: (String) -> Unit,
  onSignOut: () -> Unit,
) {
  val roomsState by viewModel.roomsState.collectAsStateWithLifecycle()
  val trendingTracks by viewModel.trendingTracks.collectAsStateWithLifecycle()
  val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
  val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()

  val snackbarHostState = remember { SnackbarHostState() }
  var showCreateDialog by remember { mutableStateOf(false) }
  var showJoinDialog by remember { mutableStateOf(false) }

  LaunchedEffect(feedback) {
    feedback?.let { msg ->
      snackbarHostState.showSnackbar(msg)
      viewModel.clearFeedback()
    }
  }

  Scaffold(
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      TopAppBar(
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
          ),
        title = {
          Column {
            Text(
              text = stringResource(id = R.string.app_name),
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "Welcome, $userDisplayName",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        },
        actions = {
          IconButton(
            onClick = onSignOut,
            modifier = Modifier.testTag("sign_out_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Logout,
              contentDescription = "Sign out",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        },
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 760.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            // Create Room Action Card
            Surface(
              shape = RoundedCornerShape(22.dp),
              modifier =
                Modifier.weight(1f)
                  .clip(RoundedCornerShape(22.dp))
                  .clickable { showCreateDialog = true }
                  .testTag("create_room_button"),
            ) {
              Box(
                modifier =
                  Modifier.background(
                      Brush.linearGradient(
                        colors = listOf(ElectricCoral, WarmAmber),
                      ),
                    )
                    .padding(18.dp),
              ) {
                Column {
                  Box(
                    modifier =
                      Modifier.size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Add,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.onPrimary,
                    )
                  }
                  Spacer(modifier = Modifier.height(14.dp))
                  Text(
                    text = "Create Room",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary,
                  )
                  Spacer(modifier = Modifier.height(2.dp))
                  Text(
                    text = "Start a synced session",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.84f),
                  )
                }
              }
            }

            // Join Room Action Card
            Surface(
              shape = RoundedCornerShape(22.dp),
              color = MaterialTheme.colorScheme.surfaceContainerHigh,
              modifier =
                Modifier.weight(1f)
                  .clip(RoundedCornerShape(22.dp))
                  .clickable { showJoinDialog = true }
                  .testTag("join_room_button"),
            ) {
              Column(modifier = Modifier.padding(18.dp)) {
                Box(
                  modifier =
                    Modifier.size(40.dp)
                      .clip(CircleShape)
                      .background(ElectricCoralSoft),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Filled.GroupAdd,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                  )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                  text = "Join by Code",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                  text = "Enter 6-letter invite",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        item {
          Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Your Music Rooms",
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Surface(
              color = MaterialTheme.colorScheme.tertiaryContainer,
              shape = RoundedCornerShape(50),
            ) {
              Text(
                text = "Ad-Free Sync",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
          }
        }

        when (val state = roomsState) {
          is UiState.Loading -> {
            item {
              Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                contentAlignment = Alignment.Center,
              ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
              }
            }
          }
          is UiState.Error -> {
            item {
              Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = state.message,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                  modifier = Modifier.padding(16.dp),
                )
              }
            }
          }
          is UiState.Success -> {
            if (state.data.isEmpty()) {
              item {
                EmptyRoomsCard(onCreateClick = { showCreateDialog = true })
              }
            } else {
              items(items = state.data, key = { it.roomCode }) { room ->
                RoomSummaryCard(
                  room = room,
                  onClick = { onOpenRoom(room.roomCode) },
                )
              }
            }
          }
        }
      }
    }
  }

  if (showCreateDialog) {
    CreateRoomDialog(
      isBusy = isBusy,
      trendingTracks = trendingTracks,
      onDismiss = { showCreateDialog = false },
      onCreate = { name, vibe, starterTrack ->
        viewModel.createRoom(name, vibe, starterTrack) { code ->
          showCreateDialog = false
          onOpenRoom(code)
        }
      },
    )
  }

  if (showJoinDialog) {
    JoinRoomDialog(
      isBusy = isBusy,
      onDismiss = { showJoinDialog = false },
      onJoin = { code ->
        viewModel.joinRoom(code) { joinedCode ->
          showJoinDialog = false
          onOpenRoom(joinedCode)
        }
      },
    )
  }
}

@Composable
private fun RoomSummaryCard(
  room: MusicRoom,
  onClick: () -> Unit,
) {
  Card(
    colors =
      CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
      ),
    shape = RoundedCornerShape(20.dp),
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .clickable(onClick = onClick)
        .testTag("room_card_${room.roomCode}"),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      TrackArtwork(
        artworkUrl = room.currentTrackArtworkUrl,
        contentDescription = room.name,
        size = 64.dp,
        cornerRadius = 14.dp,
      )
      Spacer(modifier = Modifier.width(14.dp))
      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = room.name,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(8.dp),
          ) {
            Text(
              text = room.roomCode,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            )
          }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
          if (room.hasActiveTrack) {
            AnimatedEqualizerBars(active = room.activePlaybackPlaying)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "${room.currentTrackTitle} • ${room.currentTrackArtist}",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          } else {
            Icon(
              imageVector = Icons.Filled.MusicNote,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = "Ready for your first track • ${room.vibe}",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Filled.Headphones,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.size(14.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          val count = room.memberUids.size
          Text(
            text = "$count ${if (count == 1) "listener" else "listeners"} • ${room.vibe}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.tertiary,
          )
        }
      }
      Icon(
        imageVector = Icons.Filled.ChevronRight,
        contentDescription = "Enter room",
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun EmptyRoomsCard(onCreateClick: () -> Unit) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(24.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Image(
        painter = painterResource(id = R.drawable.img_empty_room),
        contentDescription = "No music rooms yet",
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(18.dp)),
      )
      Spacer(modifier = Modifier.height(16.dp))
      Text(
        text = "No Active Listening Rooms",
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = "Create a Bhondu Music room and share the 6-character code so friends can play, pause, search songs, and chat in real time.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(16.dp))
      Button(
        onClick = onCreateClick,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp),
      ) {
        Text("Create Your First Room")
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateRoomDialog(
  isBusy: Boolean,
  trendingTracks: List<MusicTrack>,
  onDismiss: () -> Unit,
  onCreate: (String, String, MusicTrack?) -> Unit,
) {
  val vibes = listOf("Late Night Lo-Fi", "Bollywood Chill", "Indie Pop", "Hip-Hop", "Acoustic")
  var roomName by remember { mutableStateOf("") }
  var selectedVibe by remember { mutableStateOf(vibes.first()) }
  var startWithTrending by remember { mutableStateOf(trendingTracks.isNotEmpty()) }

  AlertDialog(
    onDismissRequest = { if (!isBusy) onDismiss() },
    title = { Text("Create Music Room", style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
          value = roomName,
          onValueChange = { if (it.length <= 50) roomName = it },
          label = { Text("Room Name") },
          placeholder = { Text("e.g. Midnight Jam") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("room_name_input"),
        )
        Text(
          text = "Pick Room Vibe",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          vibes.forEach { vibe ->
            FilterChip(
              selected = selectedVibe == vibe,
              onClick = { selectedVibe = vibe },
              label = { Text(vibe, style = MaterialTheme.typography.labelSmall) },
            )
          }
        }
        val firstTrack = trendingTracks.firstOrNull()
        if (firstTrack != null) {
          FilterChip(
            selected = startWithTrending,
            onClick = { startWithTrending = !startWithTrending },
            label = {
              Text(
                text = "Auto-play: ${firstTrack.title}",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            },
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onCreate(
            roomName,
            selectedVibe,
            if (startWithTrending) trendingTracks.firstOrNull() else null,
          )
        },
        enabled = !isBusy && roomName.trim().length >= 2,
        modifier = Modifier.testTag("confirm_create_room_button"),
      ) {
        if (isBusy) {
          CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        } else {
          Text("Create")
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isBusy) {
        Text("Cancel")
      }
    },
  )
}

@Composable
private fun JoinRoomDialog(
  isBusy: Boolean,
  onDismiss: () -> Unit,
  onJoin: (String) -> Unit,
) {
  var code by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = { if (!isBusy) onDismiss() },
    title = { Text("Join Music Room", style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Enter the 6-character code shared by your friend to sync audio and join the chat.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = code,
          onValueChange = { input ->
            val filtered = input.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }.take(6)
            code = filtered
          },
          label = { Text("Room Code") },
          placeholder = { Text("BHN42X") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
          modifier = Modifier.fillMaxWidth().testTag("join_code_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onJoin(code) },
        enabled = !isBusy && code.length == 6,
        modifier = Modifier.testTag("confirm_join_room_button"),
      ) {
        if (isBusy) {
          CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        } else {
          Text("Join Room")
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isBusy) {
        Text("Cancel")
      }
    },
  )
}
