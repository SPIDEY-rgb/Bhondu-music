package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ChatMessage
import com.example.data.model.MusicTrack
import com.example.data.model.QueueTrack
import com.example.data.model.UiState

@Composable
fun RoomChatPanel(
  messagesState: UiState<List<ChatMessage>>,
  currentUserId: String,
  onSendMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var messageText by remember { mutableStateOf("") }
  val listState = rememberLazyListState()

  val messageCount = (messagesState as? UiState.Success)?.data?.size ?: 0
  LaunchedEffect(messageCount) {
    if (messageCount > 0) {
      listState.animateScrollToItem(messageCount - 1)
    }
  }

  Column(modifier = modifier.fillMaxSize()) {
    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      when (messagesState) {
        is UiState.Loading -> {
          CircularProgressIndicator(
            modifier = Modifier.align(Alignment.Center),
            color = MaterialTheme.colorScheme.primary,
          )
        }
        is UiState.Error -> {
          Text(
            text = messagesState.message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.align(Alignment.Center).padding(16.dp),
          )
        }
        is UiState.Success -> {
          val messages = messagesState.data
          if (messages.isEmpty()) {
            Column(
              modifier = Modifier.align(Alignment.Center).padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Icon(
                imageVector = Icons.Filled.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(36.dp),
              )
              Spacer(modifier = Modifier.height(8.dp))
              Text(
                text = "Say hello while the music plays!",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          } else {
            LazyColumn(
              state = listState,
              modifier = Modifier.fillMaxSize(),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              items(items = messages, key = { it.id.ifBlank { "${it.senderUid}_${it.text}_${it.createdAt}" } }) { msg ->
                if (msg.messageType == "system") {
                  SystemChatEventRow(msg = msg)
                } else {
                  ChatBubbleRow(
                    msg = msg,
                    isSelf = msg.senderUid == currentUserId,
                  )
                }
              }
            }
          }
        }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      OutlinedTextField(
        value = messageText,
        onValueChange = { if (it.length <= 500) messageText = it },
        placeholder = { Text(stringResource(id = R.string.chat_input_hint)) },
        singleLine = true,
        shape = RoundedCornerShape(24.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
        keyboardActions =
          KeyboardActions(
            onSend = {
              if (messageText.isNotBlank()) {
                onSendMessage(messageText)
                messageText = ""
              }
            },
          ),
        modifier = Modifier.weight(1f).testTag("chat_message_input"),
      )

      Box(
        modifier =
          Modifier.size(50.dp)
            .clip(CircleShape)
            .background(
              if (messageText.isNotBlank()) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
        contentAlignment = Alignment.Center,
      ) {
        IconButton(
          onClick = {
            if (messageText.isNotBlank()) {
              onSendMessage(messageText)
              messageText = ""
            }
          },
          enabled = messageText.isNotBlank(),
          modifier = Modifier.size(50.dp).testTag("send_chat_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Send,
            contentDescription = "Send message",
            tint =
              if (messageText.isNotBlank()) MaterialTheme.colorScheme.onPrimary
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun SystemChatEventRow(msg: ChatMessage) {
  Box(
    modifier = Modifier.fillMaxWidth(),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
      shape = RoundedCornerShape(50),
    ) {
      Text(
        text = "${msg.senderName} ${msg.text}",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
      )
    }
  }
}

@Composable
private fun ChatBubbleRow(
  msg: ChatMessage,
  isSelf: Boolean,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = if (isSelf) Arrangement.End else Arrangement.Start,
  ) {
    Surface(
      color =
        if (isSelf) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerHigh,
      shape =
        RoundedCornerShape(
          topStart = 18.dp,
          topEnd = 18.dp,
          bottomStart = if (isSelf) 18.dp else 4.dp,
          bottomEnd = if (isSelf) 4.dp else 18.dp,
        ),
      modifier = Modifier.widthIn(max = 310.dp),
    ) {
      Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)) {
        if (!isSelf) {
          Text(
            text = msg.senderName,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
            fontWeight = FontWeight.Bold,
          )
          Spacer(modifier = Modifier.height(2.dp))
        }
        Text(
          text = msg.text,
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
    }
  }
}

@Composable
fun RoomSearchPanel(
  searchQuery: String,
  searchResults: UiState<List<MusicTrack>>,
  onQueryChange: (String) -> Unit,
  onSubmitSearch: () -> Unit,
  onPlayNow: (MusicTrack) -> Unit,
  onAddToQueue: (MusicTrack) -> Unit,
  modifier: Modifier = Modifier,
) {
  val quickMoods = listOf("Lo-Fi", "Bollywood", "Indie", "Electronic", "Hip-Hop", "Acoustic")

  Column(modifier = modifier.fillMaxSize()) {
    OutlinedTextField(
      value = searchQuery,
      onValueChange = onQueryChange,
      placeholder = { Text(stringResource(id = R.string.search_music_hint)) },
      leadingIcon = {
        Icon(imageVector = Icons.Filled.Search, contentDescription = null)
      },
      trailingIcon = {
        if (searchQuery.isNotEmpty()) {
          IconButton(onClick = { onQueryChange("") }) {
            Icon(imageVector = Icons.Filled.Close, contentDescription = "Clear search")
          }
        }
      },
      singleLine = true,
      shape = RoundedCornerShape(18.dp),
      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
      keyboardActions = KeyboardActions(onSearch = { onSubmitSearch() }),
      modifier = Modifier.fillMaxWidth().testTag("music_search_input"),
    )

    Spacer(modifier = Modifier.height(8.dp))

    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      quickMoods.forEach { mood ->
        FilterChip(
          selected = searchQuery.equals(mood, ignoreCase = true),
          onClick = { onQueryChange(mood) },
          label = { Text(mood, style = MaterialTheme.typography.labelSmall) },
        )
      }
    }

    Spacer(modifier = Modifier.height(6.dp))

    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      when (searchResults) {
        is UiState.Loading -> {
          CircularProgressIndicator(
            modifier = Modifier.align(Alignment.Center),
            color = MaterialTheme.colorScheme.primary,
          )
        }
        is UiState.Error -> {
          Column(
            modifier = Modifier.align(Alignment.Center).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Text(
              text = searchResults.message,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.error,
            )
          }
        }
        is UiState.Success -> {
          val tracks = searchResults.data
          if (tracks.isEmpty()) {
            Text(
              text = "No matching tracks found. Try another song or artist.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.align(Alignment.Center).padding(20.dp),
            )
          } else {
            LazyColumn(
              modifier = Modifier.fillMaxSize(),
              contentPadding = PaddingValues(vertical = 6.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              items(items = tracks, key = { it.id }) { track ->
                SearchTrackRow(
                  track = track,
                  onPlayNow = { onPlayNow(track) },
                  onAddToQueue = { onAddToQueue(track) },
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SearchTrackRow(
  track: MusicTrack,
  onPlayNow: () -> Unit,
  onAddToQueue: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant,
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      TrackArtwork(
        artworkUrl = track.artworkUrl,
        contentDescription = track.title,
        size = 52.dp,
        cornerRadius = 12.dp,
      )
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = track.title,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "${track.artist} • ${formatDuration(track.durationMs)}",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = track.sourceLabel,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.tertiary,
        )
      }
      FilledTonalIconButton(
        onClick = onAddToQueue,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("queue_track_button_${track.id}"),
      ) {
        Icon(
          imageVector = Icons.Filled.Add,
          contentDescription = "Add to queue",
        )
      }
      Spacer(modifier = Modifier.width(4.dp))
      FilledTonalIconButton(
        onClick = onPlayNow,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("play_track_button_${track.id}"),
      ) {
        Icon(
          imageVector = Icons.Filled.PlayArrow,
          contentDescription = "Play now",
          tint = MaterialTheme.colorScheme.primary,
        )
      }
    }
  }
}

@Composable
fun RoomQueuePanel(
  queue: List<QueueTrack>,
  onPlayQueueItem: (MusicTrack) -> Unit,
  onRemoveQueueItem: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (queue.isEmpty()) {
    Box(
      modifier = modifier.fillMaxSize().padding(24.dp),
      contentAlignment = Alignment.Center,
    ) {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.QueueMusic,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(40.dp),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = "Up Next queue is empty",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = "Use Search Music and tap + to queue songs for everyone in the room.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  } else {
    LazyColumn(
      modifier = modifier.fillMaxSize(),
      contentPadding = PaddingValues(vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      itemsIndexed(items = queue, key = { index, item -> "${index}_${item.trackId}" }) { index, item ->
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "${index + 1}",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.width(24.dp),
            )
            TrackArtwork(
              artworkUrl = item.artworkUrl,
              contentDescription = item.title,
              size = 48.dp,
              cornerRadius = 10.dp,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "${item.artist} • Queued by ${item.addedByName}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            IconButton(
              onClick = { onPlayQueueItem(item.toMusicTrack()) },
              modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
              Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = "Play queued track",
                tint = MaterialTheme.colorScheme.primary,
              )
            }
            IconButton(
              onClick = { onRemoveQueueItem(index) },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("remove_queue_button_$index"),
            ) {
              Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Remove from queue",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
}
