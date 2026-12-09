package io.github.wilsonnet.droidsentenceminer.ui.popup

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.dict.TermLookup
import io.github.wilsonnet.droidsentenceminer.lang.Languages
import kotlinx.coroutines.launch

/**
 * The shared sentence: a tap on any word character finds the word there ([TermLookup.wordAt]) and
 * reports its range through [onPick] (punctuation and spaces report nothing); [highlight] marks the
 * word being looked up.
 */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
fun TappableSentence(
    text: String,
    highlight: IntRange?,
    lookup: TermLookup,
    onPick: (IntRange) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val colors = MaterialTheme.colorScheme
    val style = SpanStyle(background = colors.primary.copy(alpha = HIGHLIGHT_ALPHA), color = colors.onSurface)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(HINT_GAP.dp)) {
        Text(
            text = highlighted(text = text, range = highlight, style = style),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurface,
            onTextLayout = { layout = it },
            modifier =
            Modifier
                .fillMaxWidth()
                .pointerInput(text) {
                    detectTapGestures { at ->
                        val index = charIndexAt(layout = layout, at = at, length = text.length)
                        if (index >= 0 && Languages.current.isLookupable(text[index])) {
                            scope.launch {
                                val range = lookup.wordAt(text, index)
                                if (!range.isEmpty()) onPick(range)
                            }
                        }
                    }
                },
        )
        Text(
            text = "Tap any word to look it up",
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant,
        )
    }
}

/** Where [word] first appears in [text], or null. */
internal fun rangeIn(text: String, word: String): IntRange? {
    val start = text.indexOf(word)
    return if (start < 0) null else start until start + word.length
}

// The character under the finger, or -1 before the text is laid out.
private fun charIndexAt(layout: TextLayoutResult?, at: Offset, length: Int): Int {
    if (layout == null || length == 0) return -1
    val offset = layout.getOffsetForPosition(at)
    val index = if (offset > 0 && layout.getBoundingBox(offset - 1).contains(at)) offset - 1 else offset
    return index.coerceIn(minimumValue = 0, maximumValue = length - 1)
}

private fun highlighted(text: String, range: IntRange?, style: SpanStyle): AnnotatedString {
    val annotated =
        buildAnnotatedString {
            append(text)
            if (range != null && range.first >= 0 && range.last < text.length) {
                addStyle(style = style, start = range.first, end = range.last + 1)
            }
        }
    return annotated
}

private const val HIGHLIGHT_ALPHA = 0.3f
private const val HINT_GAP = 4
