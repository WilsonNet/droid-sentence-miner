package io.github.wilsonnet.droidsentenceminer.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wilsonnet.droidsentenceminer.AppContainer
import io.github.wilsonnet.droidsentenceminer.ui.components.TappableLine
import io.github.wilsonnet.droidsentenceminer.ui.components.WordLookupPopup
import io.github.wilsonnet.droidsentenceminer.ui.components.highlighted
import io.github.wilsonnet.droidsentenceminer.ui.components.lineHighlight
import io.github.wilsonnet.droidsentenceminer.video.player.VideoCardMiner
import io.github.wilsonnet.droidsentenceminer.video.player.VideoSession
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleCue
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleText

private const val SUBTITLE_WIDTH_DIVISOR = 15f
private const val SUBTITLE_MAX_WIDTH_FRACTION = 0.92f
private const val OUTLINE_PX = 7f

// A word picked in a subtitle line: the frozen line, the character range and its window bounds.
@Suppress("UseDataClass") // Each tap is a new pick state; value equality would skip recompositions.
private class SubtitlePick(val cue: SubtitleCue, val range: IntRange, val anchor: Rect, val isResumeOnClose: Boolean)

/**
 * The study subtitle drawn by the app (not mpv), so every character can be tapped: a tap looks
 * the word up in a popup (pausing playback), the popup's + Anki mines a card with the line as
 * sentence, its audio cut from the file and the paused frame.
 */
@Composable
fun VideoSubtitleOverlay(session: VideoSession, bottomInsetDp: Int, modifier: Modifier = Modifier) {
    val state by session.player.state.collectAsState()
    val timeline by session.timeline.collectAsState()
    val settings by session.prefs.settings.collectAsState()
    var pick by remember { mutableStateOf<SubtitlePick?>(null) }
    val activeIndex by session.activeCue.collectAsState()
    val liveCue =
        timeline.cues.getOrNull(activeIndex)
            ?: state.embeddedSubText.takeIf { timeline.isEmpty && it.isNotBlank() }?.let {
                SubtitleCue(startMs = state.embeddedSubStartMs, endMs = state.embeddedSubEndMs, text = it)
            }
    // Hidden subtitles stay hidden while stepping lines; an open lookup keeps its frozen line.
    val shown = pick?.cue ?: liveCue?.takeIf { settings.areSubtitlesShown }
    val bottom by animateDpAsState(bottomInsetDp.dp, label = "subtitleInset")
    BoxWithConstraints(modifier) {
        if (shown != null) {
            SubtitleLine(
                cue = shown,
                highlight = pick?.range,
                // At most 1/15 of the stage width: 26 sp filled a phone held upright two lines deep.
                sizeSp = minOf(a = settings.subtitleSizeSp, b = (maxWidth.value / SUBTITLE_WIDTH_DIVISOR).toInt()),
                onPick = { range, anchor ->
                    val isPlaying = !session.player.state.value.isPaused
                    if (settings.isPauseOnLookup) session.player.setPaused(isPaused = true)
                    pick =
                        SubtitlePick(
                            cue = shown,
                            range = range,
                            anchor = anchor,
                            isResumeOnClose = pick?.isResumeOnClose ?: isPlaying,
                        )
                },
                modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = bottom)
                    .widthIn(max = maxWidth * SUBTITLE_MAX_WIDTH_FRACTION),
            )
        }
    }
    pick?.let { picked ->
        SubtitleLookup(session, picked) {
            pick = null
            if (picked.isResumeOnClose && settings.isPauseOnLookup) session.player.setPaused(isPaused = false)
        }
    }
}

// The lookup popup for a picked word, with the frame grabbed once and the card wired to the clip.
@Composable
private fun SubtitleLookup(session: VideoSession, pick: SubtitlePick, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    val cardMiner = remember { VideoCardMiner(context, container.miner) }
    var frame by remember(pick.cue) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(pick.cue) { frame = session.grabFrame() }
    val word = pick.cue.text.substring(startIndex = pick.range.first, endIndex = pick.range.last + 1)
    val sentence = remember(pick.cue) { SubtitleText.forCard(pick.cue.text) }
    WordLookupPopup(
        word = word,
        sentence = sentence,
        image = frame,
        anchor = pick.anchor,
        onDismiss = onDismiss,
        onMine = { details, edits ->
            val request =
                VideoCardMiner.Request(word = word, sentence = sentence, frame = frame, clip = {
                    session.clipFor(pick.cue)
                })
            cardMiner.mine(request, details, edits)
        },
        loadAudio = { session.clipFor(pick.cue) },
    )
}

// One subtitle line: outlined text (stroke under fill), tap → the word under the finger.
@Composable
private fun SubtitleLine(
    cue: SubtitleCue,
    highlight: IntRange?,
    sizeSp: Int,
    onPick: (IntRange, Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val highlightColor = lineHighlight()
    val text = remember(cue.text, highlight, highlightColor) { highlighted(cue.text, highlight, highlightColor) }
    val base =
        TextStyle(
            fontSize = sizeSp.sp,
            lineHeight = (sizeSp * LINE_HEIGHT_FACTOR).sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
    Box(modifier) {
        Text(
            text = text,
            style = base.copy(color = Color.Black, drawStyle = Stroke(width = OUTLINE_PX, join = StrokeJoin.Round)),
        )
        TappableLine(
            text = cue.text,
            highlight = highlight,
            style = base.copy(color = Color.White, shadow = Shadow(color = Color.Black, blurRadius = SHADOW_BLUR)),
            onPick = onPick,
        )
    }
}

private const val LINE_HEIGHT_FACTOR = 1.3f
private const val SHADOW_BLUR = 6f
