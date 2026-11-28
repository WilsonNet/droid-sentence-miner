package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.wilsonnet.droidsentenceminer.video.player.VideoSession

/** Automatic sync (audio / reference subtitle). Wired to the sync engine on merge. */
@Suppress("FunctionName") // Composables are PascalCase.
@Composable
fun VideoAutoSyncSection(session: VideoSession, modifier: Modifier = Modifier) {
    Text(
        "Auto sync: coming with the sync engine (${session.source.title})",
        style = MaterialTheme.typography.bodySmall,
        modifier = modifier,
    )
}
