package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.wilsonnet.droidsentenceminer.dict.DictionaryEntity

/**
 * The installed dictionaries in the order shown, while one of them is dragged by its handle.
 *
 * @param listState the list holding the rows, keyed by `DictionaryEntity.id`.
 */
@Stable
internal class DictionaryOrder(private val listState: LazyListState) {
    /** The dictionaries, first = looked up first. */
    var items by mutableStateOf(emptyList<DictionaryEntity>())
        private set

    /** The dictionary being dragged, or null. */
    var draggedId by mutableStateOf<Long?>(null)
        private set

    /** How far the dragged row is from its place in the list, in pixels. */
    var dragOffset by mutableFloatStateOf(0f)
        private set

    /** Shows the stored order, unless a drag is under way. */
    fun sync(stored: List<DictionaryEntity>) {
        if (draggedId == null) items = stored
    }

    /** Picks up dictionary [id]. */
    fun start(id: Long) {
        draggedId = id
        dragOffset = 0f
    }

    /** Lets go; [items] keeps the new order. */
    fun drop() {
        draggedId = null
        dragOffset = 0f
    }

    /** Moves the dragged row by [delta] pixels, swapping it with the neighbour whose middle it passes. */
    fun drag(delta: Float) {
        dragOffset += delta
        val from = items.indexOfFirst { it.id == draggedId }
        val to = if (dragOffset > 0) from + 1 else from - 1
        val row = rowOf(from)
        val neighbour = rowOf(to)
        if (row != null && neighbour != null && hasPassed(row, neighbour)) {
            // Rows differ in height: moving down, the row's new top is under the neighbour that moved up.
            val newTop = if (to > from) neighbour.offset + neighbour.size - row.size else neighbour.offset
            // Without this the list follows its first visible row when that one is swapped.
            listState.requestScrollToItem(index = listState.firstVisibleItemIndex, scrollOffset = listState.firstVisibleItemScrollOffset)
            items = items.toMutableList().apply { add(to, removeAt(from)) }
            dragOffset -= newTop - row.offset
        }
    }

    /** Puts dictionary [id] first. */
    fun moveToTop(id: Long) {
        items = items.sortedByDescending { it.id == id }
    }

    private fun hasPassed(row: LazyListItemInfo, neighbour: LazyListItemInfo): Boolean {
        val middle = row.offset + dragOffset + row.size / 2f
        val neighbourMiddle = neighbour.offset + neighbour.size / 2f
        return if (neighbour.offset > row.offset) middle > neighbourMiddle else middle < neighbourMiddle
    }

    private fun rowOf(index: Int): LazyListItemInfo? {
        val id = items.getOrNull(index)?.id
        return listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == id }
    }
}
