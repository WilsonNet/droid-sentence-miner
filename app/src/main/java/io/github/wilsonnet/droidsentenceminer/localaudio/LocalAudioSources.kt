package io.github.wilsonnet.droidsentenceminer.localaudio

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * One audio source of a local-audio-yomichan collection: its rows in `entries.db` have
 * `source = id`, its files live in [folder] (relative to the collection's `user_files`).
 * Nothing about a source is built in: it is whatever the collection's index holds.
 *
 * @property id the `source` column value.
 * @property folder the source's folder inside the collection (`<id>_files` unless `config.json` says otherwise).
 * @property display a name template from `config.json` (`%s` = the row's `display` column), null for the generic one.
 */
data class LocalAudioSource(val id: String, val folder: String, val display: String? = null)

/**
 * One recording found for a word, in the add-on's order (source order, then reading).
 *
 * @property source where it comes from.
 * @property name the add-on's display name (`<source> ネ＼コ [1]`).
 * @property file its path inside the source's folder, as `entries.db` stores it.
 */
data class LocalAudioHit(val source: LocalAudioSource, val name: String, val file: String)

/**
 * The format of [local-audio-yomichan](https://github.com/yomidevs/local-audio-yomichan)'s
 * `user_files` folder, so the same folder serves the Anki add-on, GoldenDict-ng (sound dirs),
 * Droid Sentence Miner and Yomitan (through [LocalAudioServer]) without a second copy.
 * Pure Kotlin, unit tested.
 */
object LocalAudioSources {
    /** The index the add-on builds from the source folders. */
    const val DATABASE = "entries.db"

    /** The add-on's own folder name; a picked add-on folder is searched for it. */
    const val USER_FILES = "user_files"

    /** Optional user override of the source list (same schema as the add-on's `default_config.json`). */
    const val CONFIG = "config.json"

    private const val USER_FILES_PREFIX = "$USER_FILES/"
    private const val OGG = "audio/ogg"

    private val MIME_TYPES =
        mapOf(
            "mp3" to "audio/mpeg",
            "aac" to "audio/aac",
            "m4a" to "audio/mp4",
            "ogg" to OGG,
            "oga" to OGG,
            "opus" to OGG,
            "flac" to "audio/flac",
        )

    /**
     * The sources of a `config.json` (`{"sources": [{"id", "path", "display"}]}`), empty when it is
     * missing or unreadable. Paths are relative to the add-on folder (`user_files/<id>_files`); an
     * absolute desktop path can't be followed on the phone, so it falls back to `<id>_files`.
     */
    fun parseConfig(json: String?): List<LocalAudioSource> {
        val root = json?.let { runCatching { Json.parseToJsonElement(it) as? JsonObject }.getOrNull() }
        val entries = (root?.get("sources") as? JsonArray).orEmpty()
        val sources =
            entries.mapNotNull { element ->
                val source = element as? JsonObject
                val id = source?.text("id")
                if (id.isNullOrBlank()) null else configSource(source, id)
            }
        return sources
    }

    private fun configSource(source: JsonObject, id: String): LocalAudioSource {
        val path = source.text("path").orEmpty().replace(oldChar = '\\', newChar = '/')
        val isAbsolute = path.startsWith("/") || path.getOrNull(1) == ':'
        val relative = path.removePrefix("./").removePrefix(USER_FILES_PREFIX).trimEnd('/')
        val folder = if (path.isBlank() || isAbsolute) "${id}_files" else relative
        return LocalAudioSource(id = id, folder = folder, display = source.text("display"))
    }

    private fun JsonObject.text(key: String): String? = (get(key) as? JsonPrimitive)?.content

    /**
     * The add-on's query (`execute_query` in db_utils.py): rows of [expression] whose reading is
     * unknown or [reading], ordered by source priority, then reading. A blank [reading] matches any.
     */
    fun query(expression: String, reading: String?, sources: List<LocalAudioSource>): Pair<String, List<String>> {
        val hasReading = !reading.isNullOrBlank()
        val marks = sources.joinToString(",") { "?" }
        val order = sources.indices.joinToString(" ") { "WHEN ? THEN $it" }
        val where = if (hasReading) "expression = ? AND (reading IS NULL OR reading = ?)" else "expression = ?"
        val sql = "SELECT source, display, file FROM entries WHERE $where AND source IN ($marks) ORDER BY (CASE source $order END), reading"
        val ids = sources.map { it.id }
        val args = listOfNotNull(expression, reading?.takeIf { hasReading }) + ids + ids
        return sql to args
    }

    /**
     * The collection's sources: the [present] ids in the order the add-on indexed them (its own
     * priority order), each with its `config.json` entry when [config] has one, else the add-on's
     * folder convention `<id>_files`. Configured sources come first, in the config's order.
     */
    fun resolve(present: List<String>, config: List<LocalAudioSource>): List<LocalAudioSource> {
        val configured = config.filter { it.id in present }
        val known = configured.map { it.id }.toSet()
        return configured + present.filter { it !in known }.map { LocalAudioSource(id = it, folder = "${it}_files") }
    }

    /** A recording's name: the config template filled with the row's [display], else `<id> <display>`. */
    fun displayName(source: LocalAudioSource, display: String?): String {
        val template = source.display
        val name =
            when {
                template != null && "%s" in template -> template.replace(oldValue = "%s", newValue = display.orEmpty()).trim()
                template != null -> template
                display.isNullOrBlank() -> source.id
                else -> "${source.id} $display"
            }
        return name
    }

    /** The source's name for Settings: its config template without the slot, else its id. */
    fun shortName(source: LocalAudioSource): String {
        val template = source.display.orEmpty()
        val name = template.replace(oldValue = "%s", newValue = "").replace(oldValue = "()", newValue = "").trim()
        return name.ifBlank { source.id }
    }

    /**
     * A file path from the database or a request, made safe to resolve inside the source folder:
     * null when it is empty or tries to leave it (`..`, absolute paths).
     */
    fun safeRelativePath(file: String): String? {
        val parts = file.replace(oldChar = '\\', newChar = '/').split('/')
        val isUnsafe = file.isBlank() || file.startsWith("/") || parts.any { it == ".." || it.isEmpty() }
        return if (isUnsafe) null else parts.joinToString("/")
    }

    /** MIME type the add-on's server sends for a file, null for an extension it refuses. */
    fun mimeType(file: String): String? = MIME_TYPES[extension(file)]

    /** Lowercase extension of [file] (`opus`). */
    fun extension(file: String): String = file.substringAfterLast('.', "").lowercase()
}
