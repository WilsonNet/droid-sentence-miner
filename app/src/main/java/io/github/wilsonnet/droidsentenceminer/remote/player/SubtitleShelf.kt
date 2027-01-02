package io.github.wilsonnet.droidsentenceminer.remote.player

import io.github.wilsonnet.droidsentenceminer.video.subs.SrtWriter
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleCue
import io.github.wilsonnet.droidsentenceminer.video.subs.SubtitleParser
import java.io.File
import java.security.MessageDigest
import java.util.Locale

/**
 * The lines given to each video of the computer, as last synced, so an episode opened again has them.
 * The video itself isn't here: its file name is the key.
 */
class SubtitleShelf(private val folder: File) {
    /** The lines of [video], empty when it has none. */
    fun read(video: String): List<SubtitleCue> {
        val file = fileOf(video)
        val text = if (file.exists()) file.readText() else ""
        return if (text.isEmpty()) emptyList() else SubtitleParser.parse(content = text, fileName = file.name).cues
    }

    /** Keeps [cues] for [video], and forgets the videos not opened for longest. */
    fun write(video: String, cues: List<SubtitleCue>) {
        folder.mkdirs()
        fileOf(video).writeText(SrtWriter.write(cues))
        val files = folder.listFiles().orEmpty().sortedByDescending { it.lastModified() }
        files.drop(MAX_VIDEOS).forEach { it.delete() }
    }

    private fun fileOf(video: String): File {
        val digest = MessageDigest.getInstance("SHA-256").digest(video.toByteArray())
        return File(folder, digest.take(NAME_BYTES).joinToString("") { "%02x".format(Locale.ROOT, it) } + ".srt")
    }

    private companion object {
        const val MAX_VIDEOS = 300
        const val NAME_BYTES = 12
    }
}
