package io.github.wilsonnet.droidsentenceminer.ui.screens

import android.app.Activity
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.wilsonnet.droidsentenceminer.AppContainer
import io.github.wilsonnet.droidsentenceminer.book.PageLayout
import io.github.wilsonnet.droidsentenceminer.ebook.EbookEntity
import io.github.wilsonnet.droidsentenceminer.ebook.EbookEvents
import io.github.wilsonnet.droidsentenceminer.ebook.EbookLibrary
import io.github.wilsonnet.droidsentenceminer.ebook.EbookSettings
import io.github.wilsonnet.droidsentenceminer.ebook.EbookTap
import io.github.wilsonnet.droidsentenceminer.ebook.EbookWeb
import io.github.wilsonnet.droidsentenceminer.ebook.TocEntry
import io.github.wilsonnet.droidsentenceminer.ebook.isVertical
import io.github.wilsonnet.droidsentenceminer.ui.components.WordLookupPopup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.io.File

private const val TICK_MS = 5_000L
private const val IDLE_MS = 120_000L
private const val FLUSH_MS = 30_000L
private const val MAX_FORWARD_CHARS = 4_000

/** What the reader is showing over the page. */
internal enum class ReaderSheet {
    /** Only the page (and maybe the bars). */
    NONE,

    /** Reader settings. */
    SETTINGS,

    /** Table of contents, bookmark and statistics. */
    CONTENTS,
}

/** The looked-up word: its text, sentence and box on screen (window px). */
private data class EbookLookup(val word: String, val sentence: String, val anchor: Rect)

/**
 * Reading state shared by the reader's bars and sheets.
 */
@Stable
internal class ReaderProgress {
    /** Characters in the book, 0 until laid out. */
    var total by mutableIntStateOf(0)

    /** Characters before the first one on screen. */
    var position by mutableIntStateOf(0)

    /** Current page (page mode). */
    var page by mutableIntStateOf(0)

    /** Pages in the book, 0 when scrolling. */
    var pages by mutableIntStateOf(0)

    /** Each table-of-contents entry's position, -1 when unknown. */
    var tocChars by mutableStateOf<List<Int>>(emptyList())

    /** Index of the chapter the position is in, -1 before the first. */
    fun chapterIndex(): Int = tocChars.indices.lastOrNull { tocChars[it] in 0..position } ?: -1
}

// Reading time and characters read forward, flushed to the library now and then.
private class ReadingSession(
    private val bookId: Long,
    private val library: EbookLibrary,
    private val scope: CoroutineScope,
) {
    var lastActivity = System.currentTimeMillis()
    private var pendingMs = 0L
    private var pendingChars = 0
    private var lastPosition = -1

    fun touch() {
        lastActivity = System.currentTimeMillis()
    }

    fun moved(position: Int) {
        val delta = if (lastPosition < 0) 0 else position - lastPosition
        if (delta in 1..MAX_FORWARD_CHARS) pendingChars += delta
        lastPosition = position
        touch()
    }

    // A jump (slider, contents) is not reading: the next move counts from where it lands.
    fun jumped(position: Int) {
        lastPosition = position
    }

    fun tick() {
        if (System.currentTimeMillis() - lastActivity < IDLE_MS) pendingMs += TICK_MS
        if (pendingMs >= FLUSH_MS) flush()
    }

    fun flush() {
        val ms = pendingMs
        val chars = pendingChars
        pendingMs = 0
        pendingChars = 0
        if (ms > 0 || chars > 0) scope.launch { library.recordReading(bookId = bookId, ms = ms, chars = chars) }
    }
}

/**
 * An open book: the page (WebView) full screen, bars on a tap on empty space, a lookup popup on a
 * tap on a word. Position, total and reading time are saved as you read.
 */
