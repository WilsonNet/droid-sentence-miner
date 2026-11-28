package io.github.wilsonnet.droidsentenceminer.video.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoShelfTest {
    private val minute = 60_000L

    private fun episode(
        id: Long,
        series: String = "Timeranger",
        number: Int? = id.toInt(),
        positionMs: Long = 0,
        lastPlayedAt: Long = 0,
        isWatched: Boolean = false,
    ): VideoEntity {
        val video =
            VideoEntity(
                id = id,
                uri = "file:///$id",
                title = "$series - ${number ?: "special"}",
                seriesTitle = series,
                episode = number,
                durationMs = 24 * minute,
                positionMs = positionMs,
                lastPlayedAt = lastPlayedAt,
                addedAt = id,
                isWatched = isWatched,
            )
        return video
    }

    @Test
    fun `groups series case-insensitively and orders episodes by number`() {
        val videos =
            listOf(episode(id = 3), episode(id = 1, series = "timeranger"), episode(id = 2), episode(id = 9, number = null))
        val shelf = VideoShelf.from(videos)
        assertEquals(1, shelf.series.size)
        assertEquals(
            listOf(1L, 2L, 3L, 9L),
            shelf.series
                .single()
                .episodes
                .map { it.id },
        )
    }

    @Test
    fun `continue watching has the episode in progress, then the next after a finished one`() {
        val videos =
            listOf(
                episode(id = 1, isWatched = true, lastPlayedAt = 10),
                episode(id = 2),
                episode(id = 11, series = "Gaoranger", positionMs = 5 * minute, lastPlayedAt = 20),
                episode(id = 12, series = "Gaoranger"),
                episode(id = 21, series = "Hurricaneger"),
            )
        val shelf = VideoShelf.from(videos)
        assertEquals(listOf(11L, 2L), shelf.continueWatching.map { it.id })
        assertEquals(
            11L,
            shelf.series
                .first { it.title == "Gaoranger" }
                .upNext
                ?.id,
        )
        assertEquals(
            21L,
            shelf.series
                .first { it.title == "Hurricaneger" }
                .upNext
                ?.id,
        )
    }

    @Test
    fun `the last stretch counts as watched, the opening does not`() {
        assertTrue(VideoProgress.isFinished(positionMs = 23 * minute, durationMs = 24 * minute))
        assertTrue(VideoProgress.isFinished(positionMs = 22 * minute + 40_000, durationMs = 24 * minute))
        assertFalse(VideoProgress.isFinished(positionMs = 20 * minute, durationMs = 24 * minute))
        assertFalse(VideoProgress.isFinished(positionMs = 10_000, durationMs = 60_000))
        assertFalse(VideoProgress.isFinished(positionMs = 5 * minute, durationMs = 0))
    }

    @Test
    fun `formats durations and remaining time`() {
        assertEquals("24:07", VideoFormat.duration(24 * minute + 7_000))
        assertEquals("1:02:03", VideoFormat.duration(62 * minute + 3_000))
        assertEquals("", VideoFormat.duration(0))
        assertEquals("19 min left", VideoFormat.remaining(episode(id = 1, positionMs = 5 * minute)))
        assertEquals("350 MB", VideoFormat.size(350L * 1024 * 1024))
        assertEquals("1.5 GB", VideoFormat.size(1536L * 1024 * 1024))
    }
}
