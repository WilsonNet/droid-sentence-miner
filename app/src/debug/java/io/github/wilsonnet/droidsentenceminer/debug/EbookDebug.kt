package io.github.wilsonnet.droidsentenceminer.debug

import android.app.Application
import io.github.wilsonnet.droidsentenceminer.ebook.EbookEntity
import io.github.wilsonnet.droidsentenceminer.ebook.EbookLibrary
import io.github.wilsonnet.droidsentenceminer.ebook.EbookSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * `/ebook`: the ebook library without the picker. `?import=<path>` imports an EPUB/HTMLZ the app
 * can read (copy it into `files/` with `run-as` first); `?delete=<id>` removes a book; no argument
 * lists the books with their position, total, bookmark and reading time, plus the reader settings.
 */
internal object EbookDebug {
    /** Paths answered by [handle]. */
    val PATHS = setOf("/ebook")

    private const val OK = "ok"

    /** Answers one `/ebook` request. */
    fun handle(app: Application, params: Map<String, String>): JSONObject {
        val library = EbookLibrary.from(app)
        val importPath = params["import"]
        val deleteId = params["delete"]?.toLongOrNull()
        if (params.containsKey("pinch")) return PinchDebug.pinch(params)
        return runBlocking {
            when {
                importPath != null -> {
                    val file = File(importPath)
                    val book = library.importFile(file = file, displayName = file.name)
                    JSONObject().put(OK, true).put("book", describe(book))
                }

                deleteId != null -> {
                    val book = library.db.dao().book(deleteId)
                    book?.let { library.delete(it) }
                    JSONObject().put(OK, book != null)
                }

                else -> {
                    val books =
                        library.db
                            .dao()
                            .observeBooks()
                            .first()
                    JSONObject()
                        .put(OK, true)
                        .put("books", JSONArray(books.map { describe(it) }))
                        .put("settings", EbookSettings.load(app).toString())
                }
            }
        }
    }

    private fun describe(book: EbookEntity): JSONObject {
        val json = JSONObject()
        json.put("id", book.id)
        json.put("title", book.title)
        json.put("author", book.author)
        json.put("language", book.language)
        json.put("rtl", book.isRightToLeft)
        json.put("cover", book.coverPath ?: JSONObject.NULL)
        json.put("spine", JSONArray(book.spineJson))
        json.put("toc", JSONArray(book.tocJson).length())
        json.put("total", book.totalChars)
        json.put("position", book.positionChars)
        json.put("bookmark", book.bookmarkChars)
        json.put("readMs", book.readMs)
        json.put("charsRead", book.charsRead)
        return json
    }
}
