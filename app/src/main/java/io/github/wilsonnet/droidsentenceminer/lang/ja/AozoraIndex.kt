package io.github.wilsonnet.droidsentenceminer.lang.ja

import java.io.BufferedReader
import java.io.File
import java.text.Normalizer

/**
 * One public-domain work in Aozora Bunko's official index (`list_person_all_extended_utf8.csv`),
 * kept on the device as one tab-separated line per work.
 *
 * @property workId 作品ID without leading zeros.
 * @property title 作品名.
 * @property titleReading 作品名読み.
 * @property subtitle 副題.
 * @property author the author (著者 row), "姓名".
 * @property authorReading the author's reading.
 * @property orthography 文字遣い種別 (新字新仮名, 旧字旧仮名…).
 * @property xhtmlUrl the XHTML file.
 * @property isTranslation whether the index lists a translator for it.
 */
@Suppress("LongParameterList") // One property per index column.
internal class AozoraWork(
    val workId: String,
    val title: String,
    val titleReading: String,
    val subtitle: String,
    val author: String,
    val authorReading: String,
    val orthography: String,
    val xhtmlUrl: String,
    val isTranslation: Boolean,
) {
    /** The title with its subtitle. */
    val fullTitle: String get() = if (subtitle.isEmpty()) title else "$title　$subtitle"

    /** Parses [line]s. */
    companion object {
        private const val FIELDS = 9

        /** The work in one TSV line, null when it is malformed. */
        fun parse(line: String): AozoraWork? {
            val f = line.split('\t')
            return if (f.size < FIELDS) {
                null
            } else {
                AozoraWork(
                    workId = f[0],
                    title = f[1],
                    titleReading = f[2],
                    subtitle = f[3],
                    author = f[4],
                    authorReading = f[5],
                    orthography = f[6],
                    xhtmlUrl = f[7],
                    isTranslation = f[8] == "1",
                )
            }
        }
    }
}

/** Builds and searches the on-device Aozora index. */
internal object AozoraIndex {
    private const val COL_ID = "作品ID"
    private const val COL_TITLE = "作品名"
    private const val COL_TITLE_READING = "作品名読み"
    private const val COL_SUBTITLE = "副題"
    private const val COL_WORK_COPYRIGHT = "作品著作権フラグ"
    private const val COL_LAST = "姓"
    private const val COL_FIRST = "名"
    private const val COL_LAST_READING = "姓読み"
    private const val COL_FIRST_READING = "名読み"
    private const val COL_ROLE = "役割フラグ"
    private const val COL_ORTHOGRAPHY = "文字遣い種別"
    private const val COL_XHTML = "XHTML/HTMLファイルURL"
    private const val ROLE_AUTHOR = "著者"
    private const val ROLE_TRANSLATOR = "翻訳者"
    private const val MAX_HITS = 60
    private const val RANK_EXACT = 0
    private const val RANK_PREFIX = 1
    private const val RANK_AUTHOR_PREFIX = 2
    private const val RANK_TITLE = 3
    private const val RANK_AUTHOR = 4
    private const val RANK_NONE = 5

    /** Reads the official CSV from [reader] into works (public domain, with an XHTML file). */
    fun fromCsv(reader: BufferedReader): List<AozoraWork> {
        val rows = CsvRows(reader)
        val header = rows.next() ?: return emptyList()
        val col = header.withIndex().associate { (i, name) -> name.removePrefix("\uFEFF") to i }
        val byWork = LinkedHashMap<String, MutableList<List<String>>>()
        while (true) {
            val row = rows.next() ?: break
            val id = row.getOrNull(col.getValue(COL_ID)).orEmpty().trimStart('0')
            if (id.isNotEmpty()) byWork.getOrPut(id) { mutableListOf() } += row
        }
        return byWork.mapNotNull { (id, workRows) -> workOf(id = id, rows = workRows, col = col) }
    }

    /** Writes [works] to [file]. */
    fun save(works: List<AozoraWork>, file: File) {
        file.parentFile?.mkdirs()
        val temp = File(file.path + ".tmp")
        temp.bufferedWriter().use { out -> works.forEach { out.appendLine(lineOf(it)) } }
        temp.renameTo(file)
    }

    /** Reads works saved by [save]. */
    fun load(file: File): List<AozoraWork> {
        val works =
            file.useLines { lines ->
                lines.mapNotNull { AozoraWork.parse(it) }.toList()
            }
        return works
    }

    // One TSV line per work (tabs and newlines inside fields become spaces).
    private fun lineOf(work: AozoraWork): String {
        val flag = if (work.isTranslation) "1" else "0"
        val fields =
            with(work) {
                listOf(workId, title, titleReading, subtitle, author, authorReading, orthography, xhtmlUrl, flag)
            }
        return fields.joinToString(separator = "\t") {
            it.replace(oldChar = '\t', newChar = ' ').replace(oldChar = '\n', newChar = ' ')
        }
    }

