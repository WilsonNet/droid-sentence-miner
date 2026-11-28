package io.github.wilsonnet.droidsentenceminer.video.jimaku

import io.github.wilsonnet.droidsentenceminer.video.library.EpisodeName

/**
 * What to search Jimaku for, derived from the library's series title and the video's file name.
 *
 * @property text The search text: the series title, else the series read from the file name.
 * @property episode The episode to narrow files to, read from the file name; null when it has none.
 */
data class JimakuQuery(val text: String, val episode: Int?) {
    /** Builds queries. */
    companion object {
        /** The query for a video titled [seriesTitle] (may be blank) stored as [fileName]. */
        fun from(seriesTitle: String, fileName: String): JimakuQuery {
            val parsed = EpisodeName.parse(fileName)
            val stem = fileName.substringAfterLast('/').substringBeforeLast('.')
            val text =
                seriesTitle
                    .trim()
                    .ifEmpty { parsed.series }
                    .ifEmpty { stem.trim() }
            return JimakuQuery(text = text, episode = parsed.episode)
        }
    }
}
