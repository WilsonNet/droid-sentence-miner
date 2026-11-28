package io.github.wilsonnet.droidsentenceminer.video.jimaku

import io.github.wilsonnet.droidsentenceminer.video.library.EpisodeName
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.util.zip.ZipException
import java.util.zip.ZipInputStream

/**
 * Turns Jimaku downloads into subtitle files: a subtitle is used as is, a `.zip` is unpacked
 * (keeping only subtitle files, and only the asked episode's when the archive holds several).
 * `.7z`/`.rar` are refused with [JimakuProblem.UNSUPPORTED_ARCHIVE]: no dependency reads them.
 */
object JimakuFiles {
    /** Subtitle extensions the player reads. */
    val SUBTITLE_EXTENSIONS = setOf("srt", "ass", "ssa", "vtt")

    /** Largest single file taken out of an archive. */
    const val MAX_ENTRY_BYTES = 20L * 1024 * 1024

    /** Largest total unpacked from one archive (a zip bomb stops here). */
    const val MAX_TOTAL_BYTES = 100L * 1024 * 1024

    private val ARCHIVE_EXTENSIONS = setOf("zip", "7z", "rar")
    private val RANGE = Regex("""(?<![\w.])(\d{1,4})(?:-|\s*~\s*)(\d{1,4})(?![\w.])""")
    private val ZIP_MAGIC = byteArrayOf(0x50, 0x4B, 0x03, 0x04)
    private val SEVEN_ZIP_MAGIC = byteArrayOf(0x37, 0x7A, 0xBC.toByte(), 0xAF.toByte())
    private val RAR_MAGIC = byteArrayOf(0x52, 0x61, 0x72, 0x21)
    private const val MAX_ENTRIES = 2000
    private const val BUFFER_BYTES = 64 * 1024

    /** [name] ends in a subtitle extension. */
    fun isSubtitle(name: String): Boolean = name.substringAfterLast('.', "").lowercase() in SUBTITLE_EXTENSIONS

    /** [name] ends in an archive extension (zip, 7z, rar). */
    fun isArchive(name: String): Boolean = name.substringAfterLast('.', "").lowercase() in ARCHIVE_EXTENSIONS

    /**
     * The files of an entry worth showing for [episode]: subtitles named for that episode, plus
     * archives that may hold it (a range including it, or no episode in the name). All files when
     * [episode] is null; empty when nothing matches (the sheet then offers all files).
     */
    fun forEpisode(files: List<JimakuFile>, episode: Int?): List<JimakuFile> {
        val shown =
            if (episode == null) {
                files
            } else {
                files.filter { file -> mayHold(name = file.name, episode = episode) }
            }
        return shown
    }

    /**
     * The subtitle files in a download named [name]: itself when it is a subtitle, else the
     * subtitles inside a zip, narrowed to [episode] when some entries are named for it.
     *
     * @throws JimakuException [JimakuProblem.UNSUPPORTED_ARCHIVE] for 7z/rar, [JimakuProblem.NO_SUBTITLES]
     *   when there is nothing to use, [JimakuProblem.TOO_LARGE] past [MAX_ENTRY_BYTES]/[MAX_TOTAL_BYTES].
     */
    fun extract(name: String, bytes: ByteArray, episode: Int?): List<JimakuSubtitle> {
        val isZip = bytes.startsWith(ZIP_MAGIC)
        val isOtherArchive = bytes.startsWith(SEVEN_ZIP_MAGIC) || bytes.startsWith(RAR_MAGIC)
        val isUnreadableArchive = isArchive(name) && !isZip
        if (isOtherArchive || isUnreadableArchive) throw unsupported(name)
        val subtitles =
            if (isZip) {
                narrow(subtitles = unzip(bytes), episode = episode)
            } else {
                listOf(JimakuSubtitle(name = name.substringAfterLast('/'), bytes = bytes))
            }
        if (subtitles.isEmpty()) throw JimakuException(problem = JimakuProblem.NO_SUBTITLES, message = "No subtitle files in $name")
        return subtitles
    }

    private fun mayHold(name: String, episode: Int): Boolean {
        val parsed = EpisodeName.parse(name)
        val match = RANGE.find(name.substringBeforeLast('.'))
        val range = match?.run { groupValues[1].toInt()..groupValues[2].toInt() }
        val isMatch =
            when {
                parsed.episode != null -> parsed.episode == episode
                range != null && !range.isEmpty() -> episode in range
                else -> isArchive(name)
            }
        return isMatch
    }

    // Archives often hold a whole season: keep the entries named for the episode, if any are.
    private fun narrow(subtitles: List<JimakuSubtitle>, episode: Int?): List<JimakuSubtitle> {
        val named =
            if (episode == null) {
                emptyList()
            } else {
                subtitles.filter {
                    EpisodeName.parse(it.name).episode == episode
                }
            }
        return named.ifEmpty { subtitles }.sortedBy { it.name.lowercase() }
    }

    // Zips made on Japanese Windows name entries in Shift_JIS without the UTF-8 flag; Java's
    // reader throws on those names, so a failed UTF-8 pass is retried as Shift_JIS.
    private fun unzip(bytes: ByteArray): List<JimakuSubtitle> {
        val result =
            try {
                unzip(bytes = bytes, charset = Charsets.UTF_8)
            } catch (_: IllegalArgumentException) {
                unzip(bytes = bytes, charset = Charset.forName("Shift_JIS"))
            }
        return result
    }

    private fun unzip(bytes: ByteArray, charset: Charset): List<JimakuSubtitle> {
        val found =
            try {
                ZipInputStream(ByteArrayInputStream(bytes), charset).use { zip -> readSubtitles(zip) }
            } catch (e: ZipException) {
                throw JimakuException(problem = JimakuProblem.SERVER, message = "Broken zip: ${e.message.orEmpty()}", cause = e)
            }
        return found
    }

    private fun readSubtitles(zip: ZipInputStream): List<JimakuSubtitle> {
        val found = mutableListOf<JimakuSubtitle>()
        var total = 0L
        var count = 0
        var entry = zip.nextEntry
        while (entry != null && count < MAX_ENTRIES) {
            count++
            val fileName = entry.name.substringAfterLast('/')
            // macOS archives carry `__MACOSX/._name` resource forks next to the real files.
            val isFork = entry.name.startsWith("__MACOSX/") || fileName.startsWith("._")
            if (!entry.isDirectory && !isFork && isSubtitle(fileName)) {
                val data = readEntry(zip)
                total += data.size
                if (total > MAX_TOTAL_BYTES) throw tooLarge("archive")
                found += JimakuSubtitle(name = fileName, bytes = data)
            }
            entry = zip.nextEntry
        }
        return found
    }

    private fun readEntry(zip: ZipInputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_BYTES)
        var read = zip.read(buffer)
        while (read >= 0) {
            out.write(buffer, 0, read)
            if (out.size() > MAX_ENTRY_BYTES) throw tooLarge("subtitle")
            read = zip.read(buffer)
        }
        return out.toByteArray()
    }
}

internal fun ByteArray.startsWith(magic: ByteArray): Boolean {
    val isLongEnough = size >= magic.size
    return isLongEnough && magic.indices.all { this[it] == magic[it] }
}

internal fun unsupported(name: String): JimakuException =
    JimakuException(problem = JimakuProblem.UNSUPPORTED_ARCHIVE, message = "Can't open ${name.substringAfterLast('.')} archives")

internal fun tooLarge(what: String): JimakuException =
    JimakuException(problem = JimakuProblem.TOO_LARGE, message = "The $what is too large")
