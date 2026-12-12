package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.AppContainer
import io.github.wilsonnet.droidsentenceminer.anki.CardFields
import io.github.wilsonnet.droidsentenceminer.anki.FrequencyPlacement
import kotlinx.coroutines.launch

private val CARD_PADDING = 16.dp
private val ITEM_GAP = 8.dp
private val SECTION_GAP = 12.dp
private const val EXPLANATION =
    "Cards fill fields named Frequency and FreqSort (Lapis and other Yomitan note types), or the ones you pick in Fields."

/**
 * Settings → Anki → Frequency: what frequency dictionaries put on cards, and whether the list also
 * goes before or after another content (like Yomitan's `{frequencies}` at the top of a glossary).
 */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
fun FrequencySettingsCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    val scope = rememberCoroutineScope()
    val placement by container.prefs.frequencyPlacement.collectAsState(initial = FrequencyPlacement.NONE)
    val save: (FrequencyPlacement) -> Unit = { scope.launch { container.prefs.setFrequencyPlacement(it) } }
    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(CARD_PADDING), verticalArrangement = Arrangement.spacedBy(ITEM_GAP)) {
            Text(text = "Frequency", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                text = EXPLANATION,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FrequencyCardDictionaries(Modifier.padding(top = ITEM_GAP))
            HorizontalDivider(Modifier.padding(vertical = SECTION_GAP))
            Text(text = "Also add the list to", style = MaterialTheme.typography.bodyLarge)
            TargetChoices(placement = placement, onPick = save)
            if (placement.isOn) PositionChoice(placement = placement, onPick = save)
        }
    }
}

// One radio row per content the list can join, "Nowhere" first.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun TargetChoices(placement: FrequencyPlacement, onPick: (FrequencyPlacement) -> Unit) {
    val targets = listOf("") + FrequencyPlacement.TARGETS.filter { it in CardFields.current }
    Column {
        targets.forEach { target ->
            val label = if (target.isEmpty()) "Nowhere else" else CardFields.label(target)
            Row(
                Modifier
                    .fillMaxWidth()
                    .selectable(selected = placement.target == target, role = Role.RadioButton) {
                        onPick(placement.copy(target = target))
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = placement.target == target, onClick = null, modifier = Modifier.padding(ITEM_GAP))
                Text(text = label, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

// Before or after the chosen content.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun PositionChoice(placement: FrequencyPlacement, onPick: (FrequencyPlacement) -> Unit) {
    val options = listOf(true to "Before", false to "After")
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (isBefore, label) ->
            SegmentedButton(
                selected = placement.isBefore == isBefore,
                onClick = { onPick(placement.copy(isBefore = isBefore)) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                label = { Text(label) },
            )
        }
    }
}
