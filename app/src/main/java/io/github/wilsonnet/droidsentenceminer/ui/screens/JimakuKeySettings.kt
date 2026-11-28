package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.video.jimaku.JimakuClient
import io.github.wilsonnet.droidsentenceminer.video.jimaku.JimakuException
import io.github.wilsonnet.droidsentenceminer.video.jimaku.JimakuPrefs
import kotlinx.coroutines.launch

private val KEY_GAP = 8.dp
private val TIGHT_PADDING = PaddingValues(horizontal = 8.dp)
private val SPINNER = 18.dp
private const val TEST_QUERY = "frieren"

/**
 * Settings section for Jimaku subtitle downloads: paste, test and clear the API key (stored
 * encrypted), with a link to the jimaku.cc account page where keys are made.
 *
 * @param modifier Layout modifier.
 * @param hasIntro Shows the explanation above the field (off where the screen already explains).
 */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
fun JimakuKeySettings(modifier: Modifier = Modifier, hasIntro: Boolean = true) {
    val context = LocalContext.current
    val prefs = remember { JimakuPrefs(context) }
    val client = remember { JimakuClient() }
    val scope = rememberCoroutineScope()
    val saved by prefs.apiKey.collectAsState(initial = "")
    var draft by remember(saved) { mutableStateOf(saved) }
    var status by remember { mutableStateOf<String?>(null) }
    var isTesting by remember { mutableStateOf(false) }
    val isDirty = draft.trim() != saved
    val save = {
        scope.launch {
            prefs.setApiKey(draft)
            status = if (draft.isBlank()) "Key removed." else "Key saved."
        }
    }
    val test = {
        scope.launch {
            isTesting = true
            status = testKey(client = client, prefs = prefs, key = draft, shouldSave = isDirty)
            isTesting = false
        }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(KEY_GAP)) {
        if (hasIntro) {
            Text(
                "Jimaku (jimaku.cc) hosts Japanese subtitles for anime, dramas and tokusatsu. Downloading them needs " +
                    "the free API key from your Jimaku account.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        JimakuKeyField(value = draft, onValueChange = { draft = it }, onDone = { save() })
        Row(horizontalArrangement = Arrangement.spacedBy(KEY_GAP), verticalAlignment = Alignment.CenterVertically) {
            FilledTonalButton(enabled = isDirty, onClick = { save() }) { Text("Save") }
            TextButton(enabled = draft.isNotBlank() && !isTesting, onClick = { test() }) { Text("Test") }
            if (saved.isNotEmpty()) {
                TextButton(
                    onClick = {
                        draft = ""
                        save()
                    },
                ) { Text("Clear") }
            }
        }
        KeyStatus(status = status.orEmpty(), isTesting = isTesting)
        JimakuAccountLink()
    }
}

// One cheap search with [key]; a key that works is saved when it differs from the stored one.
private suspend fun testKey(client: JimakuClient, prefs: JimakuPrefs, key: String, shouldSave: Boolean): String {
    val result =
        try {
            client.search(apiKey = key, query = TEST_QUERY, isAnime = true)
            if (shouldSave) prefs.setApiKey(key)
            "The key works."
        } catch (e: JimakuException) {
            "${e.title}. ${e.advice}"
        }
    return result
}

/** A text button opening jimaku.cc/account, where Jimaku API keys are made. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
fun JimakuAccountLink(modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    TextButton(
        onClick = { runCatching { uriHandler.openUri(JimakuClient.ACCOUNT_URL) } },
        contentPadding = TIGHT_PADDING,
        modifier = modifier,
    ) { Text("Get a key at jimaku.cc/account") }
}

// The key field: hidden by default with an eye toggle; Done saves.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun JimakuKeyField(value: String, onValueChange: (String) -> Unit, onDone: () -> Unit) {
    var isRevealed by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text("Jimaku API key") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        visualTransformation = if (isRevealed) VisualTransformation.None else PasswordVisualTransformation(),
        supportingText = { Text("Stored encrypted on this device.") },
        trailingIcon = {
            IconButton(onClick = { isRevealed = !isRevealed }) {
                Icon(
                    if (isRevealed) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = if (isRevealed) "Hide key" else "Show key",
                )
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Suppress("FunctionName") // Composables are PascalCase.
@Composable
private fun KeyStatus(status: String, isTesting: Boolean) {
    if (isTesting) {
        CircularProgressIndicator(Modifier.size(SPINNER), strokeWidth = 2.dp)
    } else if (status.isNotEmpty()) {
        Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
