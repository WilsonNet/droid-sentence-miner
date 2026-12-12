package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.AppContainer
import io.github.wilsonnet.droidsentenceminer.dict.YomitanImporter
import io.github.wilsonnet.droidsentenceminer.lang.Languages
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val ROW_GAP = 4.dp
private val CHECK_PADDING = 8.dp

/**
 * The installed frequency dictionaries' base titles, in priority order.
 *
 * @property titles One per dictionary.
 */
@Immutable
data class FrequencyDictionaryTitles(val titles: List<String>)

/**
 * Settings → Anki → Frequency → *On cards*: which frequency dictionaries fill the card (Frequency,
 * FreqSort and the placed list). The popup keeps showing every one, so a card can carry one list
 * while lookups show several. Nothing picked yet = all, including dictionaries installed later.
 */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
fun FrequencyCardDictionaries(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    val scope = rememberCoroutineScope()
    val languageCode by container.languageChoice.collectAsState()
    val installedFlow = remember(languageCode) { frequencyTitles(container = container, languageCode = languageCode) }
    val installed by installedFlow.collectAsState(initial = FrequencyDictionaryTitles(emptyList()))
    val picked by container.prefs.cardFrequencyDictionaries.collectAsState(initial = null)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ROW_GAP)) {
        Text(text = "On cards", style = MaterialTheme.typography.bodyLarge)
        Text(
            text = helpText(installed = installed.titles, picked = picked),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        installed.titles.forEach { title ->
            val isOn = picked?.contains(title) != false
            DictionaryCheckRow(title = title, isOn = isOn) { checked ->
                val current = picked ?: installed.titles.toSet()
                val next = if (checked) current + title else current - title
                // Every installed list picked again = "all", so a dictionary installed later joins too.
                val saved = next.takeUnless { it.containsAll(installed.titles) }
                scope.launch { container.prefs.setCardFrequencyDictionaries(saved) }
            }
        }
    }
}

// The study language's frequency dictionaries, refreshed whenever dictionaries change.
private fun frequencyTitles(container: AppContainer, languageCode: String?): Flow<FrequencyDictionaryTitles> {
    val metaDao = container.db.metaDao()
    val language = Languages.byCode(languageCode)
    val flow =
        container.db.dictionaryDao().observeAll().map { all ->
            val frequencyIds = metaDao.frequencyDictionaryIds().toSet()
            val inLanguage = all.filter { Languages.codeOfDictionary(it.sourceLanguage) == language.code }
            val ours = inLanguage.filter { it.id in frequencyIds }
            FrequencyDictionaryTitles(ours.map { YomitanImporter.baseDictionaryTitle(it.title) }.distinct())
        }
    return flow
}

// What the section says: how to get a list, that the popup shows all, or that cards get none.
private fun helpText(installed: List<String>, picked: Set<String>?): String {
    val isNoneOnCards = installed.isNotEmpty() && picked != null && installed.none { it in picked }
    val text =
        when {
            installed.isEmpty() -> "No frequency dictionary installed. JPDBv2㋕, Jiten and BCCWJ are one tap in Settings → Dictionaries."
            isNoneOnCards -> "Cards get no frequency. The lookup popup still shows every list."
            else -> "The lists that fill Frequency and FreqSort. The lookup popup always shows every list."
        }
    return text
}

// One dictionary with its checkbox; the whole row toggles.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun DictionaryCheckRow(title: String, isOn: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = isOn, role = Role.Checkbox, onValueChange = onToggle),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = isOn, onCheckedChange = null, modifier = Modifier.padding(CHECK_PADDING))
        Text(text = title, style = MaterialTheme.typography.bodyMedium)
    }
}