    /** Works matching [query] in title, reading or author, best matches first. */
    fun search(works: List<AozoraWork>, query: String): List<AozoraWork> {
        val q = fold(query)
        val ranked =
            if (q.isEmpty()) {
                emptyList()
            } else {
                works
                    .asSequence()
                    .map { it to rank(work = it, query = q) }
                    .filter { (_, rank) -> rank < RANK_NONE }
                    .sortedWith(compareBy({ it.second }, { it.first.isTranslation }, { it.first.title.length }))
                    .take(MAX_HITS)
                    .map { it.first }
                    .toList()
            }
        return ranked
    }

    /** NFKC, katakana folded to hiragana, lower case, no spaces: how queries and fields are compared. */
    fun fold(text: String): String {
        val normalized = Normalizer.normalize(text, Normalizer.Form.NFKC).lowercase()
        return JapaneseKana.toHiragana(normalized).filterNot { it.isWhitespace() || it == '・' }
    }

    private fun rank(work: AozoraWork, query: String): Int {
        val title = fold(work.title)
        val reading = fold(work.titleReading)
        val rank =
            when {
                title == query || reading == query -> RANK_EXACT
                title.startsWith(query) || reading.startsWith(query) -> RANK_PREFIX
                fold(work.author).startsWith(query) || fold(work.authorReading).startsWith(query) -> RANK_AUTHOR_PREFIX
                query in title || query in reading || query in fold(work.subtitle) -> RANK_TITLE
                query in fold(work.author) || query in fold(work.authorReading) -> RANK_AUTHOR
                else -> RANK_NONE
            }
        return rank
    }

    private fun workOf(id: String, rows: List<List<String>>, col: Map<String, Int>): AozoraWork? {
        fun List<String>.at(name: String): String = col[name]?.let { getOrNull(it) }.orEmpty()
        val author = rows.firstOrNull { it.at(COL_ROLE) == ROLE_AUTHOR } ?: rows.first()
        val first = rows.first()
        val isFree = first.at(COL_WORK_COPYRIGHT) == "なし"
        val url = first.at(COL_XHTML).replace(oldValue = "http://", newValue = "https://")
        return if (!isFree || url.isEmpty()) {
            null
        } else {
            AozoraWork(
                workId = id,
                title = first.at(COL_TITLE),
                titleReading = first.at(COL_TITLE_READING),
                subtitle = first.at(COL_SUBTITLE),
                author = author.at(COL_LAST) + author.at(COL_FIRST),
                authorReading = author.at(COL_LAST_READING) + author.at(COL_FIRST_READING),
                orthography = first.at(COL_ORTHOGRAPHY),
                xhtmlUrl = url,
                isTranslation = rows.any { it.at(COL_ROLE) == ROLE_TRANSLATOR },
            )
        }
    }
}

/** A minimal RFC 4180 reader: quoted fields may hold commas, quotes ("") and newlines. */
internal class CsvRows(private val reader: BufferedReader) {
    private var isDone = false

    /** The next row, null at the end. */
    fun next(): List<String>? = if (isDone) null else readRow()

    private fun readRow(): List<String>? {
        val fields = mutableListOf<String>()
        val field = StringBuilder()
        var isQuoted = false
        var isRowEnded = false
        while (!isRowEnded) {
            val c = reader.read()
            when {
                c < 0 -> {
                    isDone = true
                    isRowEnded = true
                }

                isQuoted -> {
                    isQuoted = readQuoted(c = c.toChar(), field = field)
                }

                c.toChar() == '"' -> {
                    isQuoted = true
                }

                c.toChar() == ',' -> {
                    fields += field.toString()
                    field.clear()
                }

                c.toChar() == '\n' -> {
                    isRowEnded = true
                }

                c.toChar() != '\r' -> {
                    field.append(c.toChar())
                }
            }
        }
        val isEmpty = fields.isEmpty() && field.isEmpty()
        if (!isEmpty) fields += field.toString()
        return if (isEmpty && isDone) null else fields
    }

    // Inside quotes: "" is a quote, a lone " ends the quoted part. Returns whether still quoted.
    private fun readQuoted(c: Char, field: StringBuilder): Boolean {
        var isStillQuoted = true
        if (c == '"') {
            reader.mark(1)
            val after = reader.read()
            if (after == '"'.code) {
                field.append('"')
            } else {
                if (after >= 0) reader.reset()
                isStillQuoted = false
            }
        } else {
            field.append(c)
        }
        return isStillQuoted
    }
}