@Suppress("FunctionName", "LongMethod") // Composables are PascalCase; one place wires the page's events to state.
@Composable
fun EbookReaderScreen(book: EbookEntity, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    val library = remember { EbookLibrary.from(context) }
    val density = LocalDensity.current.density
    val scope = container.appScope
    val spine = remember(book.id) { Json.decodeFromString<List<String>>(book.spineJson) }
    val toc = remember(book.id) { Json.decodeFromString<List<TocEntry>>(book.tocJson) }
    var settings by remember { mutableStateOf(EbookSettings.load(context)) }
    val progress = remember(book.id) { ReaderProgress().apply { position = book.positionChars } }
    var isLoaded by remember(book.id) { mutableStateOf(false) }
    var isHudVisible by remember(book.id) { mutableStateOf(false) }
    var sheet by remember { mutableStateOf(ReaderSheet.NONE) }
    var lookup by remember { mutableStateOf<EbookLookup?>(null) }
    var pageOrigin by remember { mutableStateOf(Offset.Zero) }
    val session = remember(book.id) { ReadingSession(bookId = book.id, library = library, scope = scope) }
    val current by rememberUpdatedState(book)
    // The card's picture: the cover, the one image that is the book's own.
    val cover by produceState<Bitmap?>(initialValue = null, book.coverPath) {
        value = book.coverPath?.let { library.loadCover(it) }
    }

    val pageHolder = remember { arrayOfNulls<EbookPage>(1) }
    val tapWords = remember { EbookTapWords(lookup = container.lookup, scope = scope) }
    val pinchHolder = remember { arrayOfNulls<PinchSize>(1) }
    val events =
        remember(book.id) {
            object : EbookEvents {
                override fun onLoaded(total: Int, tocChars: List<Int>) {
                    isLoaded = true
                    progress.total = total
                    progress.tocChars = tocChars
                    if (total != current.totalChars) {
                        scope.launch {
                            library.db.dao().updateTotal(id = current.id, total = total)
                        }
                    }
                    pageHolder[0]?.run { webView.requestFocus() }
                }

                override fun onPosition(chars: Int, page: Int, pages: Int) {
                    progress.position = chars
                    progress.page = page
                    progress.pages = pages
                    session.moved(chars)
                    if (isLoaded) {
                        scope.launch {
                            library.db.dao().updatePosition(
                                id = current.id,
                                position = chars,
                                readAt = System.currentTimeMillis(),
                            )
                        }
                    }
                }

                override fun onTap(tap: EbookTap) {
                    session.touch()
                    lookupWord(
                        tap = tap,
                        words = tapWords,
                        onLookup = { lookup = it },
                        page = pageHolder[0],
                        container = container,
                        origin = pageOrigin,
                        density = density,
                    )
                }

                override fun onPress(text: String, index: Int) {
                    tapWords.prefetch(text = text, index = index)
                }

                override fun onBlank() {
                    session.touch()
                    if (lookup != null) {
                        lookup = null
                    } else {
                        isHudVisible = !isHudVisible
                    }
                }

                override fun onScrolled() {
                    lookup = null
                    isHudVisible = false
                }

                override fun onRelaid() {
                    pinchHolder[0]?.onRelaid()
                }
            }
        }
    val page =
        remember(book.id) {
            val created =
                EbookPage(context = context, bookDir = File(book.dirPath), events = events) {
                    pageHolder[0]?.init(EbookWeb.initConfig(book = current, spine = spine, toc = toc, settings = settings))
                }
            created.isVolumeKeyPaging = settings.isVolumeKeyPaging
            pageHolder[0] = created
            created
        }
    val pinch =
        remember(page) {
            val created =
                PinchSize(view = page.webView) { size ->
                    lookup = null
                    page.clearHighlight()
                    settings = settings.copy(fontSize = size)
                    EbookSettings.save(context, settings)
                    page.apply(EbookWeb.config(settings = settings, isVertical = settings.isVertical(current)))
                }
            page.setPinch(created)
            pinchHolder[0] = created
            created
        }
    pinch.baseSize = settings.fontSize

    DisposableEffect(page) {
        onDispose {
            session.flush()
            page.destroy()
        }
    }
    ReaderLifecycle(session = session)
    ReaderSystemBars(isVisible = isHudVisible || sheet != ReaderSheet.NONE, isDark = settings.theme.isDark)
    BackHandler {
        when {
            lookup != null -> lookup = null
            sheet != ReaderSheet.NONE -> sheet = ReaderSheet.NONE
            else -> onClose()
        }
    }

    val pageColor = Color(settings.theme.background)
    Box(modifier.fillMaxSize().background(pageColor)) {
        AndroidView(
            factory = { page.webView },
            modifier =
            Modifier
                .fillMaxSize()
                .onGloballyPositioned { pageOrigin = it.positionInWindow() }
                .pageTurnEdges(density = density),
        )
        PinchSizeBadge(
            pinch = pinch,
            theme = settings.theme,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 48.dp),
        )
        if (!isLoaded) {
            CircularProgressIndicator(color = Color(settings.theme.muted), modifier = Modifier.align(Alignment.Center))
        }
        EbookReaderHud(
            book = book,
            toc = TocList(toc),
            progress = progress,
            theme = settings.theme,
            isVertical = settings.isVertical(book),
            isVisible = isHudVisible && isLoaded,
            onBack = onClose,
            onOpenSheet = { sheet = it },
            onToggleBookmark = {
                val mark = if (book.bookmarkChars == progress.position) -1 else progress.position
                scope.launch { library.db.dao().updateBookmark(id = book.id, position = mark) }
            },
            onSeek = { chars ->
                session.jumped(chars)
                page.goTo(chars)
            },
        )
    }

    EbookReaderSheets(
        sheet = sheet,
        settings = settings,
        book = book,
        toc = TocList(toc),
        progress = progress,
        onDismiss = { sheet = ReaderSheet.NONE },
        onSettings = { changed ->
            settings = changed
            EbookSettings.save(context, changed)
            page.isVolumeKeyPaging = changed.isVolumeKeyPaging
            page.apply(EbookWeb.config(settings = changed, isVertical = changed.isVertical(book)))
        },
        onGoTo = { chars ->
            sheet = ReaderSheet.NONE
            isHudVisible = false
            session.jumped(chars)
            page.goTo(chars)
        },
    )

    lookup?.let { shown ->
        WordLookupPopup(
            word = shown.word,
            sentence = shown.sentence,
            image = cover,
            anchor = shown.anchor,
            onDismiss = {
                lookup = null
                page.clearHighlight()
            },
        )
    }
}

