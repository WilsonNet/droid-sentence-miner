package io.github.wilsonnet.droidsentenceminer.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wilsonnet.droidsentenceminer.AppContainer
import io.github.wilsonnet.droidsentenceminer.ui.components.WordLookupPopup
import io.github.wilsonnet.droidsentenceminer.video.player.VideoCardMiner
import io.github.wilsonnet.droidsentenceminer.video.player.VideoSession
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleCue
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleText
import kotlinx.coroutines.launch

/** Spacing between the subtitle and the controls / screen edge. */
internal object VideoControlsMetrics {
    /** Room the bottom control bar takes when visible. */
    const val BOTTOM_BAR_DP = 112

    /** Subtitle distance from the bottom edge with the controls hidden. */
    const val SUBTITLE_MARGIN_DP = 28
}

private const val SUBTITLE_MAX_WIDTH_FRACTION = 0.92f
private const val OUTLINE_PX = 7f
private const val HIGHLIGHT_ALPHA = 0.55f

// A word picked in a subtitle line: the frozen line, the character range and its window bounds.
private class SubtitlePick(val cue: SubtitleCue, val range: IntRange, val anchor: Rect, val wasPlaying: Boolean)

/**
 * The study subtitle drawn by the app (not mpv), so every character can be tapped: a tap looks
 * the word up in a popup (pausing playback), the popup's + Anki mines a card with the line as
 * sentence, its audio cut from the file and the paused frame.
 */
@Suppress("FunctionName") // Composables are PascalCase.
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
    val shown = pick?.cue ?: liveCue
    val bottom by animateDpAsState(bottomInsetDp.dp, label = "subtitleInset")
    BoxWithConstraints(modifier) {
        if (shown != null) {
            SubtitleLine(
                cue = shown,
                highlight = pick?.range,
                sizeSp = settings.subtitleSizeSp,
                onPick = { range, anchor ->
                    val wasPlaying = !session.player.state.value.isPaused
                    if (settings.isPauseOnLookup) session.player.setPaused(isPaused = true)
                    pick = SubtitlePick(shown, range, anchor, wasPlaying = pick?.wasPlaying ?: wasPlaying)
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
            if (picked.wasPlaying && settings.isPauseOnLookup) session.player.setPaused(isPaused = false)
        }
    }
}

// The lookup popup for a picked word, with the frame grabbed once and the card wired to the clip.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun SubtitleLookup(session: VideoSession, pick: SubtitlePick, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    val cardMiner = remember { VideoCardMiner(context, container.miner) }
    var frame by remember(pick.cue) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(pick.cue) { frame = session.grabFrame() }
    val word = pick.cue.text.substring(pick.range.first, pick.range.last + 1)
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
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun SubtitleLine(
    cue: SubtitleCue,
    highlight: IntRange?,
    sizeSp: Int,
    onPick: (IntRange, Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    val scope = rememberCoroutineScope()
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val highlightColor = MaterialTheme.colorScheme.primary.copy(alpha = HIGHLIGHT_ALPHA)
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
        Text(
            text = text,
            style = base.copy(color = Color.White, shadow = Shadow(color = Color.Black, blurRadius = SHADOW_BLUR)),
            onTextLayout = { layout = it },
            modifier =
            Modifier
                .onGloballyPositioned { origin = it.positionInWindow() }
                .pointerInput(cue) {
                    detectTapGestures { at ->
                        val l = layout ?: return@detectTapGestures
                        val index = charIndexAt(l, at, cue.text.length)
                        if (index >= 0) {
                            scope.launch {
                                val range = container.lookup.wordAt(cue.text, index)
                                if (!range.isEmpty()) {
                                    val bounds = l.getPathForRange(range.first, range.last + 1).getBounds().translate(origin)
                                    onPick(range, bounds)
                                }
                            }
                        }
                    }
                },
        )
    }
}

private const val LINE_HEIGHT_FACTOR = 1.3f
private const val SHADOW_BLUR = 6f

private fun charIndexAt(layout: TextLayoutResult, at: Offset, length: Int): Int {
    val offset = layout.getOffsetForPosition(at)
    val index = if (offset > 0 && layout.getBoundingBox(offset - 1).contains(at)) offset - 1 else offset
    return if (length == 0) -1 else index.coerceIn(minimumValue = 0, maximumValue = length - 1)
}

private fun highlighted(text: String, range: IntRange?, color: Color): AnnotatedString {
    val annotated =
        buildAnnotatedString {
            append(text)
            if (range != null && range.first >= 0 && range.last < text.length) {
                addStyle(SpanStyle(background = color), start = range.first, end = range.last + 1)
            }
        }
    return annotated
}
