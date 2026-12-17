package io.github.wilsonnet.droidsentenceminer.ui.screens

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot

/**
 * A two-finger pinch over the reader page. The moment a second finger lands the touch is taken
 * from the WebView (it gets a cancel, so a page drag springs back) and every move until the last
 * finger lifts is the pinch's: lifting one finger never turns into a drag.
 *
 * The span is tracked here, not with `ScaleGestureDetector`: that one ignores fingers closer than
 * its minimum span (27 mm), which is most of a pinch-in, and starts counting only past its slop.
 * Touches come in the view's own coordinates, which the preview scales: they are mapped back to
 * the unscaled frame, or spreading the fingers would shrink the span as the page grows.
 */
internal class EbookPinch(private val listener: Listener) : View.OnTouchListener {
    private var isPinching = false
    private var scale = 1f
    private var startSpan = 0f

    /** What the pinch reports, on the main thread. */
    interface Listener {
        /** A second finger landed. */
        fun onPinchStart()

        /** The fingers spread to [scale] times their first span, around ([focusX], [focusY]) in view px. */
        fun onPinch(scale: Float, focusX: Float, focusY: Float)

        /** The last finger lifted at [scale]. */
        fun onPinchEnd(scale: Float)
    }

    // Never a click: taps and clicks stay the WebView's (this returns false for one finger).
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouch(view: View, event: MotionEvent): Boolean {
        val action = event.actionMasked
        if (!isPinching && action == MotionEvent.ACTION_POINTER_DOWN) begin(view = view, event = event)
        val isConsumed = isPinching
        if (isPinching) track(view = view, event = event, action = action)
        return isConsumed
    }

    private fun begin(view: View, event: MotionEvent) {
        isPinching = true
        scale = 1f
        startSpan = span(event = event, skip = NONE) * view.scaleX
        val cancel = MotionEvent.obtain(event)
        cancel.action = MotionEvent.ACTION_CANCEL
        view.onTouchEvent(cancel)
        cancel.recycle()
        listener.onPinchStart()
    }

    private fun track(view: View, event: MotionEvent, action: Int) {
        when (action) {
            MotionEvent.ACTION_MOVE -> {
                if (event.pointerCount > 1 && startSpan > 0f) {
                    scale = span(event = event, skip = NONE) * view.scaleX / startSpan
                    val focusX = view.pivotX + (focusX(event) - view.pivotX) * view.scaleX
                    val focusY = view.pivotY + (focusY(event) - view.pivotY) * view.scaleY
                    listener.onPinch(scale = scale, focusX = focusX, focusY = focusY)
                }
            }

            // A finger lands or lifts: the span jumps, so it is re-based to keep the scale.
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_POINTER_UP -> {
                val skip = if (action == MotionEvent.ACTION_POINTER_UP) event.actionIndex else NONE
                val span = span(event = event, skip = skip) * view.scaleX
                startSpan = if (span > 0f) span / scale else 0f
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isPinching = false
                listener.onPinchEnd(scale)
            }

            else -> {
                // Other actions don't move the pinch.
            }
        }
    }

    private companion object {
        const val NONE = -1

        // Twice the mean distance of the fingers (all but [skip]) from their center; 0 with one finger.
        fun span(event: MotionEvent, skip: Int): Float {
            val fingers = (0 until event.pointerCount).filter { it != skip }
            val span =
                if (fingers.size < 2) {
                    0f
                } else {
                    val centerX = fingers.sumOf { event.getX(it).toDouble() } / fingers.size
                    val centerY = fingers.sumOf { event.getY(it).toDouble() } / fingers.size
                    val total = fingers.sumOf { hypot(x = event.getX(it) - centerX, y = event.getY(it) - centerY) }
                    (total / fingers.size * 2).toFloat()
                }
            return span
        }

        fun focusX(event: MotionEvent): Float = (0 until event.pointerCount).map { event.getX(it) }.average().toFloat()

        fun focusY(event: MotionEvent): Float = (0 until event.pointerCount).map { event.getY(it) }.average().toFloat()
    }
}
