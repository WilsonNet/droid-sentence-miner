package io.github.wilsonnet.droidsentenceminer.video.library

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * One video in the library: a local document linked in place or a cloud file copied into app
 * storage.
 *
 * @property id auto-generated row id.
 * @property uri playable source: a `content://` document (linked in place) or a `file://` copy.
 * @property title display title (the file name without extension).
 * @property seriesTitle series the episode belongs to (from [EpisodeName]).
 * @property episode episode number, null when the name has none.
 * @property durationMs duration in ms, 0 when unknown.
 * @property positionMs last playback position in ms.
 * @property subtitlePath absolute path of the active subtitle file in app storage, or null.
 * @property subtitleName display name of the active subtitle file, or null.
 * @property lastPlayedAt epoch ms of the last playback, 0 when never played.
 * @property thumbnailPath absolute path of the JPEG thumbnail, or null.
 * @property sizeBytes file size in bytes, 0 when unknown.
 * @property addedAt epoch ms when the video was imported.
 * @property isWatched true once watched to the end (or marked by hand).
 * @property sourceName the picked document's display name (pairs later subtitle picks by stem).
 * @property sourceProvider the picked document's provider authority (`com.google.android.apps.docs.storage`, …).
 * @property isDownloaded true when [uri] is a copy in app storage that [VideoRepository.delete] removes.
 * @property subtitleSource where the active subtitle came from: [SUBTITLE_FILE], [SUBTITLE_JIMAKU] or [SUBTITLE_SYNCED].
 * @property subtitleSyncedAt epoch ms when the subtitle was last re-timed to the audio, or null.
 */
@Entity(tableName = "videos")
data class VideoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uri: String,
    val title: String,
    val seriesTitle: String,
    val episode: Int? = null,
    val durationMs: Long = 0,
    val positionMs: Long = 0,
    val subtitlePath: String? = null,
    val subtitleName: String? = null,
    val lastPlayedAt: Long = 0,
    val thumbnailPath: String? = null,
    val sizeBytes: Long = 0,
    val addedAt: Long,
    val isWatched: Boolean = false,
    val sourceName: String = "",
    val sourceProvider: String = "",
    val isDownloaded: Boolean = false,
    val subtitleSource: String? = null,
    val subtitleSyncedAt: Long? = null,
) {
    /** [subtitleSource] values. */
    companion object {
        /** A subtitle file the user picked. */
        const val SUBTITLE_FILE = "file"

        /** A subtitle downloaded from Jimaku. */
        const val SUBTITLE_JIMAKU = "jimaku"

        /** A subtitle re-timed to the video's audio. */
        const val SUBTITLE_SYNCED = "synced"
    }
}

/** Room DAO for the video library. */
@Dao
interface VideoDao {
    /** Emits every video, series then episode order. */
    @Query("SELECT * FROM videos ORDER BY seriesTitle COLLATE NOCASE, episode, title COLLATE NOCASE")
    fun observeAll(): Flow<List<VideoEntity>>

    /** Every video, same order as [observeAll]. */
    @Query("SELECT * FROM videos ORDER BY seriesTitle COLLATE NOCASE, episode, title COLLATE NOCASE")
    suspend fun getAll(): List<VideoEntity>

    /** One video by [id], or null. */
    @Query("SELECT * FROM videos WHERE id = :id")
    suspend fun get(id: Long): VideoEntity?

    /** The video linked to [uri], or null. */
    @Query("SELECT * FROM videos WHERE uri = :uri LIMIT 1")
    suspend fun findByUri(uri: String): VideoEntity?

    /** Inserts [video] and returns its id. */
    @Insert
    suspend fun insert(video: VideoEntity): Long

    /** Replaces the row of [video]. */
    @Update
    suspend fun update(video: VideoEntity)

    /** Deletes the row with [id]. */
    @Query("DELETE FROM videos WHERE id = :id")
    suspend fun delete(id: Long)
}

/** `video.db`, kept apart from `dict.db` (destructive migrations there would wipe the library). */
@Database(entities = [VideoEntity::class], version = 1, exportSchema = false)
abstract class VideoDatabase : RoomDatabase() {
    /** The library DAO. */
    abstract fun videoDao(): VideoDao

    /** Factory. */
    companion object {
        /** Opens or creates `video.db`. */
        fun build(context: Context): VideoDatabase {
            val builder = Room.databaseBuilder(context.applicationContext, VideoDatabase::class.java, "video.db")
            return builder.build()
        }
    }
}
