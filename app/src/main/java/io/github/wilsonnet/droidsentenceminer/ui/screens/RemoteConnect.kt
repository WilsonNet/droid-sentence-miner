package io.github.wilsonnet.droidsentenceminer.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.remote.asbplayer.AsbRemoteState
import io.github.wilsonnet.droidsentenceminer.remote.asbplayer.AsbplayerLink

/** What to do on the computer so asbplayer connects, until it does. */
@Composable
internal fun RemoteConnect(state: AsbRemoteState, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val address = state.address
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.verticalScroll(rememberScrollState()).padding(24.dp),
    ) {
        Text(text = "Connect asbplayer", style = MaterialTheme.typography.headlineSmall)
        Text(
            text = "Your video plays in the computer's browser. Its lines show here, to read, look up and mine.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        when {
            state.isPortTaken -> {
                RemoteProblem("Another app on this device uses port ${AsbplayerLink.PORT}. Close it, then try again.", onRetry)
            }

            address == null -> {
                RemoteProblem("This device isn't on a local network. Join the computer's Wi-Fi, then try again.", onRetry)
            }

            else -> {
                Steps(address)
            }
        }
    }
}

/** Why nothing can connect, and a way to try again. */
@Composable
internal fun RemoteProblem(text: String, onRetry: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(text = text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
        FilledTonalButton(onClick = onRetry) { Text("Try again") }
    }
}

@Composable
private fun Steps(address: String) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        StepsCard(address)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            Text(text = "Waiting for asbplayer. It tries every 10 seconds.", style = MaterialTheme.typography.bodyMedium)
        }
        Text(
            text =
            "Both devices must be on the same network. If it stops connecting, the router gave this device a new address: " +
                "set the URL again. While it is set, asbplayer's Anki add-on isn't connected.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StepsCard(address: String) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            RemoteStep(number = 1, text = "On the computer, open asbplayer's settings, then Misc.")
            RemoteStep(number = 2, text = "Turn on the WebSocket client.")
            RemoteStep(number = 3, text = "Set the server URL to:")
            RemoteAddressText(address)
            AddressButtons(address)
        }
    }
}

/** Copy and share for [address]. */
@Composable
internal fun AddressButtons(address: String) {
    val context = LocalContext.current
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(onClick = { copy(context, address) }) { Text("Copy") }
        OutlinedButton(onClick = { share(context, address) }) { Text("Send to computer") }
    }
}

/** What to type on the computer. */
@Composable
internal fun RemoteAddressText(address: String) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface) {
        SelectionContainer(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(text = address, style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Monospace)
        }
    }
}

/** One numbered step. */
@Composable
internal fun RemoteStep(number: Int, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(text = "$number", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Text(text = text, style = MaterialTheme.typography.bodyLarge)
    }
}

private fun copy(context: Context, address: String) {
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("address", address))
}

private fun share(context: Context, address: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, address)
    context.startActivity(Intent.createChooser(send, null))
}
