package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.MusicRoom
import com.example.player.AudioSyncStatus
import com.example.ui.theme.VelvetElevated
import com.example.ui.theme.VelvetSurface

@Composable
fun RoomPlayerCard(
  room: MusicRoom,
  syncStatus: AudioSyncStatus,
  onTogglePlayPause: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onRestartOrPrev: () -> Unit,
  onSkipNext: () -> Unit,
  onOpenSearch: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val totalDuration =
    when {
      syncStatus.durationMs > 0L -> syncStatus.durationMs
      room.currentTrackDurationMs > 0L -> room.currentTrackDurationMs
      else -> 1L
    }

  var isDragging by remember(room.currentTrackId) { mutableStateOf(false) }
  var dragFraction by remember(room.currentTrackId) { mutableFloatStateOf(0f) }

  val liveFraction =
    if (room.hasActiveTrack && totalDuration > 0L) {
      (syncStatus.positionMs.toFloat() / totalDuration.toFloat()).coerceIn(0f, 1f)
    } else {
      0f
    }

  val displayedFraction = if (isDragging) dragFraction else liveFraction
  val displayedPosMs =
    if (isDragging) (dragFraction * totalDuration).toLong() else syncStatus.positionMs

  Surface(
    shape = RoundedCornerShape(24.dp),
    modifier = modifier.fillMaxWidth(),
  ) {
    Box(
      modifier =
        Modifier.background(
            Brush.verticalGradient(
              colors = listOf(VelvetElevated, VelvetSurface),
            ),
          )
          .padding(16.dp),
    ) {
      if (!room.hasActiveTrack) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(
            text = "No song playing yet",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = "Search any track to start real-time synced playback for everyone in this room.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(12.dp))
          Button(
            onClick = onOpenSearch,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.height(48.dp).testTag("empty_player_search_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Search,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Search Music")
          }
        }
      } else {
        Column(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            TrackArtwork(
              artworkUrl = room.currentTrackArtworkUrl,
              contentDescription = room.currentTrackTitle,
              size = 68.dp,
              cornerRadius = 16.dp,
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Surface(
                  color = MaterialTheme.colorScheme.tertiaryContainer,
                  shape = RoundedCornerShape(50),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Sync,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.tertiary,
                      modifier = Modifier.size(12.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                      text =
                        when {
                          syncStatus.isBuffering -> "Syncing…"
                          room.activePlaybackPlaying -> "In Sync • ${room.updatedByName}"
                          else -> "Paused • ${room.updatedByName}"
                        },
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.tertiary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }

              Spacer(modifier = Modifier.height(6.dp))

              Text(
                text = room.currentTrackTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )

              Text(
                text = room.currentTrackArtist,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Spacer(modifier = Modifier.width(8.dp))
            AnimatedEqualizerBars(active = room.activePlaybackPlaying && !syncStatus.isBuffering)
          }

          if (syncStatus.playerError != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = syncStatus.playerError,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.error,
            )
          }

          Spacer(modifier = Modifier.height(8.dp))

          Slider(
            value = displayedFraction,
            onValueChange = { value ->
              isDragging = true
              dragFraction = value
            },
            onValueChangeFinished = {
              val targetMs = (dragFraction * totalDuration).toLong()
              isDragging = false
              onSeekTo(targetMs)
            },
            colors =
              SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
              ),
            modifier = Modifier.fillMaxWidth().testTag("playback_seek_slider"),
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = formatDuration(displayedPosMs),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = formatDuration(totalDuration),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          Spacer(modifier = Modifier.height(4.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(
              onClick = onRestartOrPrev,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("prev_track_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.SkipPrevious,
                contentDescription = "Restart song",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(30.dp),
              )
            }

            Box(
              modifier =
                Modifier.size(56.dp)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.primary),
              contentAlignment = Alignment.Center,
            ) {
              IconButton(
                onClick = onTogglePlayPause,
                modifier = Modifier.size(56.dp).testTag("play_pause_button"),
              ) {
                if (syncStatus.isBuffering && room.activePlaybackPlaying) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.5.dp,
                  )
                } else {
                  Icon(
                    imageVector =
                      if (room.activePlaybackPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (room.activePlaybackPlaying) "Pause" else "Play",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(32.dp),
                  )
                }
              }
            }

            IconButton(
              onClick = onSkipNext,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("next_track_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.SkipNext,
                contentDescription = "Next song",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(30.dp),
              )
            }

            IconButton(
              onClick = onOpenSearch,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("quick_search_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = "Search music",
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(26.dp),
              )
            }
          }
        }
      }
    }
  }
}