// Finds the dictionary word at the tap, highlights it on the page and opens the popup on it.
@Suppress("LongParameterList") // The tap, where to report, and what turns page px into window px.
private fun lookupWord(
    tap: EbookTap,
    words: EbookTapWords,
    onLookup: (EbookLookup?) -> Unit,
    page: EbookPage?,
    container: AppContainer,
    origin: Offset,
    density: Float,
) {
    container.appScope.launch(Dispatchers.Main) {
        val range = words.wordAt(text = tap.text, index = tap.index)
        if (range.isEmpty() || page == null) {
            onLookup(null)
        } else {
            val word = tap.text.substring(startIndex = range.first, endIndex = range.last + 1)
            val sentence = PageLayout.sentenceAt(tap.text, range.first)
            page.highlight(start = range.first, end = range.last + 1) { rect ->
                val box = rect ?: Rect(left = tap.left, top = tap.top, right = tap.left + tap.width, bottom = tap.top + tap.height)
                val anchor =
                    Rect(
                        left = origin.x + box.left * density,
                        top = origin.y + box.top * density,
                        right = origin.x + box.right * density,
                        bottom = origin.y + box.bottom * density,
                    )
                onLookup(EbookLookup(word = word, sentence = sentence, anchor = anchor))
            }
        }
    }
}

// Counts reading time while the app is in front, and saves it when the reader leaves.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun ReaderLifecycle(session: ReadingSession) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(session) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            try {
                while (true) {
                    delay(TICK_MS)
                    session.tick()
                }
            } finally {
                session.flush()
            }
        }
    }
}

// Immersive reading: system bars only with the reader's own bars; icons match the page theme.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun ReaderSystemBars(isVisible: Boolean, isDark: Boolean) {
    val view = LocalView.current
    val window = (view.context as? Activity)?.window
    if (window != null) {
        val controller = remember(window) { WindowCompat.getInsetsController(window, view) }
        val isLightBefore = remember(window) { controller.isAppearanceLightStatusBars }
        DisposableEffect(key1 = isVisible, key2 = isDark) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
            if (isVisible) controller.show(WindowInsetsCompat.Type.systemBars()) else controller.hide(WindowInsetsCompat.Type.systemBars())
            onDispose { }
        }
        DisposableEffect(window) {
            onDispose {
                controller.show(WindowInsetsCompat.Type.systemBars())
                controller.isAppearanceLightStatusBars = isLightBefore
                controller.isAppearanceLightNavigationBars = isLightBefore
            }
        }
    }
}
