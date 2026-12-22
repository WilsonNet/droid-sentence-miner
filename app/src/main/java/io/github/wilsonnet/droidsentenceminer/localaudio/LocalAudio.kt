package io.github.wilsonnet.droidsentenceminer.localaudio

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** The local audio feature: its settings, the collection and the Yomitan server, one per app. */
class LocalAudio(context: Context, private val scope: CoroutineScope) {
    private val serverState = MutableStateFlow(false)

    /** Settings → Advanced → Local audio. */
    val prefs: LocalAudioPrefs = LocalAudioPrefs(context)

    /** The picked collection. */
    val library: LocalAudioLibrary = LocalAudioLibrary(context, prefs)

    /** The add-on-compatible server for Yomitan. */
    val server: LocalAudioServer = LocalAudioServer(library, scope)

    /** The server is listening (false when its switch is off or port 5050 is taken). */
    val serving: StateFlow<Boolean> = serverState.asStateFlow()

    /** Loads the saved folder and runs the server while its switch is on. Call once, at app start. */
    fun start() {
        scope.launch {
            combine(prefs.folder, prefs.serverEnabled) { folder, isOn ->
                folder.uri != null && isOn
            }.collect { shouldServe ->
                if (shouldServe) {
                    library.ensureLoaded()
                    serverState.value = server.start()
                } else {
                    server.stop()
                    serverState.value = false
                }
            }
        }
    }

    /** Word audio for a card: the first recording of [term], or null when off, unset or not found. */
    suspend fun clipFor(term: String, reading: String?): LocalAudioClip? {
        val isOn = prefs.enabled.first() && prefs.folder.first().uri != null
        return if (isOn) library.firstClip(term = term, reading = reading) else null
    }

    /** Every recording of [term] to play in the popup, whether or not cards use the collection. */
    suspend fun recordings(term: String, reading: String?): List<LocalAudioHit> {
        val isPicked = prefs.folder.first().uri != null
        val hits = if (isPicked) library.lookup(term = term, reading = reading) else emptyList()
        return hits.distinctBy { it.source.id to it.file }
    }
}
