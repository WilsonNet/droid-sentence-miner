package io.github.wilsonnet.droidsentenceminer.anki

import android.util.Log
import io.github.wilsonnet.droidsentenceminer.dict.TermLookup
import io.github.wilsonnet.droidsentenceminer.lang.Languages
import io.github.wilsonnet.droidsentenceminer.localaudio.LocalAudio
import io.github.wilsonnet.droidsentenceminer.localaudio.LocalAudioClip
import io.github.wilsonnet.droidsentenceminer.localaudio.read
import java.io.IOException

/**
 * One recording of a headword.
 *
 * @property name its source and, when the source says so, its pitch (`nhk16 ク＼マ [1]`).
 * @property load reads the audio; null when it can't be read.
 */
data class Recording(val name: String, val load: suspend () -> WordAudio.Clip?)

/**
 * A headword's recordings, for the popup's speaker and for cards: the local audio collection
 * (Settings → Advanced) first, then the custom URL and the study language's online sources.
 */
class Pronunciation(
    private val localAudio: LocalAudio?,
    private val online: WordAudio,
    private val customUrl: suspend () -> String,
) {
    /** The recording a card gets: the first one for [details]' headword ([word] when it has no entry), or null. */
    suspend fun forCard(word: String, details: TermLookup.LookupDetails): WordAudio.Clip? {
        val start = System.nanoTime()
        val expression = expression(word = word, details = details)
        val local = readLocal { localAudio?.clipFor(term = expression, reading = localReading(details)) }
        val clip = local?.toClip() ?: fetch(word = word, details = details)
        Log.w(TAG, "word audio: ${(System.nanoTime() - start) / NANOS_PER_MS} ms (${clip?.source ?: "none"})")
        return clip
    }

    /**
     * Every recording the popup offers for [details]' headword and reading: all of the local
     * collection's (words with two pitches, several speakers), or the first online one.
     */
    suspend fun recordings(word: String, details: TermLookup.LookupDetails): List<Recording> {
        val expression = expression(word = word, details = details)
        val hits = readLocal { localAudio?.recordings(term = expression, reading = localReading(details)) }.orEmpty()
        val names = numbered(hits.map { it.name })
        val local =
            hits.zip(names) { hit, name ->
                Recording(name = name, load = { readLocal { localAudio?.run { library.read(hit) } }?.toClip() })
            }
        return local.ifEmpty { listOfNotNull(onlineRecording(word = word, details = details)) }
    }

    private suspend fun onlineRecording(word: String, details: TermLookup.LookupDetails): Recording? =
        fetch(word = word, details = details)?.let { clip -> Recording(name = clip.source, load = { clip }) }

    private suspend fun fetch(word: String, details: TermLookup.LookupDetails): WordAudio.Clip? {
        val expression = expression(word = word, details = details)
        return online.fetch(term = expression, reading = details.reading.orEmpty(), customUrl = customUrl())
    }

    private fun expression(word: String, details: TermLookup.LookupDetails): String = details.baseForm.ifBlank { word }

    // Languages whose "reading" is IPA match local audio by the word alone.
    private fun localReading(details: TermLookup.LookupDetails): String? =
        details.reading.takeUnless { Languages.current.hasIpaReading }

    // The collection is a folder the user can move or edit: an unreadable one counts as empty.
    private suspend fun <T> readLocal(read: suspend () -> T?): T? {
        val result =
            try {
                read()
            } catch (e: IOException) {
                Log.w(TAG, "local audio: $e")
                null
            }
        return result
    }

    private fun LocalAudioClip.toClip() = WordAudio.Clip(bytes = bytes, extension = extension, source = "local")

    /** Naming of recordings. */
    companion object {
        private const val TAG = "DSM-Mine"
        private const val NANOS_PER_MS = 1_000_000

        /** [names] with repeats told apart: `jpod`, `jpod 2`. */
        fun numbered(names: List<String>): List<String> {
            val seen = HashMap<String, Int>()
            return names.map { name ->
                val count = (seen[name] ?: 0) + 1
                seen[name] = count
                if (count == 1) name else "$name $count"
            }
        }
    }
}
