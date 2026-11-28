package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.manga.MangaOverlayPrefs
import io.github.wilsonnet.droidsentenceminer.manga.MangaOverlayStyle

private const val SHEET_SCRIM_ALPHA = 0.12f

/**
 * Callbacks of the reader's Text sheet.
 *
 * @property onOverlayStyle picks Clear / Paper / Ink / Off
 * @property onShowBorders box outlines (Clear)
 * @property onOverlayChange runs a change on [MangaOverlayPrefs]
 * @property onEditBoxes toggles text-box editing (and closes the sheet)
 * @property onReOcr reads the current page again
 */
internal data class TextOverlayActions(
    val onOverlayStyle: (MangaOverlayStyle) -> Unit,
    val onShowBorders: (Boolean) -> Unit,
    val onOverlayChange: (suspend MangaOverlayPrefs.() -> Unit) -> Unit,
    val onEditBoxes: () -> Unit,
    val onReOcr: () -> Unit,
)

/**
 * Everything about the text on the page, one tap from the top bar. The scrim is faint and the sheet
 * opens half-way, so the page above it is the preview: every change shows on the real bubbles.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun ReaderTextSheet(
    prefsState: ReaderPrefsState,
    isEditMode: Boolean,
    actions: TextOverlayActions,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberModalBottomSheetState()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        scrimColor = Color.Black.copy(alpha = SHEET_SCRIM_ALPHA),
        modifier = modifier,
    ) {
        val columnModifier =
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp)
        Column(modifier = columnModifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TextSheetHeader(isEditMode = isEditMode, actions = actions)
            TextOverlayControls(prefsState = prefsState, actions = actions)
        }
    }
}

// Title and the two page actions: edit the boxes, read the page again.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun TextSheetHeader(isEditMode: Boolean, actions: TextOverlayActions) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Text on the page", style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = actions.onEditBoxes) {
                Icon(
                    imageVector = if (isEditMode) Icons.Default.EditOff else Icons.Default.Edit,
                    contentDescription = null,
                    modifier = Modifier.size(ButtonDefaults.IconSize),
                )
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(if (isEditMode) "Stop editing" else "Edit boxes")
            }
            OutlinedButton(onClick = actions.onReOcr) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text("Re-read page")
            }
        }
    }
}

// Style, lettering, outlines and sound effects.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun TextOverlayControls(prefsState: ReaderPrefsState, actions: TextOverlayActions) {
    val overlay = prefsState.overlay
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ReaderSectionTitle("Style")
        OverlayStyleTiles(selected = overlay.style, onSelect = actions.onOverlayStyle)
        if (overlay.isLettered) {
            ReaderSectionTitle("Lettering")
            LetteringControls(lettering = overlay.settings.lettering, onChange = actions.onOverlayChange)
        }
        if (overlay.style == MangaOverlayStyle.TRANSPARENT) {
            SettingToggleRow(
                title = "Box outlines",
                subtitle = "Faint borders around detected bubbles",
                checked = prefsState.hasBorders,
                onCheckedChange = actions.onShowBorders,
            )
        }
        SettingToggleRow(
            title = "Hide sound effects",
            subtitle = "Keep drawn ドドド and ガシャ part of the art. Edit boxes to bring one back",
            checked = overlay.settings.isHidingSoundEffects,
            onCheckedChange = { isHiding -> actions.onOverlayChange { setHidingSoundEffects(isHiding) } },
        )
    }
}
