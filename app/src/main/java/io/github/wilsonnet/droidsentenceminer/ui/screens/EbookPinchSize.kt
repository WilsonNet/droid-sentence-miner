package io.github.wilsonnet.droidsentenceminer.ui.screens

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wilsonnet.droidsentenceminer.ebook.EbookSettings
import io.github.wilsonnet.droidsentenceminer.ebook.EbookTheme
import kotlin.math.roundToInt

private const val FADE_OUT_MS = 90L
private const val FADE_IN_MS = 220L
private const val SPRING_BACK_MS = 200L
private const val RELAYOUT_TIMEOUT_MS = 1_500L
private const val PAST_LIMIT_GIVE = 0.2f

// Not 0: Android skips drawing a view at alpha 0, the WebView then gets no frames and the relayout
// it is waiting for never reaches the screen.
private const val COVERED_ALPHA = 0.02f
private const val DECELERATE = 2f
private const val BADGE_ALPHA = 0.9f
private const val BADGE_IN_MS = 120
private const val BADGE_OUT_MS = 260
private const val BADGE_START_SCALE = 0.92f

/**
 * Pinch to change the text size. While the fingers move the page is only scaled (a view
 * transform, no relayout) around the pinch and [size] shows the size it will land on; on release
 * [onCommit] gets the new size, the scaled page fades out (nearly: see COVERED_ALPHA), and it
 * comes back at scale 1 once the
 * page says the book is laid out again ([onRelaid]). A pinch that ends on the old size springs back.
 */
@Stable
internal class PinchSize(private val view: View, private val onCommit: (Int) -> Unit) : EbookPinch.Listener {
    /** The text size the pinch lands on. */
    var size by mutableIntStateOf(EbookSettings.DEFAULT_FONT_SIZE)
        private set

    /** Whether a pinch is in progress (the badge is shown). */
    var isActive by mutableStateOf(false)
        private set

    /** The size in use before the pinch. */
    var baseSize: Int = EbookSettings.DEFAULT_FONT_SIZE

    private var isAwaitingLayout = false
    private val restore = Runnable { uncover() }

    override fun onPinchStart() {
        view.animate().cancel()
        view.removeCallbacks(restore)
        isAwaitingLayout = false
        view.alpha = 1f
        size = baseSize
        isActive = true
    }

    override fun onPinch(scale: Float, focusX: Float, focusY: Float) {
        val raw = (baseSize * scale).roundToInt()
        val target = raw.coerceIn(minimumValue = EbookSettings.MIN_FONT_SIZE, maximumValue = EbookSettings.MAX_FONT_SIZE)
        if (target != size) {
            size = target
            view.performHapticFeedback(tickFeedback())
        }
        val shown = visualScale(scale)
        view.pivotX = focusX
        view.pivotY = focusY
        view.scaleX = shown
        view.scaleY = shown
    }

    override fun onPinchEnd(scale: Float) {
        isActive = false
        if (size == baseSize) {
            view
                .animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(SPRING_BACK_MS)
                .setInterpolator(DecelerateInterpolator(DECELERATE))
                .start()
        } else {
            isAwaitingLayout = true
            view
                .animate()
                .alpha(COVERED_ALPHA)
                .setDuration(FADE_OUT_MS)
                .start()
            onCommit(size)
            view.postDelayed(restore, RELAYOUT_TIMEOUT_MS)
        }
    }

    /** The page is laid out at the new size: show it. */
    fun onRelaid() {
        if (isAwaitingLayout) {
            view.removeCallbacks(restore)
            uncover()
        }
    }

    private fun uncover() {
        isAwaitingLayout = false
        view.animate().cancel()
        view.scaleX = 1f
        view.scaleY = 1f
        view
            .animate()
            .alpha(1f)
            .setDuration(FADE_IN_MS)
            .setInterpolator(DecelerateInterpolator(DECELERATE))
            .start()
    }

    // Follows the fingers up to the size limits, then gives only a little.
    private fun visualScale(scale: Float): Float {
        val low = EbookSettings.MIN_FONT_SIZE / baseSize.toFloat()
        val high = EbookSettings.MAX_FONT_SIZE / baseSize.toFloat()
        val shown =
            when {
                scale > high -> high * (1f + (scale / high - 1f) * PAST_LIMIT_GIVE)
                scale < low -> low * (1f - (1f - scale / low) * PAST_LIMIT_GIVE)
                else -> scale
            }
        return shown
    }

    private fun tickFeedback(): Int {
        val feedback =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
            } else {
                HapticFeedbackConstants.CLOCK_TICK
            }
        return feedback
    }
}

/** The text size a pinch lands on, small and large A around it, in the page's own colors. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun PinchSizeBadge(pinch: PinchSize, theme: EbookTheme, modifier: Modifier = Modifier) {
    val ink = Color(theme.background)
    AnimatedVisibility(
        visible = pinch.isActive,
        enter = fadeIn(tween(BADGE_IN_MS)) + scaleIn(tween(BADGE_IN_MS), initialScale = BADGE_START_SCALE),
        exit = fadeOut(tween(BADGE_OUT_MS)),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier =
            Modifier
                .background(color = Color(theme.foreground).copy(alpha = BADGE_ALPHA), shape = RoundedCornerShape(percent = 50))
                .padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            Text(text = "A", color = ink.copy(alpha = 0.7f), style = TextStyle(fontSize = 13.sp))
            Text(
                text = "${pinch.size}",
                color = ink,
                style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
            )
            Text(text = "A", color = ink.copy(alpha = 0.7f), style = TextStyle(fontSize = 22.sp))
        }
    }
}
