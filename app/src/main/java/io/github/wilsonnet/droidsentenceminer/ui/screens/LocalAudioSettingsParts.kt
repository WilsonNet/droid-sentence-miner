package io.github.wilsonnet.droidsentenceminer.ui.screens

import android.media.MediaPlayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.localaudio.LocalAudio
import io.github.wilsonnet.droidsentenceminer.localaudio.LocalAudioClip
import io.github.wilsonnet.droidsentenceminer.localaudio.LocalAudioServer
import kotlinx.coroutines.launch
import java.io.File

// The URL to paste into Yomitan, and whether the port could be opened.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun ServerDetails(isServing: Boolean) {
    val clipboard = LocalClipboardManager.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Hint("In Yomitan: Settings → Audio → Configure audio playback sources → Custom URL (JSON):")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = LocalAudioServer.YOMITAN_URL,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { clipboard.setText(AnnotatedString(LocalAudioServer.YOMITAN_URL)) }) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Copy the Yomitan URL")
            }
        }
        if (!isServing) {
            Text(
                "Port ${LocalAudioServer.PORT} is in use (the Anki add-on or another app). Stop it and turn this off and on.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

// Type a word, hear what a card would get.
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
internal fun TryWord(localAudio: LocalAudio) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var word by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<String?>(null) }
    val player = remember { mutableStateOf<MediaPlayer?>(null) }
    DisposableEffect(Unit) { onDispose { player.value?.release() } }
    val play = {
        val term = word.trim()
        if (term.isNotEmpty()) {
            scope.launch {
                val clip = localAudio.library.firstClip(term = term, reading = null)
                result = clip?.name ?: "No recording of $term in the collection."
                if (clip != null) player.value = playClip(context.cacheDir, clip, player.value)
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = word,
            onValueChange = { word = it },
            label = { Text("Try a word") },
            placeholder = { Text("猫") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { play() }),
            trailingIcon = {
                IconButton(onClick = { play() }, enabled = word.isNotBlank()) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Play the first recording")
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        result?.let { Hint(it) }
    }
}

// Plays [clip] from a cache file (MediaPlayer reads Ogg Opus, MP3, AAC), releasing the previous player.
private fun playClip(cacheDir: File, clip: LocalAudioClip, previous: MediaPlayer?): MediaPlayer {
    previous?.release()
    val file = File(cacheDir, "local-audio-test.${clip.extension}")
    file.writeBytes(clip.bytes)
    return MediaPlayer().apply {
        setDataSource(file.path)
        setOnPreparedListener { it.start() }
        prepareAsync()
    }
}
