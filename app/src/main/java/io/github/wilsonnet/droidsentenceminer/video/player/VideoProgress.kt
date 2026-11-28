package io.github.wilsonnet.droidsentenceminer.video.player

import android.content.Context
import androidx.core.content.edit

/**
 * Resume positions of files opened from other apps (keyed by URI); library videos also store
 * theirs in the library row.
 */
object VideoProgress {
    private const val FILE = "video_progress"
    private const val MAX_ENTRIES = 200

    /** Saves [session]'s position. */
    fun save(context: Context, session: VideoSession) {
        val state = session.player.state.value
        if (!state.isLoaded) return
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        prefs.edit {
            if (prefs.all.size > MAX_ENTRIES) clear()
            putLong(session.source.uri.toString(), state.positionMs)
        }
    }

    /** The saved position of [uri], 0 when none. */
    fun positionOf(context: Context, uri: String): Long =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getLong(uri, 0)
}
