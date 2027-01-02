package io.github.wilsonnet.droidsentenceminer.remote.player

import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleCue
import io.github.wilsonnet.droidsentenceminer.video.sync.ActivitySignal
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@Suppress("InjectDispatcher") // Runs everything at once, on the test's thread.
class PlayerSubtitlesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val shown = mutableListOf<Pair<String, List<String>>>()
    private var nowMs = 0L
    private val video =
        object : PlayerSubtitles.VideoOnComputer {
            override val positionMs: Long get() = nowMs

            override fun show(name: String, cues: List<SubtitleCue>) {
                shown += name to cues.map { it.text }
            }

            override suspend fun speech(onProgress: (Float) -> Unit): ActivitySignal? = null
        }

    @Test
    fun `a file that arrives before its video opens is kept for it`() {
        val subtitles = subtitles()
        subtitles.receive(file(video = "a.mkv", text = "猫", isPicked = false))
        subtitles.timeline.value.isEmpty shouldBe true
        subtitles.open("a.mkv")
        shown.last() shouldBe ("a.mkv" to listOf("猫"))
    }

    @Test
    fun `a file found next to the video does not replace timed lines`() {
        val subtitles = subtitles()
        subtitles.open("a.mkv")
        subtitles.receive(file(video = "a.mkv", text = "猫", isPicked = false))
        subtitles.shiftAll(500)
        subtitles.receive(file(video = "a.mkv", text = "犬", isPicked = false))
        shown.last().second shouldBe listOf("猫")
        subtitles.receive(file(video = "a.mkv", text = "犬", isPicked = true))
        shown.last().second shouldBe listOf("犬")
    }

    @Test
    fun `an episode opened again has its synced lines`() {
        val subtitles = subtitles()
        subtitles.open("a.mkv")
        subtitles.receive(file(video = "a.mkv", text = "猫", isPicked = false))
        nowMs = 4000
        subtitles.alignCueToNow(index = 0, fromIndexOnly = false)
        subtitles.offsetMs.value shouldBe 3000
        subtitles.open("b.mkv")
        subtitles.timeline.value.isEmpty shouldBe true
        subtitles.open("a.mkv")
        val cues = subtitles.timeline.value.cues
        cues.single().startMs shouldBe 4000
        subtitles.lastStartedCue.value shouldBe 0
    }

    private fun subtitles(): PlayerSubtitles {
        val now = Dispatchers.Unconfined
        return PlayerSubtitles(shelf = SubtitleShelf(folder.root), scope = CoroutineScope(now), video = video, io = now)
    }

    private fun file(video: String, text: String, isPicked: Boolean): PlayerSubtitleFile {
        val srt = listOf("1", "00:00:01,000 --> 00:00:02,000", text, "").joinToString(System.lineSeparator())
        return PlayerSubtitleFile(video = video, name = "a.srt", bytes = srt.toByteArray(), isPicked = isPicked)
    }
}
