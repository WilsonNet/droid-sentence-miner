package io.github.wilsonnet.droidsentenceminer.video.player

import android.annotation.SuppressLint
import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.util.Log
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import io.github.wilsonnet.droidsentenceminer.ui.screens.VideoPlayerScreen
import io.github.wilsonnet.droidsentenceminer.ui.theme.DsmTheme
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleFiles
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleParser
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Full-screen video player (mpv) with subs2srs mining. Opened from the video library (extras) or
 * by any app's "Open with" on a video file (VIEW intent). Handles rotation itself (manifest
 * `configChanges`), so mpv and its surface survive it without a reload.
 */
@Suppress("TooManyFunctions") // Activity lifecycle overrides (PiP, focus, intents) count toward the limit.
class VideoPlayerActivity : ComponentActivity() {
    private var session: VideoSession? = null
    private val pipMode = MutableStateFlow(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()
        val source = sourceFrom(intent)
        if (source == null) {
            finish()
            return
        }
        val opened =
            VideoSession(context = this, source = source, prefs = VideoPlayerPrefs(this), scope = lifecycleScope)
        session = opened
        current = opened
        opened.onTimelineEdited = { cues -> VideoProgress.saveSubtitles(this, opened, cues) }
        opened.open(intent.getLongExtra(EXTRA_START_MS, VideoProgress.positionOf(this, source.uri.toString())))
        intent.getStringExtra(EXTRA_SUBTITLE_PATH)?.let { loadSubtitles(opened, File(it)) }
        setContent {
            DsmTheme(darkTheme = true) {
                VideoPlayerScreen(session = opened, isInPipFlow = pipMode, onClose = { finish() })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // singleTask: a second "Open with" replaces the current file.
        setIntent(intent)
        recreate()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val state = session?.run { player.state.value } ?: return
        if (!state.isPaused && state.videoWidth > 0) {
            val aspect = Rational(state.videoWidth, state.videoHeight.coerceAtLeast(1))
            runCatching { enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(aspect).build()) }
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pipMode.value = isInPictureInPictureMode
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    override fun onPause() {
        super.onPause()
        session?.let { VideoProgress.save(this, it) }
    }

    override fun onStop() {
        super.onStop()
        // Leaving the app (not PiP): stop the sound.
        if (!pipMode.value) session?.run { player.setPaused(isPaused = true) }
    }

    override fun onDestroy() {
        session?.let { closing ->
            if (current === closing) current = null
            closing.release()
        }
        session = null
        super.onDestroy()
    }

    private fun hideSystemBars() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun parseFile(file: File) =
        SubtitleParser.parse(content = SubtitleFiles.decode(file.readBytes()), fileName = file.name)

    private fun loadSubtitles(session: VideoSession, file: File, io: CoroutineDispatcher = Dispatchers.IO) {
        lifecycleScope.launch {
            val track =
                withContext(io) {
                    val parsed = runCatching { parseFile(file) }
                    parsed.onFailure { Log.w(TAG, "subtitles $file", it) }.getOrNull()
                }
            if (track != null) session.setSubtitles(track.cues)
        }
    }

    private fun sourceFrom(intent: Intent): VideoSource? {
        val uri = intent.data ?: return null
        val title = intent.getStringExtra(EXTRA_TITLE) ?: displayName(uri) ?: uri.lastPathSegment ?: "Video"
        return VideoSource(
            uri = uri,
            title = title,
            videoId = intent.getLongExtra(EXTRA_VIDEO_ID, -1),
            subtitleName = intent.getStringExtra(EXTRA_SUBTITLE_PATH)?.let { File(it).name },
        )
    }

    private fun displayName(uri: Uri): String? {
        if (uri.scheme != "content") return null
        val name =
            runCatching {
                contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
            }.getOrNull()
        return name?.substringBeforeLast('.')
    }

    /** Intent extras and the open session (debug API). */
    companion object {
        private const val TAG = "DSM-Video"

        /** Library row id (Long). */
        const val EXTRA_VIDEO_ID = "video_id"

        /** Title for the top bar. */
        const val EXTRA_TITLE = "title"

        /** Absolute path of the study subtitle file. */
        const val EXTRA_SUBTITLE_PATH = "subtitle_path"

        /** Resume position in ms. */
        const val EXTRA_START_MS = "start_ms"

        /** The session on screen, for the debug API. */
        @SuppressLint("StaticFieldLeak") // Set in onCreate and cleared in onDestroy, so it never outlives the activity.
        @Volatile
        var current: VideoSession? = null
            private set

        /** Opens the player on [uri]. */
        fun start(
            context: Context,
            uri: Uri,
            title: String,
            videoId: Long = -1,
            subtitlePath: String? = null,
            startMs: Long = 0,
        ) {
            val intent =
                Intent(context, VideoPlayerActivity::class.java)
                    .setData(uri)
                    .putExtra(EXTRA_TITLE, title)
                    .putExtra(EXTRA_VIDEO_ID, videoId)
                    .putExtra(EXTRA_SUBTITLE_PATH, subtitlePath)
                    .putExtra(EXTRA_START_MS, startMs)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }
}
