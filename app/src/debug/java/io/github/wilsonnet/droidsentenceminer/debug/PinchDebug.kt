package io.github.wilsonnet.droidsentenceminer.debug

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import io.github.wilsonnet.droidsentenceminer.ui.screens.EbookPage
import org.json.JSONObject
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * `/ebook?pinch=<scale>&hold=<ms>&x=&y=&span=`: a two-finger pinch dispatched into the open
 * reader's window (adb `input` has no multitouch, `sendevent` is denied by SELinux and
 * `Instrumentation` needs INJECT_EVENTS), so the reader's pinch runs from the root view down, as
 * with real fingers. The fingers start [span] px apart around
 * ([x], [y]), end [scale] times as far apart, and stay down [hold] ms before lifting.
 */
internal object PinchDebug {
    private const val STEPS = 16
    private const val STEP_MS = 16L
    private const val DEFAULT_SPAN = 400f
    private const val DEFAULT_X = 1068f
    private const val DEFAULT_Y = 1600f
    private const val HALF = 2f

    /** Runs one pinch; blocks until the fingers lift. Never call on the main thread. */
    fun pinch(params: Map<String, String>): JSONObject {
        val scale = params["pinch"]?.toFloatOrNull() ?: 1f
        val holdMs = params["hold"]?.toLongOrNull() ?: 0L
        val x = params["x"]?.toFloatOrNull() ?: DEFAULT_X
        val y = params["y"]?.toFloatOrNull() ?: DEFAULT_Y
        val span = params["span"]?.toFloatOrNull() ?: DEFAULT_SPAN
        val root = EbookPage.current.get()?.rootView ?: return JSONObject().put("ok", false).put("error", "no open book")
        val main = Handler(Looper.getMainLooper())
        val downTime = SystemClock.uptimeMillis()
        val send = { action: Int, half: Float, count: Int ->
            val event = event(downTime = downTime, action = action, center = x to y, half = half, count = count)
            val done = CountDownLatch(1)
            main.post {
                root.dispatchTouchEvent(event)
                event.recycle()
                done.countDown()
            }
            done.await(1, TimeUnit.SECONDS)
        }
        val start = span / HALF
        send(MotionEvent.ACTION_DOWN, start, 1)
        send(MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), start, 2)
        for (i in 1..STEPS) {
            Thread.sleep(STEP_MS)
            send(MotionEvent.ACTION_MOVE, start + (start * scale - start) * i / STEPS, 2)
        }
        Thread.sleep(holdMs)
        val end = start * scale
        send(MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), end, 2)
        send(MotionEvent.ACTION_UP, end, 1)
        return JSONObject().put("ok", true).put("scale", scale.toDouble())
    }

    // Fingers above and below the center, [half] px from it.
    private fun event(downTime: Long, action: Int, center: Pair<Float, Float>, half: Float, count: Int): MotionEvent {
        val properties =
            Array(count) { i ->
                MotionEvent.PointerProperties().apply {
                    id = i
                    toolType = MotionEvent.TOOL_TYPE_FINGER
                }
            }
        val coords =
            Array(count) { i ->
                MotionEvent.PointerCoords().apply {
                    this.x = center.first
                    this.y = if (i == 0) center.second - half else center.second + half
                    pressure = 1f
                    size = 1f
                }
            }
        return MotionEvent.obtain(
            downTime,
            SystemClock.uptimeMillis(),
            action,
            count,
            properties,
            coords,
            0,
            0,
            1f,
            1f,
            0,
            0,
            InputDevice.SOURCE_TOUCHSCREEN,
            0,
        )
    }
}
