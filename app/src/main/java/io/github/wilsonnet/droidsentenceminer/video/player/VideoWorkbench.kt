package io.github.wilsonnet.droidsentenceminer.video.player

import android.content.Context
import io.github.wilsonnet.droidsentenceminer.AppContainer
import io.github.wilsonnet.droidsentenceminer.video.media.SpeechDetector
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleCue
import io.github.wilsonnet.droidsentenceminer.video.sync.ActivitySignal
import io.github.wilsonnet.droidsentenceminer.video.sync.SubtitleUpload
import io.github.wilsonnet.droidsentenceminer.video.sync.SubtitleWorkbench
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** The Sync panel's hands on this device's own video player. */
class VideoWorkbench(private val context: Context, private val session: VideoSession) : SubtitleWorkbench {
    // Kept for the next sync.
    private var speech: ActivitySignal? = null

    override val title: String get() = session.source.title
    override val timeline: StateFlow<SubtitleTimeline> get() = session.timeline
    override val lastStartedCue: StateFlow<Int> get() = session.lastStartedCue
    override val offsetMs: StateFlow<Long> get() = session.offsetMs
    override val stepMs: Long get() = session.prefs.settings.value.syncStepMs

    override fun shiftAll(deltaMs: Long) {
        session.shiftAll(deltaMs)
    }

    override fun alignCueToNow(index: Int, fromIndexOnly: Boolean) {
        session.alignCueToNow(index, fromIndexOnly)
    }

    override fun applySynced(cues: List<SubtitleCue>) {
        session.applySynced(cues)
    }

    override fun use(file: SubtitleUpload) {
        session.setSubtitles(file.cues)
        val videoId = session.source.videoId
        if (videoId >= 0) {
            val container = AppContainer.from(context)
            container.appScope.launch {
                container.videoRepo.setSubtitle(id = videoId, name = file.name, bytes = file.bytes, source = file.source)
            }
        }
    }

    override suspend fun detectSpeech(onProgress: (Float) -> Unit): ActivitySignal {
        val found =
            speech ?: SpeechDetector().detect(
                context = context,
                uri = session.source.uri,
                onProgress = onProgress,
                durationMs = session.player.state.value.durationMs,
            )
        speech = found
        return found
    }
}
