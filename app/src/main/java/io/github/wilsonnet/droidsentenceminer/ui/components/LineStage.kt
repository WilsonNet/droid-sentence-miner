package io.github.wilsonnet.droidsentenceminer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val STAGE_FRACTION = 0.27f
private const val STAGE_MIN_DP = 210
private const val STAGE_MAX_DP = 320
private const val LINES_FRACTION = 0.45f
private const val LINE_MAX_SP = 30
private const val LINE_MIN_SP = 20
private const val LINE_WIDTH_DIVISOR = 17f
private const val LINE_HEIGHT_FACTOR = 1.45f

/** The parts of a remote: its current line, its list and its controls. */
internal interface StageParts {
    /** The line being said, with the bar above it. */
    @Composable
    fun Line(modifier: Modifier)

    /** Every line, or another panel. */
    @Composable
    fun Lines(modifier: Modifier)

    /** Seek bar and buttons. */
    @Composable
    fun Controls(modifier: Modifier)
}

/**
 * Laid out like the video player, for a video on another screen. Upright: the current line where the
 * picture would be, the lines, the controls under the thumb. Sideways: the lines at the side.
 */
@Composable
internal fun LineStageLayout(parts: StageParts, modifier: Modifier = Modifier) {
    val insets = WindowInsets.safeDrawing
    val stage = Modifier.background(MaterialTheme.colorScheme.surfaceContainer)
    BoxWithConstraints(modifier.fillMaxSize()) {
        if (maxWidth > maxHeight) {
            Row {
                val start = insets.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start)
                val end = insets.only(WindowInsetsSides.Vertical + WindowInsetsSides.End)
                Column(stage.weight(1f - LINES_FRACTION).fillMaxHeight().windowInsetsPadding(start)) {
                    parts.Line(Modifier.weight(1f))
                    parts.Controls(Modifier.fillMaxWidth())
                }
                parts.Lines(Modifier.weight(LINES_FRACTION).fillMaxHeight().windowInsetsPadding(end))
            }
        } else {
            val height = (maxHeight * STAGE_FRACTION).coerceIn(minimumValue = STAGE_MIN_DP.dp, maximumValue = STAGE_MAX_DP.dp)
            val sides = insets.only(WindowInsetsSides.Horizontal)
            Column {
                val top = insets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
                val bottom = insets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                parts.Line(stage.fillMaxWidth().height(height).windowInsetsPadding(top))
                parts.Lines(Modifier.fillMaxWidth().weight(1f).windowInsetsPadding(sides))
                parts.Controls(stage.fillMaxWidth().windowInsetsPadding(bottom))
            }
        }
    }
}

/**
 * The line being said, large, its words tappable; [hint] while there is none ([text] is null). It is
 * above the list so the definition has the screen under it.
 */
@Composable
internal fun StageLine(
    text: String?,
    highlight: IntRange?,
    hint: String,
    onPick: (IntRange, Rect) -> Unit,
    onMiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val miss by rememberUpdatedState(onMiss)
    val dismiss = Modifier.pointerInput(Unit) { detectTapGestures { miss() } }
    BoxWithConstraints(contentAlignment = Alignment.Center, modifier = modifier.then(dismiss)) {
        val sizeSp = (maxWidth.value / LINE_WIDTH_DIVISOR).toInt().coerceIn(minimumValue = LINE_MIN_SP, maximumValue = LINE_MAX_SP)
        val scroll = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp)
        var bounds by remember { mutableStateOf(Rect.Zero) }
        if (text == null) {
            Text(
                text = hint,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = scroll,
            )
        } else {
            val style =
                MaterialTheme.typography.headlineSmall.copy(
                    fontSize = sizeSp.sp,
                    lineHeight = (sizeSp * LINE_HEIGHT_FACTOR).sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            TappableLine(
                text = text,
                highlight = highlight,
                style = style,
                onPick = { range, word ->
                    // The definition opens under the whole line, not over its next row.
                    onPick(range, Rect(left = word.left, top = bounds.top, right = word.right, bottom = bounds.bottom))
                },
                onMiss = onMiss,
                modifier = scroll.onGloballyPositioned { bounds = it.boundsInWindow() },
            )
        }
    }
}
