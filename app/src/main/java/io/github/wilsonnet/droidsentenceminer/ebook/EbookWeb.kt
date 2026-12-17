package io.github.wilsonnet.droidsentenceminer.ebook

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.MimeTypeMap
import android.webkit.WebResourceResponse
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException

/**
 * The reader page's plumbing: the shell HTML, the `https://ebook.invalid/` origin answered from the
 * book folder and the bundled `assets/ebook/` script, and the settings the script receives.
 */
object EbookWeb {
    /** Base URL of the reader page; `book/<path>` is the book, `reader/<file>` the bundled script. */
    const val ORIGIN = "https://ebook.invalid/"

    /** The reader page; `reader.js` fills `#book`. */
    const val SHELL =
        """<!DOCTYPE html><html><head><meta charset="utf-8">""" +
            """<meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1, user-scalable=no">""" +
            """<link rel="stylesheet" href="reader/reader.css"></head>""" +
            """<body><main id="book"></main><script src="reader/reader.js"></script></body></html>"""

    private const val HOST = "ebook.invalid"
    private const val BOOK_PREFIX = "/book/"
    private const val READER_PREFIX = "/reader/"
    private const val ASSET_DIR = "ebook/"
    private const val ALPHA_SHIFT = 24
    private const val CHANNEL_MASK = 0xFF
    private const val RED_SHIFT = 16
    private const val GREEN_SHIFT = 8
    private const val HIGHLIGHT_ALPHA = 0.45
    private const val SELECTION_ALPHA = 0.3
    private const val LIGHT_ACCENT = 0xFFE8B23A
    private const val DARK_ACCENT = 0xFF8A6A1E

    /** Answers a request of the reader page from [bookDir] or the app's assets; null lets the WebView fail it. */
    fun intercept(context: Context, bookDir: File, url: Uri): WebResourceResponse? {
        val path = url.path.orEmpty()
        val response =
            when {
                url.host != HOST -> {
                    null
                }

                path.startsWith(READER_PREFIX) -> {
                    val name = path.removePrefix(READER_PREFIX)
                    assetResponse(context = context, name = name)
                }

                path.startsWith(BOOK_PREFIX) -> {
                    bookFile(bookDir = bookDir, path = path.removePrefix(BOOK_PREFIX))
                }

                else -> {
                    null
                }
            }
        return response
    }

    /** The settings object `dsmInit`/`dsmApply` take. */
    fun config(settings: EbookSettings, isVertical: Boolean): JSONObject {
        val theme = settings.theme
        val accent = if (theme.isDark) DARK_ACCENT else LIGHT_ACCENT
        return JSONObject()
            .put("vertical", isVertical)
            .put("paged", settings.layout == EbookLayout.PAGED)
            .put("fontSize", settings.fontSize)
            .put("lineHeight", settings.lineHeight.toDouble())
            .put("margin", settings.margin)
            .put("font", settings.font.css)
            .put("furigana", settings.furigana.css)
            .put("background", css(theme.background))
            .put("foreground", css(theme.foreground))
            .put("muted", css(theme.muted))
            .put("highlight", css(color = accent, alpha = HIGHLIGHT_ALPHA))
            .put("selection", css(color = accent, alpha = SELECTION_ALPHA))
    }

    /** The first-load config: settings plus the book's spine, table of contents targets and position. */
    fun initConfig(book: EbookEntity, spine: List<String>, toc: List<TocEntry>, settings: EbookSettings): JSONObject {
        val config = config(settings = settings, isVertical = settings.isVertical(book))
        return config
            .put("spine", JSONArray(spine))
            .put("toc", JSONArray(tocTargets(spine = spine, toc = toc)))
            .put("position", book.positionChars)
            .put("lang", book.language)
    }

    /** The element id `reader.js` gives each table-of-contents target (`dsm-s<chapter>[-<id>]`), "" if not in the spine. */
    fun tocTargets(spine: List<String>, toc: List<TocEntry>): List<String> {
        val targets =
            toc.map { entry ->
                val chapter = spine.indexOf(entry.href.substringBefore('#'))
                val fragment = entry.href.substringAfter('#', missingDelimiterValue = "")
                when {
                    chapter < 0 -> ""
                    fragment.isEmpty() -> "dsm-s$chapter"
                    else -> "dsm-s$chapter-$fragment"
                }
            }
        return targets
    }

    // The WebView reads and closes the stream it is handed.
    @Suppress("MissingUseCall")
    private fun assetResponse(context: Context, name: String): WebResourceResponse? {
        val stream = runCatching { context.assets.open(ASSET_DIR + name) }.getOrNull()
        return stream?.let { WebResourceResponse(mimeOf(name), "UTF-8", it) }
    }

