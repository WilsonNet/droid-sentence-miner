package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.wilsonnet.droidsentenceminer.video.jimaku.JimakuClient
import io.github.wilsonnet.droidsentenceminer.video.jimaku.JimakuEntry
import io.github.wilsonnet.droidsentenceminer.video.jimaku.JimakuException
import io.github.wilsonnet.droidsentenceminer.video.jimaku.JimakuFile
import io.github.wilsonnet.droidsentenceminer.video.jimaku.JimakuFiles
import io.github.wilsonnet.droidsentenceminer.video.jimaku.JimakuPrefs
import io.github.wilsonnet.droidsentenceminer.video.jimaku.JimakuProblem
import io.github.wilsonnet.droidsentenceminer.video.jimaku.JimakuQuery
import io.github.wilsonnet.droidsentenceminer.video.jimaku.JimakuSubtitle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Search results, for composables (a `List` parameter is unstable).
 *
 * @property items The entries in Jimaku's order.
 */
@Immutable
data class JimakuEntries(val items: List<JimakuEntry>)

/**
 * An entry's files, for composables.
 *
 * @property items The files, by name.
 */
@Immutable
data class JimakuFileList(val items: List<JimakuFile>)

/**
 * Subtitle files of one download (an archive can hold several), for composables.
 *
 * @property items The subtitles, by name.
 */
@Immutable
data class JimakuSubtitles(val items: List<JimakuSubtitle>)

/**
 * What the Jimaku sheet shows and does: search → entry → its files (narrowed to the episode) →
 * download, with one failure and one loading label at a time. Requests run on [scope]; a new one
 * cancels the one in flight.
 *
 * @param query The starting search text and episode.
 * @param isAnime The starting anime/live-action choice.
 * @param prefs Key and anime choice storage.
 * @param client Jimaku's API.
 * @param scope Where requests run (the sheet's composition scope).
 * @param onPicked Gets the chosen subtitle file.
 */
@Stable
class JimakuSheetState(
    query: JimakuQuery,
    isAnime: Boolean,
    private val prefs: JimakuPrefs,
    private val client: JimakuClient,
    private val scope: CoroutineScope,
    private val onPicked: (JimakuSubtitle) -> Unit,
) {
    /** The search field. */
    var text by mutableStateOf(query.text)

    /** The episode field, as typed (digits only). */
    var episodeText by mutableStateOf(query.episode?.toString().orEmpty())

    /** Anime (true) or live action (false). */
    var isAnime by mutableStateOf(isAnime)
        private set

    /** The saved API key; null until it is read. */
    var apiKey by mutableStateOf<String?>(null)
        private set

    /** Last search's results; null before the first search. */
    var entries by mutableStateOf<JimakuEntries?>(null)
        private set

    /** The entry whose files are shown; null on the results list. */
    var entry by mutableStateOf<JimakuEntry?>(null)
        private set

    /** The opened entry's files, all of them. */
    var files by mutableStateOf(JimakuFileList(emptyList()))
        private set

    /** Several subtitles came out of one archive: the user picks one. */
    var choices by mutableStateOf<JimakuSubtitles?>(null)
        private set

    /** Show every file of the entry, not only the episode's. */
    var isShowingAllFiles by mutableStateOf(false)

    /** What is loading ("Searching…"), null when idle. */
    var loading by mutableStateOf<String?>(null)
        private set

    /** The last failure, null when the last request worked. */
    var failure by mutableStateOf<JimakuException?>(null)
        private set

    /** The search text the shown results are for (for "no matches for …"). */
    var searchedText by mutableStateOf("")
        private set

    private var job: Job? = null
    private var lastRequest: (suspend () -> Unit)? = null
    private var lastLabel = ""
    private var generation = 0
    private var hasSearched = false

    /** Nothing loading and no failure shown. */
    val isIdle: Boolean get() = loading == null && failure == null

    /** The episode number typed, null when blank. */
    val episode: Int? get() = episodeText.toIntOrNull()

    /** The files to list: the episode's (and archives that may hold it), or all of them. */
    val shownFiles: JimakuFileList
        get() = if (isShowingAllFiles) files else JimakuFileList(JimakuFiles.forEpisode(files = files.items, episode = episode))

    /**
     * Takes the stored [key]. The first time there is one, runs the first search (as anime or live
     * action per [savedIsAnime]); a request refused for its key is sent again with the new one.
     */
    fun onKey(key: String, savedIsAnime: Boolean) {
        apiKey = key
        val isKeyFailure = failure?.problem == JimakuProblem.BAD_KEY || failure?.problem == JimakuProblem.NO_KEY
        if (key.isNotEmpty() && !hasSearched && text.isNotBlank()) {
            isAnime = savedIsAnime
            search()
        } else if (key.isNotEmpty() && isKeyFailure) {
            retry()
        }
    }

    /** Switches anime/live action and searches again. */
    fun chooseAnime(isAnime: Boolean) {
        this.isAnime = isAnime
        scope.launch { prefs.setAnime(isAnime) }
        search()
    }

    /** Searches [text]; with no result on the first search, tries the other kind (live-action shows). */
    fun search() {
        val isFirst = !hasSearched
        hasSearched = true
        entry = null
        choices = null
        run(label = "Searching Jimaku…") {
            val query = text.trim()
            var found = client.search(apiKey = apiKey.orEmpty(), query = query, isAnime = isAnime)
            if (found.isEmpty() && isFirst) {
                val other = client.search(apiKey = apiKey.orEmpty(), query = query, isAnime = !isAnime)
                if (other.isNotEmpty()) {
                    isAnime = !isAnime
                    found = other
                }
            }
            searchedText = query
            entries = JimakuEntries(found)
        }
    }

    /** Opens [entry]'s files. */
    fun open(entry: JimakuEntry) {
        this.entry = entry
        files = JimakuFileList(emptyList())
        isShowingAllFiles = false
        run(label = "Loading files…") {
            val list = client.files(apiKey = apiKey.orEmpty(), entryId = entry.id)
            files = JimakuFileList(list.sortedBy { it.name.lowercase() })
        }
    }

    /** Back from files (or a choice of subtitles) to the previous list. */
    fun back() {
        job?.cancel()
        loading = null
        failure = null
        val isChoosing = choices != null
        if (isChoosing) choices = null else entry = null
    }

    /** Downloads [file]; one subtitle goes straight to the player, several are offered. */
    fun download(file: JimakuFile) {
        run(label = "Downloading ${file.name}…") {
            val subtitles = client.download(apiKey = apiKey.orEmpty(), file = file, episode = episode)
            if (subtitles.size == 1) onPicked(subtitles.first()) else choices = JimakuSubtitles(subtitles)
        }
    }

    /** Uses [subtitle] from an archive. */
    fun pick(subtitle: JimakuSubtitle) {
        onPicked(subtitle)
    }

    /** Sends the failed request again. */
    fun retry() {
        val request = lastRequest
        if (request != null) run(label = lastLabel, request = request)
    }

    // A request cancelled by a newer one must not clear the newer one's loading label.
    private fun run(label: String, request: suspend () -> Unit) {
        job?.cancel()
        val token = ++generation
        lastRequest = request
        lastLabel = label
        failure = null
        loading = label
        job =
            scope.launch {
                try {
                    request()
                } catch (e: JimakuException) {
                    if (token == generation) failure = e
                } finally {
                    if (token == generation) loading = null
                }
            }
    }
}
