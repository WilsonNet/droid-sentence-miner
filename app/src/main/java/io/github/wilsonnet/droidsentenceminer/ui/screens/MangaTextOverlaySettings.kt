package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wilsonnet.droidsentenceminer.manga.MangaLetteringFont
import io.github.wilsonnet.droidsentenceminer.manga.MangaLetteringStyle
import io.github.wilsonnet.droidsentenceminer.manga.MangaLetteringWeight
import io.github.wilsonnet.droidsentenceminer.manga.MangaOverlayPrefs
import io.github.wilsonnet.droidsentenceminer.manga.MangaOverlayStyle
import kotlin.math.roundToInt

private const val TILE_HEIGHT_DP = 64
private const val TILE_GLYPH_SP = 22
private const val SIZE_STEP = 10
private const val DOT_STEP_DP = 6
private const val DOT_RADIUS_DP = 1
private const val DOT_ALPHA = 0.3f

// Font, weight, size and texture of re-lettered text.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun LetteringControls(lettering: MangaLetteringStyle, onChange: (suspend MangaOverlayPrefs.() -> Unit) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ReaderFieldLabel("Typeface")
        LetteringFontSegments(selected = lettering.font, onSelect = { font -> onChange { setFont(font) } })
        ReaderFieldLabel("Weight", modifier = Modifier.padding(top = 4.dp))
        LetteringWeightSegments(selected = lettering.weight, onSelect = { weight -> onChange { setWeight(weight) } })
        LetteringSizeSlider(percent = lettering.sizePercent, onCommit = { percent ->
            onChange { setSizePercent(percent) }
        })
        SettingToggleRow(
            title = "Paper texture",
            subtitle = "Uneven ink in the letters, like print",
            checked = lettering.isTextured,
            onCheckedChange = { isTextured -> onChange { setTextured(isTextured) } },
        )
    }
}

// Size relative to the page's own lettering; saved when the thumb is released.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun LetteringSizeSlider(percent: Int, onCommit: (Int) -> Unit) {
    var value by remember(percent) { mutableFloatStateOf(percent.toFloat()) }
    val min = MangaLetteringStyle.MIN_SIZE_PERCENT.toFloat()
    val max = MangaLetteringStyle.MAX_SIZE_PERCENT.toFloat()
    Column {
        Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            ReaderFieldLabel("Size", modifier = Modifier.weight(1f))
            Text(
                text = "${value.roundToInt()} %",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Slider(
            value = value,
            onValueChange = { value = it },
            onValueChangeFinished = { onCommit(value.roundToInt()) },
            valueRange = min..max,
            steps = ((max - min) / SIZE_STEP).roundToInt() - 1,
        )
    }
}

// Four tiles, each a tiny bubble drawn in its style, so the choice is seen rather than read.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun OverlayStyleTiles(selected: MangaOverlayStyle, onSelect: (MangaOverlayStyle) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (style in listOf(
            MangaOverlayStyle.TRANSPARENT,
            MangaOverlayStyle.LIGHT_BOX,
            MangaOverlayStyle.DARK_BOX,
            MangaOverlayStyle.HIDDEN,
        )) {
            OverlayStyleTile(
                style = style,
                isSelected = style == selected,
                onClick = { onSelect(style) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

// One style tile: the swatch and its name.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun OverlayStyleTile(style: MangaOverlayStyle, isSelected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    val borderWidth = if (isSelected) 2.dp else 1.dp
    val borderColor = if (isSelected) colors.primary else colors.outlineVariant
    val tileModifier =
        modifier
            .clip(shape)
            .border(width = borderWidth, color = borderColor, shape = shape)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .padding(6.dp)
    Column(modifier = tileModifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        StyleSwatch(style = style)
        Text(
            text = style.label,
            style = MaterialTheme.typography.labelLarge,
            color = if (isSelected) colors.primary else colors.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

// A scrap of screentone with the style's patch on it.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun StyleSwatch(style: MangaOverlayStyle) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier =
        Modifier
            .fillMaxWidth()
            .height(TILE_HEIGHT_DP.dp)
            .clip(shape)
            .background(MangaLetteringPaint.PAPER),
        contentAlignment = Alignment.Center,
    ) {
        Screentone()
        when (style) {
            MangaOverlayStyle.TRANSPARENT -> {
                Box(
                    Modifier
                        .size(width = 30.dp, height = 40.dp)
                        .border(width = 1.5.dp, color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(4.dp)),
                )
            }

            MangaOverlayStyle.LIGHT_BOX -> {
                SwatchPatch(patch = MangaLetteringPaint.PAPER, ink = MangaLetteringPaint.PRINT_INK)
            }

            MangaOverlayStyle.DARK_BOX -> {
                SwatchPatch(patch = MangaLetteringPaint.NIGHT_PATCH, ink = MangaLetteringPaint.NIGHT_INK)
            }

            MangaOverlayStyle.HIDDEN -> {
                Icon(Icons.Default.VisibilityOff, contentDescription = null, tint = MangaLetteringPaint.PRINT_INK)
            }
        }
    }
}

// The patch with one lettered kana.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun SwatchPatch(patch: Color, ink: Color) {
    Box(
        modifier = Modifier.size(width = 34.dp, height = 44.dp).clip(RoundedCornerShape(10.dp)).background(patch),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "あ",
            style =
            TextStyle(
                fontFamily = letteringFamily(MangaLetteringFont.MANGA),
                fontWeight = FontWeight.Bold,
                fontSize = TILE_GLYPH_SP.sp,
                color = ink,
            ),
        )
    }
}

// Halftone dots behind a swatch.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun Screentone() {
    Canvas(Modifier.fillMaxSize()) {
        val step = DOT_STEP_DP.dp.toPx()
        val radius = DOT_RADIUS_DP.dp.toPx()
        var y = step / 2f
        var row = 0
        while (y < size.height) {
            var x = if (row % 2 == 0) step / 2f else step
            while (x < size.width) {
                drawCircle(color = MangaLetteringPaint.PRINT_INK.copy(alpha = DOT_ALPHA), radius = radius, center = Offset(x = x, y = y))
                x += step
            }
            y += step
            row++
        }
    }
}

// Manga / Gothic.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun LetteringFontSegments(selected: MangaLetteringFont, onSelect: (MangaLetteringFont) -> Unit) {
    val entries = MangaLetteringFont.entries
    ReaderSegments(
        count = entries.size,
        selectedIndex = entries.indexOf(selected),
        label = { i -> entries[i].label },
        onSelect = { i -> onSelect(entries[i]) },
    )
}

// Regular / Bold / Heavy.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun LetteringWeightSegments(selected: MangaLetteringWeight, onSelect: (MangaLetteringWeight) -> Unit) {
    val entries = MangaLetteringWeight.entries
    ReaderSegments(
        count = entries.size,
        selectedIndex = entries.indexOf(selected),
        label = { i -> entries[i].label },
        onSelect = { i -> onSelect(entries[i]) },
    )
}
