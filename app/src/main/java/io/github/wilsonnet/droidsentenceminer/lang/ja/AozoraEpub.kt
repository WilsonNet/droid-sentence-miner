package io.github.wilsonnet.droidsentenceminer.lang.ja

import io.github.wilsonnet.droidsentenceminer.library.EpubChapter
import io.github.wilsonnet.droidsentenceminer.library.EpubDraft
import io.github.wilsonnet.droidsentenceminer.library.EpubWriter
import java.nio.charset.Charset

/**
 * Turns an Aozora Bunko XHTML file into an [EpubDraft]: vertical, ruby kept, chapters split at
 * the big headings (大見出し, else 中見出し), gaiji images back to characters ([gaiji]: JIS X 0213
 * `plane-row-cell` → text), editor notes dropped, and the colophon (底本, 入力, 校正) kept at the
 * end, as Aozora asks.
 */
internal class AozoraEpub(private val gaiji: Map<String, String>) {
    /** Converts [bytes] (Shift_JIS or UTF-8, as the file's XML declaration says). */
    fun convert(bytes: ByteArray, title: String, author: String): EpubDraft {
        val page = decode(bytes)
        val main =
            between(text = page, start = """<div class="main_text">""", end = """<div class="bibliographical_information">""")
        val colophon =
            between(
                text = page,
                start = """<div class="bibliographical_information">""",
                end = """<div class="notation_notes">""",
            )
        val body = clean(main.removeSuffix("</div>").trim().removeSuffix("</div>"))
        val chapters = split(body).ifEmpty { listOf(EpubChapter(title = title, body = body)) }
        val withColophon =
            chapters.dropLast(1) +
                chapters.last().copy(body = chapters.last().body + """<div class="colophon">${clean(colophon)}</div>""")
        return EpubDraft(title = title, author = author, language = "ja", chapters = withColophon, isVertical = true, css = CSS)
    }

    /** [html] with gaiji images as text, notes and anchors gone, and horizontal margins made logical. */
    fun clean(html: String): String {
        var text = html.replace(GAIJI) { match -> gaijiText(src = match.groupValues[1], alt = match.groupValues[2]) }
        text = text.replace(NOTES, "")
        text = text.replace(ANCHOR) { it.groupValues[1] }
        text = text.replace(IMAGE, "")
        text = text.replace(SCRIPT, "")
        text = text.replace(oldValue = "margin-left:", newValue = "margin-inline-start:")
        text = text.replace(oldValue = "margin-right:", newValue = "margin-inline-end:")
        text = text.replace(oldValue = "text-align:right", newValue = "text-align:end")
        text = text.replace(oldValue = "text-align: right", newValue = "text-align: end")
        return text.replace(ENTITY) { match -> ENTITIES[match.groupValues[1]] ?: match.value }
    }

    private fun gaijiText(src: String, alt: String): String {
        val cell = (CELL.find(src) ?: CELL.find(alt))?.run { groupValues[1] }
        val unicode = UNICODE.find(alt)?.run { groupValues[1].toIntOrNull(radix = HEX) }
        val fromTable = cell?.let { gaiji[it] }
        val text =
            when {
                fromTable != null -> fromTable
                unicode != null -> String(Character.toChars(unicode))
                else -> EpubWriter.escape(alt)
            }
        return text
    }

    // Chapters start at each 大見出し (or 中見出し when there is none); text before the first heading
    // joins the first chapter.
    private fun split(body: String): List<EpubChapter> {
        val big = HEADING_O.findAll(body).toList()
        val headings = big.ifEmpty { HEADING_NAKA.findAll(body).toList() }
        val chapters =
            if (headings.size < 2) {
                emptyList()
            } else {
                headings.mapIndexed { index, heading ->
                    val start = if (index == 0) 0 else heading.range.first
                    val end = headings.getOrNull(index + 1)?.run { range.first } ?: body.length
                    val title = TAG.replace(input = heading.groupValues[1], replacement = "").trim()
                    val name = title.ifEmpty { "${index + 1}" }
                    EpubChapter(title = name, body = body.substring(startIndex = start, endIndex = end))
                }
            }
        return chapters
    }

