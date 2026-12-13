package io.github.wilsonnet.droidsentenceminer.localaudio

import android.content.ContentResolver
import android.database.Cursor
import android.net.Uri
import android.provider.DocumentsContract
import java.io.File
import java.io.IOException
import java.io.InputStream

/**
 * A document in a picked tree.
 *
 * @property id its document id.
 * @property size its size in bytes.
 * @property modified when it last changed (ms).
 */
internal data class TreeDoc(val id: String, val size: Long, val modified: Long)

/** A folder picked with `ACTION_OPEN_DOCUMENT_TREE`, read through the Storage Access Framework. Blocking calls. */
internal class LocalAudioTree(private val resolver: ContentResolver, val uri: Uri) {
    private val columns =
        arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )

    /** The picked folder's own document id. */
    val rootId: String = DocumentsContract.getTreeDocumentId(uri)

    /** The folder as the user named it: `primary:local-audio` → `local-audio`. */
    val label: String get() = rootId.substringAfter(':').ifBlank { "Internal storage" }

    /** One directory's entries by name. */
    fun list(parentId: String): Map<String, TreeDoc> {
        val docs = mutableMapOf<String, TreeDoc>()
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(uri, parentId)
        val isListed =
            resolver.query(children, columns, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    docs[cursor.getString(COLUMN_NAME)] = docAt(cursor)
                }
                true
            }
        if (isListed != true) throw IOException("The folder can't be opened. Pick it again.")
        return docs
    }

    /** The folder at [path] (`a/b`) below a directory whose entries are [children], or null. */
    fun folderId(children: Map<String, TreeDoc>, path: String): String? {
        val parts = path.split('/').filter(String::isNotEmpty)
        var level = children
        var id: String? = null
        for ((index, part) in parts.withIndex()) {
            id = level[part]?.id ?: return null
            if (index < parts.lastIndex) level = list(id)
        }
        return id
    }

    /**
     * The document of [relative] inside the folder [folderId]. The phone's own storage names a child
     * `<parent id>/<name>`, so it is found without listing a 130 000-entry folder; other providers
     * are walked one level at a time.
     */
    fun fileId(folderId: String, relative: String): String? {
        val isPathStyle = uri.authority == EXTERNAL_STORAGE && folderId.contains(':')
        return if (isPathStyle) "$folderId/$relative" else walk(folderId, relative)
    }

    /** Opens a document for reading, null when it isn't there. */
    @Suppress("MissingUseCall") // The caller reads and closes the stream.
    fun open(id: String): InputStream? {
        val document = DocumentsContract.buildDocumentUriUsingTree(uri, id)
        return runCatching { resolver.openInputStream(document) }.getOrNull()
    }

    /** A small text document, null when unreadable. */
    fun readText(id: String): String? = runCatching { open(id)?.use { it.readBytes().decodeToString() } }.getOrNull()

    /** Copies [doc] to [target] unless [stamp] shows it is unchanged since the last copy. */
    fun copy(doc: TreeDoc, target: File, stamp: File) {
        val signature = "$uri|${doc.id}|${doc.size}|${doc.modified}"
        val isFresh = target.isFile && stamp.isFile && stamp.readText() == signature
        if (!isFresh) {
            target.parentFile?.mkdirs()
            val partial = File(target.path + ".part")
            val copied = open(doc.id)?.use { input -> write(input = input, file = partial) }
            if (copied == null) throw IOException("${target.name} can't be read.")
            if (!partial.renameTo(target)) throw IOException("${target.name} can't be stored.")
            stamp.writeText(signature)
        }
    }

    private fun docAt(cursor: Cursor): TreeDoc {
        val size = cursor.getLong(COLUMN_SIZE)
        return TreeDoc(id = cursor.getString(0), size = size, modified = cursor.getLong(COLUMN_MODIFIED))
    }

    private fun write(input: InputStream, file: File): Long {
        val bytes = file.outputStream().use { output -> input.copyTo(output, COPY_BUFFER) }
        return bytes
    }

    private fun walk(folderId: String, relative: String): String? {
        var id: String? = folderId
        for (part in relative.split('/')) {
            val parent = id ?: return null
            id = runCatching { list(parent)[part]?.id }.getOrNull()
        }
        return id
    }

    private companion object {
        const val EXTERNAL_STORAGE = "com.android.externalstorage.documents"
        const val COLUMN_NAME = 1
        const val COLUMN_SIZE = 2
        const val COLUMN_MODIFIED = 3
        const val COPY_BUFFER = 1 shl 16
    }
}
