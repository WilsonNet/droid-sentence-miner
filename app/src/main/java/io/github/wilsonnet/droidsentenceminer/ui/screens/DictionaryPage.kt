package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.runtime.Immutable
import io.github.wilsonnet.droidsentenceminer.dict.DictImportQueue
import io.github.wilsonnet.droidsentenceminer.dict.DictionaryEntity
import io.github.wilsonnet.droidsentenceminer.dict.DictionaryUpdate
import io.github.wilsonnet.droidsentenceminer.dict.RecommendedDictionary

/**
 * Everything the page shows, for the study language.
 *
 * @property installed the installed dictionaries, in the stored order.
 * @property recommended every dictionary with a one-tap install, installed or not.
 * @property updates newer versions by dictionary id, other languages' included.
 * @property imports the import queue.
 * @property hiddenCount how many dictionaries belong to other study languages.
 * @property hasLargeText whether the window is wide enough for bigger descriptions.
 */
@Immutable
internal data class DictionaryPage(
    val installed: List<DictionaryEntity>,
    val recommended: List<RecommendedDictionary>,
    val updates: Map<Long, DictionaryUpdate>,
    val imports: DictImportQueue.State,
    val hiddenCount: Int,
    val hasLargeText: Boolean = false,
) {
    /** The recommended dictionaries that aren't installed. */
    val available: List<RecommendedDictionary>
        get() = recommended.filterNot { it.isAmong(installed) }

    /** Updates of the dictionaries listed. */
    val listedUpdates: List<DictionaryUpdate> get() = installed.mapNotNull { updates[it.id] }
}

/** What the row of [entity] shows. */
internal fun DictionaryPage.row(entity: DictionaryEntity): InstalledDictionary {
    val about = recommended.firstOrNull { it.matches(entity.title) }?.description ?: entity.description
    return InstalledDictionary(
        entity = entity,
        about = about?.takeIf { it.isNotBlank() },
        update = updates[entity.id],
        isUpdating = imports.activeKey == "update:${entity.id}",
        isBusy = imports.running,
    )
}

internal fun RecommendedDictionary.isAmong(installed: List<DictionaryEntity>): Boolean {
    val titles = installed.map { it.title }
    return titles.any(::matches)
}
