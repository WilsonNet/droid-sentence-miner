package io.github.wilsonnet.droidsentenceminer.remote.asbplayer

import android.graphics.BitmapFactory
import io.github.wilsonnet.droidsentenceminer.anki.AnkiResult
import io.github.wilsonnet.droidsentenceminer.anki.CardEdits
import io.github.wilsonnet.droidsentenceminer.anki.CardFields
import io.github.wilsonnet.droidsentenceminer.anki.CardMiner
import io.github.wilsonnet.droidsentenceminer.audio.M4aEncoder
import io.github.wilsonnet.droidsentenceminer.dict.TermLookup
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Cards from the remote: this device's usual card in Anki, with the line's audio and the picture
 * recorded by asbplayer on the computer (streaming apps on Android allow neither).
 */
class AsbplayerCardMiner(
    private val remote: AsbplayerRemote,
    private val miner: CardMiner,
    private val clipAudio: AsbClipAudio,
) {
    private val mutableNotice = MutableStateFlow<String?>(null)

    // The line whose audio wasn't recorded last time: trying it again adds the card as it is.
    private var failedLine: AsbLine? = null

    /** Why the last card has no audio or picture; null when it has everything. */
    val notice: StateFlow<String?> = mutableNotice.asStateFlow()

    /** Forgets [notice] once shown. */
    fun clearNotice() {
        mutableNotice.value = null
    }

    /**
     * Where a card comes from.
     *
     * @property line the line to record.
     * @property returnToMs where the video goes back to after the recording; negative stays there.
     */
    data class Source(val line: AsbLine, val returnToMs: Long)

    /**
     * Mines [word] from [source]. Without the
     * line's audio no card is added the first time (Anki would refuse it later as a duplicate).
     */
    suspend fun mine(
        word: String,
        sentence: String,
        source: Source,
        details: TermLookup.LookupDetails?,
        edits: CardEdits?,
    ): AnkiResult<String> {
        val fields = miner.cardFields()
        val kinds =
            buildList {
                if (CardFields.AUDIO in fields) add(AUDIO)
                if (CardFields.IMAGE in fields) add("image")
            }
        val capture = if (kinds.isEmpty()) null else remote.capture(line = source.line, kinds = kinds, returnToMs = source.returnToMs)
        val audio = capture?.let(::encoded)?.let { clipAudio.leveled(it) }
        val isAudioLost = AUDIO in kinds && audio == null && capture?.isDrmProtected != true
        if (isAudioLost && failedLine != source.line) {
            failedLine = source.line
            return AnkiResult.Error(NOT_RECORDED)
        }
        failedLine = null
        val image = capture?.image?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
        val result =
            miner.mine(
                word = word,
                sentence = edits?.sentence ?: sentence,
                image = edits?.image ?: image,
                details = details,
                audio = audio,
            )
        if (result is AnkiResult.Success) {
            mutableNotice.value = missing(kinds = kinds, capture = capture, hasAudio = audio != null, hasImage = image != null)
        }
        return result
    }

    private fun encoded(capture: AsbCapture): M4aEncoder.EncodedAudio? {
        val type = if (capture.audioExtension == "mp3") "audio/mpeg" else "audio/${capture.audioExtension}"
        return capture.audio?.let {
            M4aEncoder.EncodedAudio(bytes = it, extension = capture.audioExtension, mimeType = type)
        }
    }

    private fun missing(kinds: List<String>, capture: AsbCapture?, hasAudio: Boolean, hasImage: Boolean): String? {
        val isAudioMissing = AUDIO in kinds && !hasAudio
        val isImageMissing = "image" in kinds && !hasImage
        return when {
            isAudioMissing && capture?.isDrmProtected == true -> "Card added without audio: the browser doesn't let this video be recorded."
            isAudioMissing -> "Card added without audio."
            isImageMissing -> "Card added without a picture."
            else -> null
        }
    }

    private companion object {
        const val AUDIO = "audio"
        const val NOT_RECORDED =
            "asbplayer recorded no audio. On the computer, click its toolbar icon once on the video's tab, then add the card again. " +
                "A second try without audio adds the card anyway."
    }
}
