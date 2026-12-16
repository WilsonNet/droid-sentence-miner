package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wilsonnet.droidsentenceminer.ebook.EbookTheme

private const val SWATCH = 48
private const val SELECTED_BORDER = 3

/** One round swatch per page theme: the page color with an あ in its text color. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun ThemeSwatches(selected: EbookTheme, onSelect: (EbookTheme) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(vertical = 4.dp)) {
        EbookTheme.entries.forEach { theme ->
            val isSelected = theme == selected
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val border =
                    if (isSelected) {
                        BorderStroke(SELECTED_BORDER.dp, MaterialTheme.colorScheme.primary)
                    } else {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    }
                Swatch(theme = theme, border = border, isSelected = isSelected, onSelect = onSelect)
                Text(text = theme.label, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun Swatch(theme: EbookTheme, border: BorderStroke, isSelected: Boolean, onSelect: (EbookTheme) -> Unit) {
    Surface(
        shape = CircleShape,
        color = Color(theme.background),
        contentColor = Color(theme.foreground),
        border = border,
        modifier =
        Modifier
            .size(SWATCH.dp)
            .clickable(role = Role.RadioButton) { onSelect(theme) }
            .semantics {
                contentDescription = "${theme.label} theme"
                this.selected = isSelected
            },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(text = "あ", fontFamily = FontFamily.Serif, fontSize = 20.sp)
        }
    }
}
