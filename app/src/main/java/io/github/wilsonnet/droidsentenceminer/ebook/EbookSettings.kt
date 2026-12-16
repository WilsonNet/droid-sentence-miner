package io.github.wilsonnet.droidsentenceminer.ebook

import android.content.Context
import androidx.core.content.edit
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Text direction: the book's own (tategaki for right-to-left books), or forced. */
enum class EbookWriting(
    /** Settings label. */
    val label: String,
) {
    /** Vertical for right-to-left books, else horizontal. */
    AUTO("Book's own"),

    /** Tategaki, columns right to left. */
    VERTICAL("Vertical"),

    /** Yokogaki, lines top to bottom. */
    HORIZONTAL("Horizontal"),
}

/** Whether the book is turned page by page or scrolled. */
enum class EbookLayout(
    /** Settings label. */
    val label: String,
) {
    /** One screen per page, turned by swipe or edge tap. */
    PAGED("Pages"),

    /** One continuous scroll. */
    SCROLLED("Scroll"),
}

/** Typeface family for the book's text. */
enum class EbookFont(
    /** Settings label. */
    val label: String,
    /** CSS `font-family` stack. */
    val css: String,
) {
    /** Mincho / serif. */
    SERIF("Mincho", "'Noto Serif CJK JP', 'Noto Serif JP', 'Source Han Serif', serif"),

    /** Gothic / sans-serif. */
    SANS("Gothic", "'Noto Sans CJK JP', 'Noto Sans JP', 'Source Han Sans', sans-serif"),
}

/** How furigana (ruby) shows. */
enum class EbookFurigana(
    /** Settings label. */
    val label: String,
    /** Class suffix in `reader.css`. */
    val css: String,
) {
    /** Always shown. */
    SHOW("Show", "show"),

    /** Shown faintly, readable when you look for it. */
    FAINT("Faint", "faint"),

    /** Hidden until you tap the word. */
    HIDE("Hide", "hide"),
}

/**
 * Page colors. Kept as ARGB ints so the Compose HUD and the page share them.
 *
 * @property label settings label.
 * @property background page color.
 * @property foreground text color.
 * @property muted secondary text and underline color.
 * @property isDark whether the page is dark (status bar icons, popup theme).
 */
enum class EbookTheme(
    val label: String,
    val background: Long,
    val foreground: Long,
    val muted: Long,
    val isDark: Boolean,
) {
    /** Warm white paper. */
    PAPER("Paper", PAPER_BACKGROUND, PAPER_TEXT, PAPER_MUTED, false),

    /** Unbleached paper, easier on the eyes in warm light. */
    SEPIA("Sepia", SEPIA_BACKGROUND, SEPIA_TEXT, SEPIA_MUTED, false),

    /** Dim grey for evening reading. */
    DUSK("Dusk", DUSK_BACKGROUND, DUSK_TEXT, DUSK_MUTED, true),

    /** Black for OLED screens in the dark. */
    NIGHT("Night", NIGHT_BACKGROUND, NIGHT_TEXT, NIGHT_MUTED, true),
}

/**
 * Reader settings shared by every book.
 *
 * @property writing text direction.
 * @property layout pages or scroll.
 * @property fontSize text size in CSS px (= dp).
 * @property lineHeight line height as a multiple of the font size.
 * @property margin page margin in dp.
 * @property font typeface.
 * @property furigana ruby display.
 * @property theme page colors.
 * @property isVolumeKeyPaging whether the volume keys turn pages.
 */
@Serializable
data class EbookSettings(
    val writing: EbookWriting = EbookWriting.AUTO,
    val layout: EbookLayout = EbookLayout.PAGED,
    val fontSize: Int = DEFAULT_FONT_SIZE,
    val lineHeight: Float = DEFAULT_LINE_HEIGHT,
    val margin: Int = DEFAULT_MARGIN,
    val font: EbookFont = EbookFont.SERIF,
    val furigana: EbookFurigana = EbookFurigana.SHOW,
    val theme: EbookTheme = EbookTheme.PAPER,
    val isVolumeKeyPaging: Boolean = false,
) {
    /** Limits and defaults. */
    companion object {
        /** Default text size. */
        const val DEFAULT_FONT_SIZE = 22

        /** Smallest text size. */
        const val MIN_FONT_SIZE = 12

        /** Largest text size. */
        const val MAX_FONT_SIZE = 44

        /** Default line height. */
        const val DEFAULT_LINE_HEIGHT = 1.8f

        /** Smallest line height. */
        const val MIN_LINE_HEIGHT = 1.3f

        /** Largest line height. */
        const val MAX_LINE_HEIGHT = 2.6f

        /** Default margin. */
        const val DEFAULT_MARGIN = 28

        /** Smallest margin. */
        const val MIN_MARGIN = 8

        /** Largest margin. */
        const val MAX_MARGIN = 64

        private const val PREFS = "ebook_reader"
        private const val KEY = "settings"
        private val json = Json { ignoreUnknownKeys = true }

        /** The saved settings (defaults when none or unreadable). */
        fun load(context: Context): EbookSettings {
            val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            return raw?.let { runCatching { json.decodeFromString<EbookSettings>(it) }.getOrNull() } ?: EbookSettings()
        }

        /** Saves [settings]. */
        fun save(context: Context, settings: EbookSettings) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
                putString(KEY, json.encodeToString(settings))
            }
        }
    }
}

/** Whether [book] is laid out vertically with these settings. */
fun EbookSettings.isVertical(book: EbookEntity): Boolean {
    val isVertical =
        when (writing) {
            EbookWriting.AUTO -> book.isRightToLeft
            EbookWriting.VERTICAL -> true
            EbookWriting.HORIZONTAL -> false
        }
    return isVertical
}

// Theme colors, ARGB.
private const val PAPER_BACKGROUND = 0xFFFAF8F3
private const val PAPER_TEXT = 0xFF1F1D1A
private const val PAPER_MUTED = 0xFF8A847A
private const val SEPIA_BACKGROUND = 0xFFF1E7D3
private const val SEPIA_TEXT = 0xFF3B2F22
private const val SEPIA_MUTED = 0xFF8C7A62
private const val DUSK_BACKGROUND = 0xFF26282B
private const val DUSK_TEXT = 0xFFD9D6CF
private const val DUSK_MUTED = 0xFF8E8B85
private const val NIGHT_BACKGROUND = 0xFF000000
private const val NIGHT_TEXT = 0xFFB8B4AC
private const val NIGHT_MUTED = 0xFF6E6A63
