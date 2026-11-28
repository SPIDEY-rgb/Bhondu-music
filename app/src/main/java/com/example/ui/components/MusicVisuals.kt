package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R

@Composable
fun TrackArtwork(
  artworkUrl: String,
  contentDescription: String,
  size: Dp,
  cornerRadius: Dp = 14.dp,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  Box(
    modifier =
      modifier
        .size(size)
        .clip(RoundedCornerShape(cornerRadius))
        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
  ) {
    AsyncImage(
      model =
        ImageRequest.Builder(context)
          .data(artworkUrl.takeIf { it.isNotBlank() })
          .crossfade(true)
          .build(),
      placeholder = painterResource(id = R.drawable.img_default_album_art),
      error = painterResource(id = R.drawable.img_default_album_art),
      fallback = painterResource(id = R.drawable.img_default_album_art),
      contentDescription = contentDescription,
      contentScale = ContentScale.Crop,
      modifier = Modifier.fillMaxSize(),
    )
  }
}

@Composable
fun AnimatedEqualizerBars(
  active: Boolean,
  modifier: Modifier = Modifier,
) {
  val transition = rememberInfiniteTransition(label = "eq_bars")
  val bar1 by
    transition.animateFloat(
      initialValue = 0.25f,
      targetValue = 1.0f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 420, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "bar1",
    )
  val bar2 by
    transition.animateFloat(
      initialValue = 0.85f,
      targetValue = 0.2f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 360, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "bar2",
    )
  val bar3 by
    transition.animateFloat(
      initialValue = 0.35f,
      targetValue = 0.95f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 500, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "bar3",
    )
  val bar4 by
    transition.animateFloat(
      initialValue = 0.7f,
      targetValue = 0.25f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 390, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "bar4",
    )

  val heights = if (active) listOf(bar1, bar2, bar3, bar4) else listOf(0.25f, 0.45f, 0.3f, 0.2f)
  val color =
    if (active) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant

  Row(
    modifier = modifier.height(18.dp),
    horizontalArrangement = Arrangement.spacedBy(3.dp),
    verticalAlignment = Alignment.Bottom,
  ) {
    heights.forEach { fraction ->
      Box(
        modifier =
          Modifier.width(3.dp)
            .height((18f * fraction).dp)
            .clip(RoundedCornerShape(2.dp))
            .background(color),
      )
    }
  }
}

fun formatDuration(ms: Long): String {
  val totalSeconds = (ms.coerceAtLeast(0L) / 1000L).toInt()
  val minutes = totalSeconds / 60
  val seconds = totalSeconds % 60
  return "%d:%02d".format(minutes, seconds)
}
