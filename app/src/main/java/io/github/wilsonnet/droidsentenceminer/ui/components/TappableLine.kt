package io.github.wilsonnet.droidsentenceminer.ui.components

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import io.github.wilsonnet.droidsentenceminer.AppContainer
import kotlinx.coroutines.launch

private const val HIGHLIGHT_ALPHA = 0.55f

/**
 * A subtitle line whose words can be tapped: [onPick] gets the word's character range and its
 * bounds in the window, to place the lookup popup. A tap that hits no word calls [onMiss].
 */
@Composable
internal fun TappableLine(
    text: String,
    highlight: IntRange?,
    style: TextStyle,
    onPick: (IntRange, Rect) -> Unit,
    modifier: Modifier = Modifier,
    onMiss: () -> Unit = {},
) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    val scope = rememberCoroutineScope()
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val pick by rememberUpdatedState(onPick)
    val miss by rememberUpdatedState(onMiss)
    val mark = lineHighlight()
    Text(
        text = remember(text, highlight, mark) { highlighted(text = text, range = highlight, color = mark) },
        style = style,
        onTextLayout = { layout = it },
        modifier =
        modifier
            .onGloballyPositioned { origin = it.positionInWindow() }
            .pointerInput(text) {
                detectTapGestures { at ->
                    val result = layout
                    val index = if (result == null) -1 else charIndexAt(layout = result, at = at, length = text.length)
                    if (result != null && index >= 0) {
                        scope.launch {
                            val range = container.lookup.wordAt(text, index)
                            if (range.isEmpty()) miss() else pick(range, wordBounds(result, range).translate(origin))
                        }
                    }
                }
            },
    )
}

/** The colour behind the word being looked up. */
@Composable
@ReadOnlyComposable
internal fun lineHighlight(): Color = MaterialTheme.colorScheme.primary.copy(alpha = HIGHLIGHT_ALPHA)

/** [text] with [range] marked in [color]. */
internal fun highlighted(text: String, range: IntRange?, color: Color): AnnotatedString {
    val annotated =
        buildAnnotatedString {
            append(text)
            if (range != null && range.first >= 0 && range.last < text.length) {
                addStyle(SpanStyle(background = color), start = range.first, end = range.last + 1)
            }
        }
    return annotated
}

private fun wordBounds(layout: TextLayoutResult, range: IntRange): Rect =
    layout.getPathForRange(start = range.first, end = range.last + 1).getBounds()

private fun charIndexAt(layout: TextLayoutResult, at: Offset, length: Int): Int {
    val offset = layout.getOffsetForPosition(at)
    val index = if (offset > 0 && layout.getBoundingBox(offset - 1).contains(at)) offset - 1 else offset
    return if (length == 0) -1 else index.coerceIn(minimumValue = 0, maximumValue = length - 1)
}
