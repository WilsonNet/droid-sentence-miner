package io.github.wilsonnet.droidsentenceminer.remote.asbplayer

import androidx.compose.runtime.Immutable

/**
 * What to call a video on screen.
 *
 * @property title the show or file.
 * @property detail the site and subtitle track, empty when there is nothing to add.
 */
@Immutable
data class AsbName(val title: String, val detail: String) {
    /** Reads names out of what asbplayer sends. */
    companion object {
        // asbplayer names a streaming site's track "<video> - <language code> - <track>.<format>".
        private val STREAMED = Regex("""^(.+) - [a-z]{2,3}(?:-[A-Za-z0-9]+)* - (.+)\.\w+$""")

        /**
         * The name of [media] with the track [number] showing. A tab's title is often only the site's name
         * ("Netflix"), so the video's name comes from the track's file name when it holds one.
         */
        fun from(media: AsbMedia, number: Int?): AsbName {
            val track = media.tracks.firstOrNull { it.number == number } ?: media.tracks.firstOrNull()
            val file = track?.name.orEmpty()
            val match = STREAMED.find(file)
            val name =
                if (match == null) {
                    AsbName(title = media.title, detail = file)
                } else {
                    val (video, language) = match.destructured
                    // A tab title that already names the video adds nothing beside it.
                    val site = media.title.takeUnless { it.isBlank() || video in it }
                    AsbName(title = video, detail = listOfNotNull(site, language).joinToString(" · "))
                }
            return name
        }
    }
}