    // The WebView reads and closes the stream it is handed.
    @Suppress("MissingUseCall")
    private fun bookFile(bookDir: File, path: String): WebResourceResponse? {
        val file = File(bookDir, Uri.decode(path))
        val isInside =
            runCatching {
                file.canonicalPath.startsWith(bookDir.canonicalPath + File.separator)
            }.getOrDefault(false)
        val stream =
            if (isInside && file.isFile) {
                try {
                    file.inputStream()
                } catch (_: IOException) {
                    null
                }
            } else {
                null
            }
        return stream?.let { WebResourceResponse(mimeOf(file.name), null, it) }
    }

    private fun mimeOf(name: String): String {
        val extension = name.substringAfterLast('.', missingDelimiterValue = "").lowercase()
        val mime =
            when (extension) {
                "xhtml", "xht" -> "application/xhtml+xml"
                "js" -> "text/javascript"
                "css" -> "text/css"
                "svg" -> "image/svg+xml"
                else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "application/octet-stream"
            }
        return mime
    }

    private fun css(color: Long, alpha: Double = 1.0): String {
        val argb = color.toInt()
        val red = argb shr RED_SHIFT and CHANNEL_MASK
        val green = argb shr GREEN_SHIFT and CHANNEL_MASK
        val blue = argb and CHANNEL_MASK
        val base = (argb ushr ALPHA_SHIFT) / CHANNEL_MASK.toDouble()
        return "rgba($red, $green, $blue, ${base * alpha})"
    }
}

/**
 * Where a tap landed: the line of text around it, the tapped character's index in it, and that
 * character's box in CSS px of the page viewport.
 *
 * @property text the tapped line (furigana left out), at most a few hundred characters.
 * @property index the tapped character in [text].
 * @property left box left edge.
 * @property top box top edge.
 * @property width box width.
 * @property height box height.
 */
data class EbookTap(
    val text: String,
    val index: Int,
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
)

/** What the reader page tells the app. Called on the main thread. */
interface EbookEvents {
    /** The book is laid out: [total] characters, [tocChars] the position of each table-of-contents entry (-1 if unknown). */
    fun onLoaded(total: Int, tocChars: List<Int>)

    /** The reading position moved to [chars]; [page] of [pages] in page mode ([pages] = 0 when scrolling). */
    fun onPosition(chars: Int, page: Int, pages: Int)

    /** A finger landed on character [index] of [text] (the line `onTap` will send if it lifts there). */
    fun onPress(text: String, index: Int)

    /** A character was tapped. */
    fun onTap(tap: EbookTap)

    /** Empty space was tapped (shows or hides the reader controls). */
    fun onBlank()

    /** The page moved: close the lookup popup. */
    fun onScrolled()

    /** New settings are laid out and drawn. */
    fun onRelaid()
}

/** The `dsm` object of the reader page: forwards its calls to [events] on the main thread. */
class EbookBridge(private val events: EbookEvents) {
    private val main = Handler(Looper.getMainLooper())

    /** `dsm.loaded(total, tocJson)`. */
    @JavascriptInterface
    fun loaded(total: Int, tocJson: String) {
        val array = runCatching { JSONArray(tocJson) }.getOrDefault(JSONArray())
        val chars = (0 until array.length()).map { array.optInt(it, -1) }
        main.post { events.onLoaded(total = total, tocChars = chars) }
    }

    /** `dsm.position(chars, page, pages)`. */
    @JavascriptInterface
    fun position(chars: Int, page: Int, pages: Int) {
        main.post { events.onPosition(chars = chars, page = page, pages = pages) }
    }

    /** `dsm.tap(text, index, left, top, width, height)`. */
    @Suppress("LongParameterList") // One argument per field the page sends.
    @JavascriptInterface
    fun tap(text: String, index: Int, left: Float, top: Float, width: Float, height: Float) {
        val tap = EbookTap(text = text, index = index, left = left, top = top, width = width, height = height)
        main.post { events.onTap(tap) }
    }

    /** `dsm.press(text, index)`. */
    @JavascriptInterface
    fun press(text: String, index: Int) {
        main.post { events.onPress(text = text, index = index) }
    }

    /** `dsm.blank()`. */
    @JavascriptInterface
    fun blank() {
        main.post { events.onBlank() }
    }

    /** `dsm.scrolled()`. */
    @JavascriptInterface
    fun scrolled() {
        main.post { events.onScrolled() }
    }

    /** `dsm.relaid()`. */
    @JavascriptInterface
    fun relaid() {
        main.post { events.onRelaid() }
    }
}
