package io.github.wilsonnet.droidsentenceminer.remote.player

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonClassDiscriminator

/** What the player page on the computer tells (`web-player/src/link.ts`). */
@OptIn(ExperimentalSerializationApi::class)
@JsonClassDiscriminator("event")
@Serializable
sealed interface PlayerReport {
    /**
     * The open folder or files, [index] is the one playing.
     *
     * @property index the one playing, -1 for none.
     * @property items its videos, in order.
     */
    @Serializable
    @SerialName("playlist")
    data class Playlist(val index: Int, val items: List<Item>) : PlayerReport

    /**
     * A video of the playlist: its subfolder, what to show and its file name.
     *
     * @property folder its subfolder, empty at the top.
     * @property label what to show.
     * @property name its file name.
     */
    @Serializable
    data class Item(val folder: String, val label: String, val name: String)

    /**
     * A video opened, with these audio tracks.
     *
     * @property name its file name.
     * @property audio its audio tracks.
     * @property audioIndex the one heard.
     */
    @Serializable
    @SerialName("video")
    data class Video(val name: String, val audio: List<Audio>, val audioIndex: Int) : PlayerReport

    /**
     * An audio track's language code and name.
     *
     * @property language ISO 639 code, `und` when unknown.
     * @property name what the file calls it, may be empty.
     */
    @Serializable
    data class Audio(val language: String, val name: String)

    /**
     * Where the video is; sent on every change, and every second while it plays.
     *
     * @property positionMs where it is.
     * @property durationMs its length.
     * @property isPaused it stands still.
     * @property volume 0 to 1, 0 while muted.
     */
    @Serializable
    @SerialName("state")
    data class State(
        val positionMs: Long,
        val durationMs: Long,
        @SerialName("paused") val isPaused: Boolean,
        val volume: Float,
    ) : PlayerReport

    /**
     * A request that couldn't be answered.
     *
     * @property id the request.
     * @property message why.
     */
    @Serializable
    @SerialName("failed")
    data class Failed(val id: String, val message: String) : PlayerReport

    /** Reading. */
    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** The report in [text], null when it isn't one. */
        fun parse(text: String): PlayerReport? {
            val report =
                try {
                    json.decodeFromString<PlayerReport>(text)
                } catch (_: SerializationException) {
                    null
                }
            return report
        }
    }
}

/** What the player page is asked to do. */
@OptIn(ExperimentalSerializationApi::class)
@JsonClassDiscriminator("cmd")
@Serializable
sealed interface PlayerCommand {
    /**
     * The study language's codes, to pick the audio track.
     *
     * @property languages ISO 639-1 and 639-2 codes.
     */
    @Serializable
    @SerialName("hello")
    data class Hello(val languages: List<String>) : PlayerCommand

    /** Plays. */
    @Serializable
    @SerialName("play")
    data object Play : PlayerCommand

    /** Pauses. */
    @Serializable
    @SerialName("pause")
    data object Pause : PlayerCommand

    /** Another page took over. */
    @Serializable
    @SerialName("replaced")
    data object Replaced : PlayerCommand

    /**
     * Jumps to a position.
     *
     * @property ms where to.
     */
    @Serializable
    @SerialName("seek")
    data class Seek(val ms: Long) : PlayerCommand

    /**
     * Plays another video of the playlist.
     *
     * @property index its place in the playlist.
     */
    @Serializable
    @SerialName("open")
    data class Open(val index: Int) : PlayerCommand

    /**
     * Switches the audio track.
     *
     * @property index the track.
     */
    @Serializable
    @SerialName("audio")
    data class Audio(val index: Int) : PlayerCommand

    /**
     * Sets the volume, 0 to 1.
     *
     * @property value 0 to 1.
     */
    @Serializable
    @SerialName("volume")
    data class Volume(val value: Float) : PlayerCommand

    /**
     * The lines to show over [video].
     *
     * @property video its file name, so lines for the previous one are dropped.
     * @property cues the lines, by start.
     */
    @Serializable
    @SerialName("subtitles")
    data class Subtitles(val video: String, val cues: List<Line>) : PlayerCommand

    /**
     * One line.
     *
     * @property start in milliseconds.
     * @property end in milliseconds.
     * @property text with its line breaks.
     */
    @Serializable
    data class Line(val start: Long, val end: Long, val text: String)

    /**
     * Shows or hides them.
     *
     * @property isShown whether they are drawn.
     */
    @Serializable
    @SerialName("showSubtitles")
    data class ShowSubtitles(@SerialName("shown") val isShown: Boolean) : PlayerCommand

    /**
     * Asks for the audio between two positions.
     *
     * @property id names the answer.
     * @property fromMs its start.
     * @property toMs its end.
     */
    @Serializable
    @SerialName("clip")
    data class Clip(val id: String, val fromMs: Long, val toMs: Long) : PlayerCommand

    /**
     * Asks for the whole audio track.
     *
     * @property id names the answer.
     */
    @Serializable
    @SerialName("episodeAudio")
    data class EpisodeAudio(val id: String) : PlayerCommand

    /**
     * Asks for the picture at a position.
     *
     * @property id names the answer.
     * @property atMs the moment.
     */
    @Serializable
    @SerialName("frame")
    data class Frame(val id: String, val atMs: Long) : PlayerCommand

    /** Writing. */
    companion object {
        /** [command] as the page reads it. */
        fun write(command: PlayerCommand): String = Json.encodeToString<PlayerCommand>(command)
    }
}
