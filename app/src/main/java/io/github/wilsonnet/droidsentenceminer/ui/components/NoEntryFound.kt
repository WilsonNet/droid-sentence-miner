package io.github.wilsonnet.droidsentenceminer.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.AppContainer
import io.github.wilsonnet.droidsentenceminer.lang.LanguageGuess
import io.github.wilsonnet.droidsentenceminer.lang.Languages
import kotlinx.coroutines.launch

/**
 * The popup's empty state. It names the study language the lookup searched, since a wrong one
 * set by mistake looks like "the dictionary is broken", and when [word]'s script belongs to other
 * study languages, offers to switch to them (the popup then looks the word up again).
 */
@OptIn(ExperimentalLayoutApi::class) // FlowRow: three Latin-script languages wrap on a phone.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
fun NoEntryFound(word: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    val code by container.languageChoice.collectAsState()
    val current = Languages.byCode(code)
    val others = remember(word, current) { LanguageGuess.otherLanguages(text = word, current = current) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Nothing in your ${current.displayName} dictionaries.",
            style = MaterialTheme.typography.bodyMedium,
        )
        if (others.isNotEmpty()) {
            Text(
                text = "This looks like ${namesOf(others.map { it.displayName })}. Switch the study language?",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                others.forEach { language ->
                    FilledTonalButton(onClick = {
                        container.appScope.launch { container.chooseLanguage(language.code) }
                    }) {
                        Text(text = if (others.size == 1) "Switch to ${language.displayName}" else language.displayName)
                    }
                }
            }
        }
    }
}

/**
 * After a switch from [NoEntryFound], selects the word again with the new language's scanner:
 * the selection was made by the old one (German took the single character り out of
 * 帰りましょう), so [onReselect] gets the word at [word]'s place in [sentence].
 */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
fun ReselectOnLanguageSwitch(word: String, sentence: String, onReselect: (String) -> Unit) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    val code by container.languageChoice.collectAsState()
    val openedWith = remember(key1 = word, key2 = sentence) { code }
    val reselect by rememberUpdatedState(onReselect)
    LaunchedEffect(key1 = code, key2 = word, key3 = sentence) {
        val index = sentence.indexOf(word)
        if (code != openedWith && index >= 0) {
            val range = container.lookup.wordAt(text = sentence, index = index)
            if (!range.isEmpty()) reselect(sentence.substring(startIndex = range.first, endIndex = range.last + 1))
        }
    }
}

// "Japanese", "English or German", "English, German or French".
internal fun namesOf(names: List<String>): String {
    val joined =
        if (names.size <= 1) {
            names.joinToString()
        } else {
            names.dropLast(1).joinToString() + " or " + names.last()
        }
    return joined
}
