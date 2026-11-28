package com.example

import com.example.data.model.MusicRoom
import com.example.ui.components.formatDuration
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Date

class ExampleUnitTest {
  @Test
  fun `expectedPositionMs advances accurately when playing`() {
    val anchorMillis = 1_700_000_000_000L
    val room =
      MusicRoom(
        roomCode = "BHN42X",
        currentTrackId = "track_1",
        currentTrackStreamUrl = "https://example.com/audio.mp3",
        currentTrackDurationMs = 180_000L,
        playbackStatus = "playing",
        positionAtAnchorMs = 15_000L,
        playbackAnchorServerTime = Timestamp(Date(anchorMillis)),
      )

    val expected = room.expectedPositionMs(nowMillis = anchorMillis + 10_000L)
    assertEquals(25_000L, expected)
  }

  @Test
  fun `expectedPositionMs stays fixed when paused`() {
    val anchorMillis = 1_700_000_000_000L
    val room =
      MusicRoom(
        roomCode = "BHN42X",
        currentTrackId = "track_1",
        currentTrackStreamUrl = "https://example.com/audio.mp3",
        currentTrackDurationMs = 180_000L,
        playbackStatus = "paused",
        positionAtAnchorMs = 42_000L,
        playbackAnchorServerTime = Timestamp(Date(anchorMillis)),
      )

    val expected = room.expectedPositionMs(nowMillis = anchorMillis + 30_000L)
    assertEquals(42_000L, expected)
  }

  @Test
  fun `formatDuration formats minutes and seconds cleanly`() {
    assertEquals("0:00", formatDuration(0L))
    assertEquals("3:05", formatDuration(185_000L))
  }
}
