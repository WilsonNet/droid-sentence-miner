package io.github.wilsonnet.droidsentenceminer.video.jimaku

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A show or movie on Jimaku (`GET /api/entries/search`).
 *
 * @property id The entry's ID, for [JimakuClient.files].
 * @property name The romaji name.
 * @property japaneseName The name in kanji and kana, when known.
 * @property englishName The English name, when known.
 * @property anilistId The AniList ID, when the entry is linked to one.
 * @property tmdbId The TMDB ID (`tv:123`, `movie:123`), when linked.
 * @property lastModified RFC 3339 time of the newest file.
 * @property flags Anime, movie, adult… flags.
 */
@Immutable
@Serializable
data class JimakuEntry(
    val id: Long,
    val name: String,
    @SerialName("japanese_name") val japaneseName: String? = null,
    @SerialName("english_name") val englishName: String? = null,
    @SerialName("anilist_id") val anilistId: Long? = null,
    @SerialName("tmdb_id") val tmdbId: String? = null,
    @SerialName("last_modified") val lastModified: String = "",
    val flags: JimakuFlags = JimakuFlags(),
) {
    /** The name to show first: Japanese when there is one, else romaji. */
    val title: String get() = japaneseName?.takeIf { it.isNotBlank() } ?: name
}

/**
 * An entry's flags.
 *
 * @property isAnime The entry is an anime (live-action dramas and tokusatsu are not).
 * @property isMovie The entry is a movie (Jimaku ignores the episode filter for those).
 * @property isAdult Meant for adult audiences.
 * @property isExternal Mirrored from another source (e.g. kitsunekko).
 * @property isUnverified Not checked by Jimaku's editors yet.
 */
@Immutable
@Serializable
data class JimakuFlags(
    @SerialName("anime") val isAnime: Boolean = false,
    @SerialName("movie") val isMovie: Boolean = false,
    @SerialName("adult") val isAdult: Boolean = false,
    @SerialName("external") val isExternal: Boolean = false,
    @SerialName("unverified") val isUnverified: Boolean = false,
)

/**
 * A downloadable file of an entry (`GET /api/entries/{id}/files`): a subtitle or an archive of them.
 *
 * @property url Direct download URL.
 * @property name File name, e.g. `Show - 05.srt` or `Show 01-12.zip`.
 * @property size Size in bytes.
 * @property lastModified RFC 3339 time of the upload.
 */
@Immutable
@Serializable
data class JimakuFile(
    val url: String,
    val name: String,
    val size: Long = 0,
    @SerialName("last_modified") val lastModified: String = "",
)

/**
 * One subtitle file ready to use: downloaded as is or extracted from an archive.
 *
 * @property name The file's name (without the archive's folders).
 * @property bytes The raw file; decode it with the subtitle parser's charset sniffing.
 */
@Suppress("UseDataClass") // A data class's equals would compare the ByteArray by identity (ArrayInDataClass).
class JimakuSubtitle(val name: String, val bytes: ByteArray) {
    override fun toString(): String = "JimakuSubtitle($name, ${bytes.size} bytes)"
}

// Jimaku's error body: `{"error":"unauthorized","code":7}`.
@Serializable
internal data class JimakuApiError(val code: Int = 0, val error: String = "")

/** Why a Jimaku request failed, each with its own advice. */
enum class JimakuProblem {
    /** No API key saved yet. */
    NO_KEY,

    /** HTTP 401: the key was refused. */
    BAD_KEY,

    /** HTTP 429: too many requests; [JimakuException.retryAfterSeconds] says when to retry. */
    RATE_LIMITED,

    /** HTTP 404: the entry or file is gone. */
    NOT_FOUND,

    /** No connection to jimaku.cc (DNS, timeout, refused). */
    OFFLINE,

    /** Any other HTTP error or an unreadable answer. */
    SERVER,

    /** A .7z or .rar archive, which the app can't open. */
    UNSUPPORTED_ARCHIVE,

    /** The download (or the archive, for this episode) holds no subtitle file. */
    NO_SUBTITLES,

    /** The download is larger than the app accepts. */
    TOO_LARGE,
}

/**
 * A failed Jimaku request.
 *
 * @property problem What kind of failure, for the copy shown ([title], [advice]).
 * @param message Technical detail (Jimaku's own error text, the HTTP status), for logs.
 * @property retryAfterSeconds Seconds until a rate-limited request may be retried; 0 when unknown.
 * @property code The HTTP status, 0 when the failure wasn't one.
 * @param cause The underlying exception, if any.
 */
class JimakuException(
    val problem: JimakuProblem,
    message: String,
    val retryAfterSeconds: Int = 0,
    val code: Int = 0,
    cause: Throwable? = null,
) : Exception(message, cause) {
    /** A short headline for the failure. */
    val title: String
        get() =
            when (problem) {
                JimakuProblem.NO_KEY -> "Jimaku needs your API key"
                JimakuProblem.BAD_KEY -> "Jimaku refused the API key"
                JimakuProblem.RATE_LIMITED -> "Too many requests"
                JimakuProblem.NOT_FOUND -> "Not found on Jimaku"
                JimakuProblem.OFFLINE -> "Can't reach jimaku.cc"
                JimakuProblem.SERVER -> "Jimaku had a problem"
                JimakuProblem.UNSUPPORTED_ARCHIVE -> "Archive type not supported"
                JimakuProblem.NO_SUBTITLES -> "No subtitles in this file"
                JimakuProblem.TOO_LARGE -> "File too large"
            }

    /** What the user can do about it. */
    val advice: String
        get() =
            when (problem) {
                JimakuProblem.NO_KEY -> "Paste the free API key from your jimaku.cc account page."
                JimakuProblem.BAD_KEY -> "Copy the key again from your jimaku.cc account page and paste it here."
                JimakuProblem.RATE_LIMITED -> rateLimitAdvice()
                JimakuProblem.NOT_FOUND -> "It may have been removed. Search again."
                JimakuProblem.OFFLINE -> "Check your internet connection and try again."
                JimakuProblem.SERVER -> "Try again in a moment (${message.orEmpty()})."
                JimakuProblem.UNSUPPORTED_ARCHIVE -> "The app opens .zip archives and .srt, .ass and .vtt files: pick another file."
                JimakuProblem.NO_SUBTITLES -> "Pick another file, or show all files."
                JimakuProblem.TOO_LARGE -> "Pick a single episode's file instead of a big archive."
            }

    /** The same request may work if sent again (later). */
    val isRetryable: Boolean
        get() = problem == JimakuProblem.RATE_LIMITED || problem == JimakuProblem.OFFLINE || problem == JimakuProblem.SERVER

    private fun rateLimitAdvice(): String {
        val wait = if (retryAfterSeconds > 0) "retry in ${retryAfterSeconds}s" else "retry in a minute"
        return "Jimaku allows a few requests per minute: $wait."
    }
}
