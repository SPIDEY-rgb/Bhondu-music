package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.MusicRoom
import com.example.data.model.UiState
import com.example.ui.components.RoomChatPanel
import com.example.ui.components.RoomPlayerCard
import com.example.ui.components.RoomQueuePanel
import com.example.ui.components.RoomSearchPanel
import com.example.ui.viewmodel.RoomViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomScreen(
  viewModel: RoomViewModel,
  currentUserId: String,
  onNavigateBack: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  val roomState by viewModel.roomState.collectAsStateWithLifecycle()
  val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
  val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
  val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
  val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
  val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()

  val snackbarHostState = remember { SnackbarHostState() }
  var selectedTab by remember { mutableIntStateOf(0) } // 0 = Chat, 1 = Search, 2 = Queue
  var showListenersDialog by remember { mutableStateOf(false) }
  var showMenu by remember { mutableStateOf(false) }

  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }

  LaunchedEffect(Unit) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      if (!granted) {
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
    }
  }

  LaunchedEffect(feedback) {
    feedback?.let { msg ->
      snackbarHostState.showSnackbar(msg)
      viewModel.clearFeedback()
    }
  }

  val activeRoom = (roomState as? UiState.Success)?.data

  Scaffold(
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      TopAppBar(
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
          ),
        navigationIcon = {
          IconButton(
            onClick = onNavigateBack,
            modifier = Modifier.testTag("room_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back to rooms",
            )
          }
        },
        title = {
          if (activeRoom != null) {
            Column {
              Text(
                text = activeRoom.name,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = activeRoom.vibe,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          } else {
            Text(text = "Music Room", style = MaterialTheme.typography.titleLarge)
          }
        },
        actions = {
          if (activeRoom != null) {
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainerHigh,
              shape = RoundedCornerShape(50),
              modifier =
                Modifier.clip(RoundedCornerShape(50))
                  .clickable {
                    shareRoomCode(context, activeRoom)
                    scope.launch {
                      snackbarHostState.showSnackbar("Copied room code ${activeRoom.roomCode}")
                    }
                  }
                  .testTag("share_room_code_button"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = activeRoom.roomCode,
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.secondary,
                  fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                  imageVector = Icons.Filled.Share,
                  contentDescription = "Share room code",
                  tint = MaterialTheme.colorScheme.secondary,
                  modifier = Modifier.size(15.dp),
                )
              }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Surface(
              color = MaterialTheme.colorScheme.tertiaryContainer,
              shape = RoundedCornerShape(50),
              modifier =
                Modifier.clip(RoundedCornerShape(50))
                  .clickable { showListenersDialog = true }
                  .testTag("listeners_chip"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = Icons.Filled.Group,
                  contentDescription = "Listeners",
                  tint = MaterialTheme.colorScheme.tertiary,
                  modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = "${activeRoom.memberUids.size}",
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.tertiary,
                )
              }
            }

            Box {
              IconButton(
                onClick = { showMenu = true },
                modifier = Modifier.testTag("room_menu_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.MoreVert,
                  contentDescription = "Room options",
                )
              }
              DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                DropdownMenuItem(
                  text = { Text("Leave Room") },
                  onClick = {
                    showMenu = false
                    viewModel.leaveRoom(onNavigateBack)
                  },
                )
                if (activeRoom.hostUid == currentUserId) {
                  DropdownMenuItem(
                    text = {
                      Text("Close Room for All", color = MaterialTheme.colorScheme.error)
                    },
                    onClick = {
                      showMenu = false
                      viewModel.deleteRoom(onNavigateBack)
                    },
                  )
                }
              }
            }
          }
        },
      )
    },
  ) { innerPadding ->
    Box(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .imePadding()
          .navigationBarsPadding(),
    ) {
      when (val state = roomState) {
        is UiState.Loading -> {
          CircularProgressIndicator(
            modifier = Modifier.align(Alignment.Center),
            color = MaterialTheme.colorScheme.primary,
          )
        }
        is UiState.Error -> {
          Column(
            modifier = Modifier.align(Alignment.Center).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Text(
              text = state.message,
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.error,
            )
            Spacer(modifier = Modifier.height(12.dp))
            TextButton(onClick = onNavigateBack) {
              Text("Back to Rooms")
            }
          }
        }
        is UiState.Success -> {
          val room = state.data
          if (room == null) {
            Column(
              modifier = Modifier.align(Alignment.Center).padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Text(
                text = "This music room was closed by the host.",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Spacer(modifier = Modifier.height(12.dp))
              TextButton(onClick = onNavigateBack) {
                Text("Return to Lobby")
              }
            }
          } else {
            BoxWithConstraints(
              modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
              val isWide = maxWidth >= 720.dp

              if (isWide) {
                // Expanded / Tablet Canonical Supporting-Pane Layout:
                // Left: Synced Player + Search/Queue; Right: Live Room Chat
                Row(
                  modifier = Modifier.fillMaxSize(),
                  horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                  Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    RoomPlayerCard(
                      room = room,
                      syncStatus = syncStatus,
                      onTogglePlayPause = viewModel::togglePlayPause,
                      onSeekTo = viewModel::seekTo,
                      onRestartOrPrev = viewModel::restartTrack,
                      onSkipNext = viewModel::skipToNext,
                      onOpenSearch = { selectedTab = 1 },
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    var wideTab by remember { mutableIntStateOf(0) }
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                      SegmentedButton(
                        selected = wideTab == 0,
                        onClick = { wideTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        icon = {
                          Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                      ) {
                        Text("Search Music")
                      }
                      SegmentedButton(
                        selected = wideTab == 1,
                        onClick = { wideTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        icon = {
                          Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                      ) {
                        Text("Queue (${room.queue.size})")
                      }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                      if (wideTab == 0) {
                        RoomSearchPanel(
                          searchQuery = searchQuery,
                          searchResults = searchResults,
                          onQueryChange = viewModel::onSearchQueryChanged,
                          onSubmitSearch = viewModel::submitSearch,
                          onPlayNow = viewModel::playTrackNow,
                          onAddToQueue = viewModel::addToQueue,
                        )
                      } else {
                        RoomQueuePanel(
                          queue = room.queue,
                          onPlayQueueItem = viewModel::playTrackNow,
                          onRemoveQueueItem = viewModel::removeFromQueue,
                        )
                      }
                    }
                  }

                  Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                  ) {
                    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                      Text(
                        text = "Live Room Chat",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(bottom = 8.dp),
                      )
                      RoomChatPanel(
                        messagesState = messagesState,
                        currentUserId = currentUserId,
                        onSendMessage = viewModel::sendMessage,
                        modifier = Modifier.weight(1f),
                      )
                    }
                  }
                }
              } else {
                // Compact Handheld Layout: Persistent Player on Top + Chat/Search/Queue below
                Column(modifier = Modifier.fillMaxSize()) {
                  RoomPlayerCard(
                    room = room,
                    syncStatus = syncStatus,
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onSeekTo = viewModel::seekTo,
                    onRestartOrPrev = viewModel::restartTrack,
                    onSkipNext = viewModel::skipToNext,
                    onOpenSearch = { selectedTab = 1 },
                  )

                  Spacer(modifier = Modifier.height(10.dp))

                  SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                      selected = selectedTab == 0,
                      onClick = { selectedTab = 0 },
                      shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                      icon = {
                        Icon(
                          Icons.AutoMirrored.Filled.Chat,
                          contentDescription = null,
                          modifier = Modifier.size(16.dp),
                        )
                      },
                      modifier = Modifier.testTag("tab_chat"),
                    ) {
                      Text("Chat", maxLines = 1)
                    }
                    SegmentedButton(
                      selected = selectedTab == 1,
                      onClick = { selectedTab = 1 },
                      shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                      icon = {
                        Icon(
                          Icons.Filled.Search,
                          contentDescription = null,
                          modifier = Modifier.size(16.dp),
                        )
                      },
                      modifier = Modifier.testTag("tab_search"),
                    ) {
                      Text("Search", maxLines = 1)
                    }
                    SegmentedButton(
                      selected = selectedTab == 2,
                      onClick = { selectedTab = 2 },
                      shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                      icon = {
                        Icon(
                          Icons.AutoMirrored.Filled.QueueMusic,
                          contentDescription = null,
                          modifier = Modifier.size(16.dp),
                        )
                      },
                      modifier = Modifier.testTag("tab_queue"),
                    ) {
                      Text("Queue (${room.queue.size})", maxLines = 1)
                    }
                  }

                  Spacer(modifier = Modifier.height(8.dp))

                  Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (selectedTab) {
                      0 ->
                        RoomChatPanel(
                          messagesState = messagesState,
                          currentUserId = currentUserId,
                          onSendMessage = viewModel::sendMessage,
                        )
                      1 ->
                        RoomSearchPanel(
                          searchQuery = searchQuery,
                          searchResults = searchResults,
                          onQueryChange = viewModel::onSearchQueryChanged,
                          onSubmitSearch = viewModel::submitSearch,
                          onPlayNow = { track ->
                            viewModel.playTrackNow(track)
                            selectedTab = 0
                          },
                          onAddToQueue = viewModel::addToQueue,
                        )
                      2 ->
                        RoomQueuePanel(
                          queue = room.queue,
                          onPlayQueueItem = { track ->
                            viewModel.playTrackNow(track)
                            selectedTab = 0
                          },
                          onRemoveQueueItem = viewModel::removeFromQueue,
                        )
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showListenersDialog && activeRoom != null) {
    AlertDialog(
      onDismissRequest = { showListenersDialog = false },
      title = {
        Text("Listeners in ${activeRoom.name}", style = MaterialTheme.typography.titleLarge)
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Everyone in this room can play, pause, seek, queue, and change songs.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(4.dp))
          activeRoom.memberUids.forEach { uid ->
            val name = activeRoom.memberNames[uid] ?: "Listener"
            Row(verticalAlignment = Alignment.CenterVertically) {
              Box(
                modifier =
                  Modifier.size(32.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = name.take(1).uppercase(),
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text =
                  buildString {
                    append(name)
                    if (uid == activeRoom.hostUid) append(" (Host)")
                    if (uid == currentUserId) append(" • You")
                  },
                style = MaterialTheme.typography.bodyLarge,
              )
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showListenersDialog = false }) {
          Text("Done")
        }
      },
    )
  }
}

private fun shareRoomCode(
  context: Context,
  room: MusicRoom,
) {
  val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
  clipboard?.setPrimaryClip(ClipData.newPlainText("Room Code", room.roomCode))

  val shareIntent =
    Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(
        Intent.EXTRA_TEXT,
        "Listen with me in '${room.name}' on Bhondu Music! Join with room code: ${room.roomCode}",
      )
    }
  context.startActivity(Intent.createChooser(shareIntent, "Share Bhondu Music Room"))
}
