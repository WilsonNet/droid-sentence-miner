package io.github.wilsonnet.droidsentenceminer.localaudio

import android.database.sqlite.SQLiteDatabase
import java.io.File

/**
 * A source as the index holds it.
 *
 * @property id the `source` column value.
 * @property entries its number of rows.
 */
internal data class IndexedSource(val id: String, val entries: Int)

/** The copied `entries.db` of a collection, read-only. Blocking calls. */
internal class LocalAudioIndex(file: File) {
    private val db: SQLiteDatabase = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY)

    /**
     * The sources in the index, in the order the add-on indexed them (lowest row id first): it
     * builds `entries.db` one source at a time in its configured priority order.
     */
    fun sources(): List<IndexedSource> {
        val sources = mutableListOf<IndexedSource>()
        db.rawQuery(SOURCES_SQL, null).use { cursor ->
            while (cursor.moveToNext()) sources += IndexedSource(id = cursor.getString(0), entries = cursor.getInt(1))
        }
        return sources
    }

    /** Every recording of [term] read [reading] in [sources], in the add-on's order. */
    fun query(term: String, reading: String?, sources: List<LocalAudioSource>): List<LocalAudioHit> {
        val (sql, args) = LocalAudioSources.query(expression = term, reading = reading, sources = sources)
        val byId = sources.associateBy { it.id }
        val hits = mutableListOf<LocalAudioHit>()
        db.rawQuery(sql, args.toTypedArray()).use { cursor ->
            while (cursor.moveToNext()) {
                val source = byId[cursor.getString(0)] ?: continue
                val display = if (cursor.isNull(1)) null else cursor.getString(1)
                hits += LocalAudioHit(source = source, name = LocalAudioSources.displayName(source, display), file = cursor.getString(2))
            }
        }
        return hits
    }

    /** Closes the database. */
    fun close() {
        db.close()
    }

    private companion object {
        const val SOURCES_SQL = "SELECT source, COUNT(*), MIN(id) AS first FROM entries GROUP BY source ORDER BY first"
    }
}