    private fun decode(bytes: ByteArray): String {
        val head = bytes.copyOf(minOf(a = bytes.size, b = HEAD_BYTES)).toString(Charsets.ISO_8859_1)
        val isUtf8 = DECLARED_UTF8.containsMatchIn(head)
        return String(bytes, if (isUtf8) Charsets.UTF_8 else SHIFT_JIS)
    }

    private fun between(text: String, start: String, end: String): String {
        val from = text.indexOf(start)
        val result =
            if (from < 0) {
                ""
            } else {
                val to = text.indexOf(end, startIndex = from).takeIf { it >= 0 } ?: text.length
                text.substring(startIndex = from + start.length, endIndex = to)
            }
        return result
    }

    /** Patterns and tables. */
    companion object {
        private const val HEX = 16
        private const val HEAD_BYTES = 200
        private val GAIJI = Regex("""<img[^>]*?src="([^"]*gaiji[^"]*)"[^>]*?alt="([^"]*)"[^>]*/>""")
        private val CELL = Regex("""([12]-\d{1,2}-\d{1,2})""")
        private val UNICODE = Regex("""U\+([0-9A-Fa-f]{4,6})""")
        private val NOTES = Regex("""<span class="notes">.*?</span>""", RegexOption.DOT_MATCHES_ALL)
        private val ANCHOR = Regex("""<a class="midashi_anchor"[^>]*>(.*?)</a>""", RegexOption.DOT_MATCHES_ALL)
        private val IMAGE = Regex("""<img[^>]*/>""")
        private val SCRIPT = Regex("""<script.*?</script>""", RegexOption.DOT_MATCHES_ALL)
        private val TAG = Regex("""<[^>]+>""")
        private val ENTITY = Regex("""&([a-z]+);""")
        private val ENTITIES = mapOf("nbsp" to "&#160;", "copy" to "&#169;", "hellip" to "&#8230;")
        private val HEADING_O = Regex("""<h3 class="o-midashi">(.*?)</h3>""", RegexOption.DOT_MATCHES_ALL)
        private val HEADING_NAKA = Regex("""<h4 class="naka-midashi">(.*?)</h4>""", RegexOption.DOT_MATCHES_ALL)
        private val DECLARED_UTF8 = Regex("""encoding="UTF-8"|charset=UTF-8""", RegexOption.IGNORE_CASE)

        // Aozora files are Shift_JIS with Microsoft's extensions (①, ㈱…): read them as windows-31j.
        private val SHIFT_JIS: Charset =
            runCatching { Charset.forName("windows-31j") }.getOrElse { Charset.forName("Shift_JIS") }

        /** Aozora's markup classes, made to work in vertical text. */
        val CSS =
            listOf(
                ".sesame_dot { -webkit-text-emphasis-style: sesame; text-emphasis-style: sesame; }",
                ".white_sesame_dot { -webkit-text-emphasis-style: open sesame; text-emphasis-style: open sesame; }",
                ".o-midashi, .naka-midashi, .ko-midashi { font-weight: bold; }",
                ".chitsuki_1 { text-align: end; }",
                ".metadata, .title, .author { display: none; }",
                "",
            ).joinToString(separator = "\n")

        /** Reads the gaiji table (`plane-row-cell<TAB>text` per line). */
        fun parseGaiji(table: String): Map<String, String> {
            val cells =
                table.lineSequence().mapNotNull { line ->
                    val tab = line.indexOf('\t')
                    if (tab > 0) line.substring(startIndex = 0, endIndex = tab) to line.substring(tab + 1) else null
                }
            return cells.toMap()
        }
    }
}
