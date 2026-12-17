package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect

// Android honors at most 200 dp of exclusion per screen edge.
private const val EXCLUDED_HEIGHT_DP = 200f
private const val EXCLUDED_WIDTH_DP = 32f

/**
 * Keeps the middle of both screen edges for page drags: a tategaki page turns with a swipe to the
 * right, which starts near the left edge, where gesture navigation would read it as Back. The
 * rest of each edge still goes back. [density] is px per dp.
 */
internal fun Modifier.pageTurnEdges(density: Float): Modifier {
    val height = EXCLUDED_HEIGHT_DP * density
    val width = EXCLUDED_WIDTH_DP * density
    val left =
        systemGestureExclusion { coordinates ->
            val top = (coordinates.size.height - height) / 2f
            Rect(left = 0f, top = top, right = width, bottom = top + height)
        }
    return left.systemGestureExclusion { coordinates ->
        val top = (coordinates.size.height - height) / 2f
        val right = coordinates.size.width.toFloat()
        Rect(left = right - width, top = top, right = right, bottom = top + height)
    }
}
