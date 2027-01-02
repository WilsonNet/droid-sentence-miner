package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.remote.player.PlayerLink
import io.github.wilsonnet.droidsentenceminer.remote.player.PlayerState

/** What to do on the computer until a video plays there. */
@Composable
internal fun ComputerPlayerConnect(state: PlayerState, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val address = state.address
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.verticalScroll(rememberScrollState()).padding(24.dp),
    ) {
        Text(
            text = if (state.isConnected) "Open a video on your computer" else "Open the player on your computer",
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            text =
            if (state.isConnected) {
                "The player is connected. Drop a video or a whole folder on it, or choose one there."
            } else {
                "Your video files play in the computer's browser. Their lines show here, to read, look up and mine."
            },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        when {
            state.isConnected -> {
                // Nothing more to do here.
            }

            state.isPortTaken -> {
                RemoteProblem("Another app on this device uses port ${PlayerLink.PORT}. Close it, then try again.", onRetry)
            }

            address == null -> {
                RemoteProblem("This device isn't on a local network. Join the computer's Wi-Fi, then try again.", onRetry)
            }

            else -> {
                PlayerSteps(address)
            }
        }
    }
}

@Composable
private fun PlayerSteps(address: String) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                RemoteStep(number = 1, text = "On the computer, open this address in Chrome, Edge or another Chromium browser:")
                RemoteAddressText(address)
                AddressButtons(address)
                RemoteStep(number = 2, text = "Drop a video or a folder on the page.")
            }
        }
        Text(
            text =
            "Both devices must be on the same network. The address works while this screen is open, and for ten minutes after. " +
                "Your videos stay on the computer.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
