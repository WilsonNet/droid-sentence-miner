package io.github.wilsonnet.droidsentenceminer.ui.screens

import android.net.Uri
import android.util.Log
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.wilsonnet.droidsentenceminer.AppContainer
import io.github.wilsonnet.droidsentenceminer.dict.DictArchive
import io.github.wilsonnet.droidsentenceminer.dict.DictImportQueue
import io.github.wilsonnet.droidsentenceminer.dict.DictionaryEntity
import io.github.wilsonnet.droidsentenceminer.dict.DictionaryUpdate
import io.github.wilsonnet.droidsentenceminer.dict.RecommendedDictionary
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

private const val TAG = "DSM-Dictionaries"

/** What the Dictionaries page does. Work runs on the app's scope, so leaving the page doesn't cut it short. */
@Stable
internal class DictionaryActions(
    private val container: AppContainer,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    /** Whether the update check is running. */
    var isChecking by mutableStateOf(false)
        private set

    /** The outcome of the last update check the user asked for. */
    var notice by mutableStateOf<String?>(null)
        private set

    /** Looks for newer versions; [isQuiet] (on opening the page) says nothing about the outcome. */
    fun checkUpdates(isQuiet: Boolean) {
        if (isChecking) return
        isChecking = true
        notice = null
        container.appScope.launch {
            val outcome =
                try {
                    if (container.refreshDictUpdates().isEmpty()) "Every dictionary is up to date." else null
                } catch (e: IOException) {
                    Log.w(TAG, "update check: $e")
                    "Couldn't check for updates. Check the connection and try again."
                }
            if (!isQuiet) notice = outcome
            isChecking = false
        }
    }

    /** Downloads and installs a recommended dictionary. */
    fun install(dictionary: RecommendedDictionary) {
        enqueue(listOf(DictImportQueue.Source.Recommended(dictionary)))
    }

    /** Installs newer versions in place. */
    fun update(updates: Collection<DictionaryUpdate>) {
        enqueue(updates.map { DictImportQueue.Source.Update(it) })
    }

    /** Imports the files the user picked. */
    fun importFiles(uris: List<Uri>) {
        enqueue(uris.map { DictImportQueue.Source.Local(it, container.dictImports.nameOf(it)) })
    }

    /** Adds [sources] to the import queue. */
    fun enqueue(sources: List<DictImportQueue.Source>) {
        notice = null
        container.dictImports.enqueue(sources)
    }

    /** Switches [dictionary] on or off for lookups. */
    fun setEnabled(dictionary: DictionaryEntity, isEnabled: Boolean) {
        container.appScope.launch { container.db.dictionaryDao().setEnabled(dictionary.id, isEnabled) }
    }

    /** Stores the lookup order. */
    fun saveOrder(dictionaries: List<DictionaryEntity>) {
        val ids = dictionaries.map { it.id }
        container.appScope.launch { container.db.dictionaryDao().updatePriorities(ids) }
    }

    /** Removes [dictionary]: its entries, its archive and its cached images. */
    fun delete(dictionary: DictionaryEntity, cacheDir: File) {
        container.appScope.launch {
            withContext(io) {
                val id = dictionary.id
                container.db.termDao().deleteByDict(id)
                container.db.kanjiDao().deleteByDict(id)
                container.db.tagDao().deleteByDict(id)
                container.db.metaDao().deleteTermMetaByDict(id)
                container.db.metaDao().deleteKanjiMetaByDict(id)
                container.db.dictionaryDao().delete(id)
                DictArchive.invalidate(id)
                dictionary.zipPath?.let { File(it).delete() }
                File(cacheDir, "dict-images/$id").deleteRecursively()
            }
            container.dictUpdates.value -= dictionary.id
        }
    }
}
