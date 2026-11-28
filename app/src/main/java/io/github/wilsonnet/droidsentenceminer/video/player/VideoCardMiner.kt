package io.github.wilsonnet.droidsentenceminer.video.player

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import io.github.wilsonnet.droidsentenceminer.anki.AnkiResult
import io.github.wilsonnet.droidsentenceminer.anki.CardEdits
import io.github.wilsonnet.droidsentenceminer.anki.CardFields
import io.github.wilsonnet.droidsentenceminer.anki.CardMiner
import io.github.wilsonnet.droidsentenceminer.audio.AudioSegment
import io.github.wilsonnet.droidsentenceminer.audio.M4aEncoder
import io.github.wilsonnet.droidsentenceminer.dict.TermLookup
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * subs2srs-style cards from the video player: the looked-up word with the subtitle line as the
 * sentence, the line's audio cut from the file and the paused frame as the picture.
 */
class VideoCardMiner(
    private val context: Context,
    private val miner: CardMiner,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    /**
     * Mines [word] from a subtitle line. [edits] from the card editor override sentence, audio
     * and picture; otherwise [clip] is cut (only when the note type has a sentence-audio field).
     */
    suspend fun mine(request: Request, details: TermLookup.LookupDetails?, edits: CardEdits?): AnkiResult<String> {
        val start = System.nanoTime()
        val fields = miner.cardFields()
        val segment =
            when {
                CardFields.AUDIO !in fields -> null
                edits != null -> edits.audio
                else -> request.clip()
            }
        val encoded = segment?.let { encode(it) }
        val image = if (CardFields.IMAGE in fields) edits?.image ?: request.frame else null
        val result =
            miner.mine(
                word = request.word,
                sentence = edits?.sentence ?: request.sentence,
                image = image,
                details = details,
                audio = encoded,
            )
        if (Log.isLoggable(TAG, Log.INFO)) {
            Log.i(
                TAG,
                "「${request.word}」 ${(System.nanoTime() - start) / NANOS_PER_MS} ms (${segment?.durationMs ?: 0} ms audio) → $result",
            )
        }
        return result
    }

    private suspend fun encode(segment: AudioSegment): M4aEncoder.EncodedAudio? {
        val encoded =
            withContext(io) {
                val file = File(context.cacheDir, "video-clip-${System.nanoTime()}.m4a")
                try {
                    M4aEncoder.encode(segment, file)
                } finally {
                    file.delete()
                    File(file.parentFile, file.nameWithoutExtension + ".wav").delete()
                }
            }
        return encoded
    }

    /**
     * One mining request.
     *
     * @property word the looked-up word as written in the line.
     * @property sentence the line, cleaned for the card.
     * @property frame the paused video frame, if grabbed.
     * @property clip cuts the line's audio from the file.
     */
    @Suppress("UseDataClass") // Holds a suspend lambda; value equality and copy() would mean nothing here.
    class Request(val word: String, val sentence: String, val frame: Bitmap?, val clip: suspend () -> AudioSegment?)

    private companion object {
        const val TAG = "DSM-VideoMine"
        const val NANOS_PER_MS = 1_000_000L
    }
}
