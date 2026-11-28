package io.github.wilsonnet.droidsentenceminer.video.library

/** Pure rules for picked files: what a file is, where it lives, and which subtitle belongs to which video. */
object VideoFiles {
    private val videoExtensions =
        setOf("mkv", "mp4", "m4v", "webm", "avi", "mov", "ts", "m2ts", "mts", "3gp", "flv", "wmv", "mpg", "mpeg", "ogv")
    private val subtitleExtensions = setOf("srt", "ass", "ssa", "vtt")

    // Tags between the stem and the extension that don't name the episode (".ja.srt", ".jpn.forced.ass").
    private val japaneseTags = setOf("ja", "jp", "jpn", "japanese")
    private val otherTags = setOf("forced", "sdh", "cc", "default", "full", "signs", "tv", "broadcast")
    private val languageTag = Regex("""[a-z]{2,3}(-[a-z]{2,4})?""")
    private const val MAX_TAGS = 3
    private const val MAX_NAME_LENGTH = 120

    // Providers that serve files from this device: linked in place, never copied.
    private val localAuthorities =
        setOf(
            "com.android.externalstorage.documents",
            "com.android.providers.media.documents",
            "com.android.providers.downloads.documents",
            "media",
        )

    /** What a picked document is. */
    enum class Kind {
        /** A video container. */
        VIDEO,

        /** A text subtitle file. */
        SUBTITLE,

        /** Anything else (skipped). */
        OTHER,
    }

    /**
     * A picked document.
     *
     * @param T the platform handle (a `Uri` in the app, a String in tests).
     * @property handle the platform handle.
     * @property name display name.
     */
    data class Picked<T>(val handle: T, val name: String)

    /**
     * The result of pairing a pick.
     *
     * @param T the platform handle type.
     * @property videos each picked video with its matched subtitle, or null.
     * @property strays subtitles that matched no picked video (to match against the library).
     */
    data class Pairing<T>(val videos: List<Pair<Picked<T>, Picked<T>?>>, val strays: List<Picked<T>>)

    /** Classifies a document by its [name]'s extension, then by its [mimeType]. */
    fun kindOf(name: String, mimeType: String?): Kind {
        val ext = name.substringAfterLast('.', missingDelimiterValue = "").lowercase()
        val mime = mimeType.orEmpty().lowercase()
        val kind =
            when {
                ext in videoExtensions -> Kind.VIDEO
                ext in subtitleExtensions -> Kind.SUBTITLE
                mime.startsWith("video/") || mime == "application/x-matroska" -> Kind.VIDEO
                mime == "application/x-subrip" || mime == "text/vtt" || mime == "text/x-ssa" -> Kind.SUBTITLE
                else -> Kind.OTHER
            }
        return kind
    }

    /** True when the provider [authority] serves files stored on this device (link in place, no copy). */
    fun isLocalProvider(authority: String?): Boolean = authority != null && authority in localAuthorities

    /** Lowercased file name without its extension. */
    fun stemOf(name: String): String = name.substringBeforeLast('.').trim().lowercase()

    /**
     * Stems a subtitle may match, most specific first: "Show - 24.ja.forced.srt" →
     * ["show - 24.ja.forced", "show - 24.ja", "show - 24"].
     */
    fun subtitleStems(name: String): List<String> {
        val stems = mutableListOf(stemOf(name))
        var current = stems.first()
        repeat(MAX_TAGS) {
            val tag = current.substringAfterLast('.', missingDelimiterValue = "")
            val isTag = tag.isNotEmpty() && (tag in otherTags || tag in japaneseTags || languageTag.matches(tag))
            if (isTag) {
                current = current.substringBeforeLast('.').trim()
                stems += current
            }
        }
        return stems.distinct()
    }

    /** Preference among subtitles of the same video: Japanese tag, then untagged, then any other language. */
    fun subtitleRank(name: String): Int {
        val tags = subtitleStems(name).let { stems -> stems.first().removePrefix(stems.last()) }.split('.')
        val rank =
            when {
                tags.any { it in japaneseTags } -> 0
                tags.all { it.isEmpty() || it in otherTags } -> 1
                else -> 2
            }
        return rank
    }

    /**
     * Pairs picked [videos] with picked [subtitles] by file stem (case-insensitive, language tags
     * ignored). One video and one subtitle that match nothing are paired anyway: that pick is
     * unambiguous.
     */
    fun <T> pair(videos: List<Picked<T>>, subtitles: List<Picked<T>>): Pairing<T> {
        val byStem = videos.associateBy { stemOf(it.name) }
        val matched = mutableMapOf<String, Picked<T>>()
        val strays = mutableListOf<Picked<T>>()
        for (sub in subtitles.sortedBy { subtitleRank(it.name) }) {
            val stem = subtitleStems(sub.name).firstOrNull { it in byStem }
            // Sorted by preference: a later subtitle of an already matched video is dropped.
            if (stem == null) {
                strays += sub
            } else if (stem !in matched) {
                matched[stem] = sub
            }
        }
        val isLonePair = videos.size == 1 && matched.isEmpty() && strays.size == 1
        val pairs =
            videos.map { video ->
                val sub = if (isLonePair) strays.first() else matched[stemOf(video.name)]
                video to sub
            }
        return Pairing(videos = pairs, strays = if (isLonePair) emptyList() else strays)
    }

    /** The library video whose original file name matches the stray subtitle [name], or null. */
    fun matchLibrary(name: String, library: List<VideoEntity>): VideoEntity? {
        val stems = subtitleStems(name)
        val byStem = library.filter { it.sourceName.isNotEmpty() }.associateBy { stemOf(it.sourceName) }
        val stem = stems.firstOrNull { it in byStem }
        return stem?.let { byStem[it] }
    }

    /** A file-system-safe version of [name] (keeps Japanese, drops path separators and control characters). */
    fun safeFileName(name: String): String {
        val cleaned = name.replace(Regex("""[\\/:*?"<>|\p{Cntrl}]"""), "_").trim().trimStart('.')
        return cleaned.ifEmpty { "file" }.take(MAX_NAME_LENGTH)
    }
}
