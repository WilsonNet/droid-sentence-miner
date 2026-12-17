package io.github.wilsonnet.droidsentenceminer.ebook

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.room.withTransaction
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipFile

/**
 * The ebook library: imports EPUB/HTMLZ files into `files/ebooks/<uuid>/book/`, keeps a cover
 * thumbnail beside them, and stores progress and reading statistics in [EbookDatabase].
 */
class EbookLibrary private constructor(
    private val context: Context,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    /** The library database. */
    val db: EbookDatabase = EbookDatabase.build(context)
    private val imports = MutableStateFlow(ImportState())
    private val importLock = Mutex()

    /** The running import batch, for the library's progress line. */
    val importState: StateFlow<ImportState> = imports.asStateFlow()

    /**
     * Progress of an import batch.
     *
     * @property isRunning whether files are still being imported.
     * @property current the file being imported, 1-based.
     * @property total files in the batch.
     * @property name the current file's name.
     * @property summary what the finished batch did, null while running.
     * @property failures one line per file that could not be imported.
     */
    data class ImportState(
        val isRunning: Boolean = false,
        val current: Int = 0,
        val total: Int = 0,
        val name: String = "",
        val summary: String? = null,
        val failures: List<String> = emptyList(),
    )

    /** Imports [uris] one by one on [scope] (the app scope, so leaving the screen keeps going). */
    fun enqueue(uris: List<Uri>, scope: CoroutineScope) {
        scope.launch {
            importLock.withLock { importAll(uris) }
        }
    }

    /**
     * Imports one archive file the app can read; throws [IOException] / [IllegalArgumentException] on a bad book.
     * [sourceKey] tags a book downloaded from the Public Library.
     */
    suspend fun importFile(file: File, displayName: String, sourceKey: String? = null): EbookEntity {
        val result =
            withContext(io) {
                val root = File(context.filesDir, "$LIBRARY_DIR/${UUID.randomUUID()}")
                val bookDir = File(root, BOOK_DIR)
                var isImported = false
                try {
                    extract(zip = file, into = bookDir)
                    val book =
                        EpubPackage.parse(
                            fallbackTitle = displayName.substringBeforeLast('.'),
                        ) { path -> readEntry(dir = bookDir, path = path) }
                    val cover =
                        book.coverPath?.let {
                            saveCover(source = File(bookDir, it), into = File(root, COVER_FILE))
                        }
                    val now = System.currentTimeMillis()
                    val entity =
                        EbookEntity(
                            title = book.title,
                            author = book.author,
                            language = book.language,
                            dirPath = bookDir.absolutePath,
                            coverPath = cover?.absolutePath,
                            spineJson = Json.encodeToString(book.spine),
                            tocJson = Json.encodeToString(book.toc),
                            isRightToLeft = book.isRightToLeft,
                            addedAt = now,
                            lastReadAt = now,
                            sourceKey = sourceKey,
                        )
                    val saved = entity.copy(id = db.dao().insert(entity))
                    isImported = true
                    saved
                } finally {
                    if (!isImported) root.deleteRecursively()
                }
            }
        return result
    }

    /** Decodes the cover thumbnail at [path], null when it can't be read. */
    suspend fun loadCover(path: String): Bitmap? = withContext(io) { BitmapFactory.decodeFile(path) }

    /** Deletes [book]'s files, row and statistics. */
    suspend fun delete(book: EbookEntity) {
        withContext(io) {
            db.dao().delete(book.id)
            db.days().deleteDays(book.id)
            File(book.dirPath).parentFile?.deleteRecursively()
        }
    }

    /** Adds [ms] of reading and [chars] read forward to [bookId]'s and today's totals. */
    suspend fun recordReading(bookId: Long, ms: Long, chars: Int) {
        val day = LocalDate.now().toString()
        db.withTransaction {
            db.dao().addReading(id = bookId, ms = ms, chars = chars)
            db.days().insertDay(ReadingDayEntity(day = day, bookId = bookId, ms = 0, chars = 0))
            db.days().addToDay(day = day, bookId = bookId, ms = ms, chars = chars)
        }
    }

    private suspend fun importAll(uris: List<Uri>) {
        val failures = mutableListOf<String>()
        var imported = 0
        uris.forEachIndexed { index, uri ->
            val name = displayName(uri)
            imports.value = ImportState(isRunning = true, current = index + 1, total = uris.size, name = name)
            try {
                importUri(uri = uri, name = name)
                imported++
            } catch (e: IOException) {
                Log.w(TAG, "Import of $name failed", e)
                failures += "$name: ${e.message.orEmpty()}"
            } catch (e: IllegalArgumentException) {
                Log.w(TAG, "Import of $name failed", e)
                failures += "$name: ${e.message.orEmpty()}"
            }
        }
        val summary = if (imported == 1) "Added 1 book" else "Added $imported books"
        imports.value = ImportState(summary = summary, failures = failures)
    }

    // The stream is closed by `use` once the null check passes.
    @Suppress("MissingUseCall")
    private suspend fun importUri(uri: Uri, name: String): EbookEntity {
        val copy = File(context.cacheDir, "ebook-import-${UUID.randomUUID()}.zip")
        return try {
            withContext(io) {
                val input = context.contentResolver.openInputStream(uri)
                input?.use { source ->
                    copy.outputStream().use { source.copyTo(it) }
                } ?: throw IOException("Could not open the file")
            }
            importFile(file = copy, displayName = name)
        } finally {
            copy.delete()
        }
    }

    private fun displayName(uri: Uri): String {
        val fromProvider =
            runCatching {
                context.contentResolver
                    .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
            }.getOrNull()
        return fromProvider ?: uri.lastPathSegment?.substringAfterLast('/') ?: "book.epub"
    }

    /** Opens the library. */
    companion object {
        private const val TAG = "DSM-Ebook"
        private const val LIBRARY_DIR = "ebooks"
        private const val BOOK_DIR = "book"
        private const val COVER_FILE = "cover.jpg"
        private const val COVER_HEIGHT = 480
        private const val COVER_QUALITY = 85

        @SuppressLint("StaticFieldLeak") // Holds the application context only.
        @Volatile
        private var instance: EbookLibrary? = null

        /** The process-wide library. */
        fun from(context: Context): EbookLibrary {
            val existing = instance
            return existing ?: synchronized(this) {
                instance ?: EbookLibrary(context.applicationContext).also { instance = it }
            }
        }

        // Unzips [zip] into [into], refusing entries that would land outside it (zip slip).
        internal fun extract(zip: File, into: File) {
            into.mkdirs()
            val base = into.canonicalPath + File.separator
            try {
                ZipFile(zip).use { archive ->
                    for (entry in archive.entries()) {
                        val target = File(into, entry.name)
                        if (!target.canonicalPath.startsWith(base)) throw IOException("Unsafe path in archive: ${entry.name}")
                        writeEntry(archive = archive, entry = entry, target = target)
                    }
                }
            } catch (e: ZipException) {
                throw IOException("Not an EPUB (not a zip archive)", e)
            }
        }

        internal fun writeEntry(archive: ZipFile, entry: ZipEntry, target: File) {
            if (entry.isDirectory) {
                target.mkdirs()
            } else {
                target.parentFile?.mkdirs()
                archive.getInputStream(entry).use { input -> target.outputStream().use { input.copyTo(it) } }
            }
        }

        internal fun readEntry(dir: File, path: String): ByteArray? {
            val file = File(dir, path)
            val isInside = file.canonicalPath.startsWith(dir.canonicalPath + File.separator)
            return if (isInside && file.isFile) file.readBytes() else null
        }

        internal fun saveCover(source: File, into: File): File? {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(source.path, bounds)
            var sample = 1
            while (bounds.outHeight / (sample * 2) >= COVER_HEIGHT) sample *= 2
            val bitmap =
                BitmapFactory.decodeFile(
                    source.path,
                    BitmapFactory.Options().apply {
                        inSampleSize = sample
                    },
                ) ?: return null
            into.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, COVER_QUALITY, it) }
            bitmap.recycle()
            return into
        }
    }
}
