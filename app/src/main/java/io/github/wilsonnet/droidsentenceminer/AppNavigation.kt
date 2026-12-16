package io.github.wilsonnet.droidsentenceminer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Subject
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.ui.screens.rememberPageCamera

/** Home tab. */
internal const val TAB_HOME = 0

/** Video tab. */
internal const val TAB_VIDEO = 1

/** Manga library (on phones, one half of Read). */
internal const val TAB_MANGA = 2

/** Ebook library and paper pages (on phones, the other half of Read). */
internal const val TAB_BOOK = 3

/** Text log. */
internal const val TAB_TEXTS = 4

/** Settings. */
internal const val TAB_SETTINGS = 5

private const val SNAP_DESCRIPTION = "Snap a page to read"
private const val READ_SWITCH_WIDTH = 420

// Snap is a shutter: a filled circle, never the tabs' pill, so it reads as an action and not as a
// second selected tab. No label: the circle sits centred in the bar.
private const val SHUTTER_BAR = 48
private const val SHUTTER_RAIL = 56

/**
 * One navigation entry: a destination (the [tabs] it covers, the first being where it opens) or,
 * with no tabs, the Snap action.
 *
 * @property label what the entry says.
 * @property icon its icon.
 * @property tabs the tab indices it is selected for.
 */
@Immutable
internal data class NavEntry(val label: String, val icon: ImageVector, val tabs: List<Int>)

private val SNAP = NavEntry(label = "Snap", icon = Icons.Default.CameraAlt, tabs = emptyList())

// Tablets (rail) keep every reader as its own destination.
private val RAIL_ENTRIES =
    listOf(
        NavEntry(label = "Home", icon = Icons.Default.Home, tabs = listOf(TAB_HOME)),
        NavEntry(label = "Video", icon = Icons.Default.Movie, tabs = listOf(TAB_VIDEO)),
        NavEntry(label = "Manga", icon = Icons.Default.AutoStories, tabs = listOf(TAB_MANGA)),
        NavEntry(label = "Books", icon = Icons.AutoMirrored.Filled.MenuBook, tabs = listOf(TAB_BOOK)),
        NavEntry(label = "Texts", icon = Icons.AutoMirrored.Filled.Subject, tabs = listOf(TAB_TEXTS)),
        NavEntry(label = "Settings", icon = Icons.Default.Settings, tabs = listOf(TAB_SETTINGS)),
    )

// Phones: five destinations (Material's limit) with Manga and Books under Read, and Snap under the
// thumb, right of centre.
private val BAR_ENTRIES =
    listOf(
        RAIL_ENTRIES[0],
        RAIL_ENTRIES[1],
        NavEntry(label = "Read", icon = Icons.AutoMirrored.Filled.MenuBook, tabs = listOf(TAB_BOOK, TAB_MANGA)),
        SNAP,
        RAIL_ENTRIES[4],
        RAIL_ENTRIES[5],
    )

// The bar entries that carry a label (Snap has none).
private val LABELED_BAR_ENTRIES = BAR_ENTRIES.filter { it != SNAP }

/**
 * The phone bottom bar. Read opens the reader used last ([readTab]); Snap calls [onSnap].
 */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun AppBottomBar(tab: Int, readTab: Int, onSelect: (Int) -> Unit, onSnap: () -> Unit) {
    val mode = navLabelMode()
    NavigationBar {
        BAR_ENTRIES.forEachIndexed { index, entry ->
            val anchor = NavLabels.anchor(index = index, count = BAR_ENTRIES.size)
            if (entry == SNAP) {
                SnapBarItem(onSnap = onSnap)
            } else {
                val isSelected = tab in entry.tabs
                val target = if (TAB_BOOK in entry.tabs && !isSelected) readTab else entry.tabs.first()
                DestinationBarItem(entry = entry, isSelected = isSelected, mode = mode, anchor = anchor) {
                    onSelect(target)
                }
            }
        }
    }
}

/** Whether [tab] is one of the readers that phones group under Read. */
internal fun isReadTab(tab: Int): Boolean = tab == TAB_BOOK || tab == TAB_MANGA

