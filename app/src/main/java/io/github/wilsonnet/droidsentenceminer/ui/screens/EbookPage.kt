package io.github.wilsonnet.droidsentenceminer.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.view.KeyEvent
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.ui.geometry.Rect
import androidx.core.net.toUri
import io.github.wilsonnet.droidsentenceminer.ebook.EbookBridge
import io.github.wilsonnet.droidsentenceminer.ebook.EbookEvents
import io.github.wilsonnet.droidsentenceminer.ebook.EbookWeb
import org.json.JSONObject
import java.io.File
import java.lang.ref.WeakReference

/**
 * The reader's WebView and the calls into `reader.js`. Created once per open book; [onReady]
 * runs when the shell page has loaded (then [init] lays out the book).
 */
@SuppressLint("SetJavaScriptEnabled") // The page is our own bundled script and the book's static files.
internal class EbookPage(context: Context, bookDir: File, events: EbookEvents, onReady: () -> Unit) {
    /** The view to embed. */
    val webView: WebView = WebView(context)

    /** Turns the page on volume up/down when set. */
    var isVolumeKeyPaging: Boolean = false

    init {
        current = WeakReference(webView)
        webView.setBackgroundColor(Color.TRANSPARENT)
        webView.isVerticalScrollBarEnabled = false
        webView.isHorizontalScrollBarEnabled = false
        webView.overScrollMode = WebView.OVER_SCROLL_NEVER
        webView.isFocusableInTouchMode = true
        with(webView.settings) {
            javaScriptEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            setSupportZoom(false)
            builtInZoomControls = false
            textZoom = FULL_ZOOM
        }
        webView.addJavascriptInterface(EbookBridge(events), "dsm")
        webView.webViewClient = PageClient(context = context.applicationContext, bookDir = bookDir, onReady = onReady)
        webView.setOnKeyListener { _, keyCode, event -> volumeKey(keyCode = keyCode, event = event) }
        webView.loadDataWithBaseURL(EbookWeb.ORIGIN, EbookWeb.SHELL, "text/html", "UTF-8", null)
    }

    /** Loads the book with the first-load [config] (`EbookWeb.initConfig`). */
    fun init(config: JSONObject) = run("dsmInit($config)")

    /** Re-lays the book out with new settings, keeping the position. */
    fun apply(config: JSONObject) = run("dsmApply($config)")

    /** Opens the book at [chars]. */
    fun goTo(chars: Int) = run("dsmGoTo($chars)")

    /** Turns [delta] pages (or screens, when scrolling). */
    fun turn(delta: Int) = run("dsmTurn($delta)")

    /** Hands two-finger pinches over the page to [listener] instead of the WebView. */
    @SuppressLint("ClickableViewAccessibility") // Takes only pinches; taps and clicks stay the WebView's.
    fun setPinch(listener: EbookPinch.Listener) {
        webView.setOnTouchListener(EbookPinch(listener = listener))
    }

    /** Removes the looked-up word's highlight. */
    fun clearHighlight() = run("dsmClearHighlight()")

    /** Highlights [start, end) of the last tap's text; [onRect] gets its box in CSS px, or null. */
    fun highlight(start: Int, end: Int, onRect: (Rect?) -> Unit) {
        webView.evaluateJavascript("dsmHighlight($start, $end)") { result -> onRect(parseRect(result)) }
    }

    /** Frees the WebView. */
    fun destroy() {
        webView.stopLoading()
        webView.destroy()
    }

    private fun run(script: String) {
        webView.evaluateJavascript(script, null)
    }

    private fun volumeKey(keyCode: Int, event: KeyEvent): Boolean {
        val delta =
            when (keyCode) {
                KeyEvent.KEYCODE_VOLUME_DOWN -> 1
                KeyEvent.KEYCODE_VOLUME_UP -> -1
                else -> 0
            }
        val isHandled = isVolumeKeyPaging && delta != 0
        if (isHandled && event.action == KeyEvent.ACTION_DOWN) turn(delta)
        return isHandled
    }

    // Serves the book and the bundled script; the page never navigates anywhere else.
    private class PageClient(private val context: Context, private val bookDir: File, private val onReady: () -> Unit) :
        WebViewClient() {
        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
            EbookWeb.intercept(context = context, bookDir = bookDir, url = request.url)

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = true

        override fun onPageFinished(view: WebView, url: String) {
            if (url.toUri().host == EbookWeb.ORIGIN.toUri().host) onReady()
        }
    }

    /** The open reader's page, for the debug API's gesture injection. */
    internal companion object {
        private const val FULL_ZOOM = 100

        /** The last reader page created (the open book while one is open). */
        var current: WeakReference<WebView> = WeakReference(null)
            private set

        /** The box `dsmHighlight` returned: `evaluateJavascript` hands it back JSON-encoded (a quoted string), or "null". */
        internal fun parseRect(result: String?): Rect? {
            val quoted = result?.takeIf { it.length > 2 && it != "null" }
            val inner = quoted?.let { JSONObject("{\"v\":$it}").optString("v") }
            val json = inner?.let { runCatching { JSONObject(it) }.getOrNull() }
            return json?.let { box ->
                Rect(
                    left = box.optDouble("left").toFloat(),
                    top = box.optDouble("top").toFloat(),
                    right = box.optDouble("right").toFloat(),
                    bottom = box.optDouble("bottom").toFloat(),
                )
            }
        }
    }
}