/** The Snap action: opens the camera; the photo opens in the Book tab as a paper page. */
@Composable
internal fun rememberSnapAction(): () -> Unit {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    return rememberPageCamera { photo -> container.sharedBookPhoto.value = photo }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun RowScope.SnapBarItem(onSnap: () -> Unit) {
    NavigationBarItem(
        selected = false,
        onClick = onSnap,
        icon = { Shutter(size = SHUTTER_BAR) },
        label = null,
        alwaysShowLabel = false,
    )
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun RowScope.DestinationBarItem(
    entry: NavEntry,
    isSelected: Boolean,
    mode: NavLabelMode,
    anchor: Alignment.Horizontal,
    onClick: () -> Unit,
) {
    val description = if (mode.isAlwaysShown) null else entry.label
    NavigationBarItem(
        selected = isSelected,
        onClick = onClick,
        icon = { Icon(entry.icon, contentDescription = description) },
        label = { NavLabel(label = entry.label, mode = mode, anchor = anchor) },
        alwaysShowLabel = mode.isAlwaysShown,
    )
}

/** The tablet rail: Snap leads in the header slot, the destinations sit centred below. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun AppSideRail(tab: Int, onSelect: (Int) -> Unit, onSnap: () -> Unit) {
    NavigationRail(
        windowInsets = WindowInsets(0),
        header = {
            Surface(
                onClick = onSnap,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.padding(top = 16.dp).size(SHUTTER_RAIL.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.CameraAlt, contentDescription = SNAP_DESCRIPTION)
                }
            }
        },
    ) {
        Spacer(Modifier.weight(1f))
        RAIL_ENTRIES.forEach { entry ->
            NavigationRailItem(
                selected = tab in entry.tabs,
                onClick = { onSelect(entry.tabs.first()) },
                icon = { Icon(entry.icon, contentDescription = null) },
                label = { Text(entry.label) },
            )
        }
        Spacer(Modifier.weight(1f))
    }
}

/** On phones, the Manga | Books switch at the top of Read. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun ReadSwitch(tab: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val options = remember { listOf("Books" to TAB_BOOK, "Manga" to TAB_MANGA) }
    Box(modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp), contentAlignment = Alignment.Center) {
        SingleChoiceSegmentedButtonRow(Modifier.widthIn(max = READ_SWITCH_WIDTH.dp).fillMaxWidth()) {
            options.forEachIndexed { index, (label, target) ->
                SegmentedButton(
                    selected = tab == target,
                    onClick = { onSelect(target) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                    modifier = Modifier.height(40.dp),
                ) {
                    Text(label)
                }
            }
        }
    }
}

// The bar's shutter, drawn larger than the 24 dp icon slot it sits in.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun Shutter(size: Int) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.requiredSize(size.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Default.CameraAlt, contentDescription = SNAP_DESCRIPTION)
        }
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun NavLabel(label: String, mode: NavLabelMode, anchor: Alignment.Horizontal) {
    // Only the selected label shows in SELECTED mode; it may be wider than its item.
    val width = if (mode.isAlwaysShown) Modifier else Modifier.wrapContentWidth(align = anchor, unbounded = true)
    Text(
        text = label,
        maxLines = 1,
        softWrap = false,
        style = NavLabels.style(base = MaterialTheme.typography.labelSmall, isTight = mode.isTight),
        modifier = width,
    )
}

// Whether the bar's labels fit this width and font scale (see NavLabelMode).
@Composable
private fun navLabelMode(): NavLabelMode {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelSmall
    val density = LocalDensity.current
    val widthDp = LocalConfiguration.current.screenWidthDp
    val mode =
        remember(widthDp, style, density) {
            val labelPx = with(density) { NavLabels.labelWidth(barWidth = widthDp.dp, count = BAR_ENTRIES.size).toPx() }
            NavLabels.mode(labels = LABELED_BAR_ENTRIES.map { it.label }, labelWidthPx = labelPx) { text, isTight ->
                measurer.measure(text = text, style = NavLabels.style(base = style, isTight = isTight), density = density).size.width
            }
        }
    return mode
}
