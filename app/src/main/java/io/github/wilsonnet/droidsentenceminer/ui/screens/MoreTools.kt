package io.github.wilsonnet.droidsentenceminer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.wilsonnet.droidsentenceminer.PAGE_ASBPLAYER
import io.github.wilsonnet.droidsentenceminer.PAGE_COMPUTER_PLAYER

/** The tools above the settings on *More*: remote controls, one row per player. */
@Composable
internal fun MoreTools(onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(text = "Remote control", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        ToolCard(
            icon = Icons.Default.Computer,
            title = "Videos on your computer",
            detail = "Play its video files in its browser: read, look up and mine their lines here",
            onClick = { onOpen(PAGE_COMPUTER_PLAYER) },
        )
        ToolCard(
            icon = Icons.Default.SettingsRemote,
            title = "asbplayer",
            detail = "Netflix and other video on your computer: read, look up and mine its lines here",
            onClick = { onOpen(PAGE_ASBPLAYER) },
        )
    }
}

@Composable
private fun ToolCard(icon: ImageVector, title: String, detail: String, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(16.dp),
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            ToolText(title = title, detail = detail, modifier = Modifier.weight(1f))
            Icon(imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}

@Composable
private fun ToolText(title: String, detail: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(
            text = detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
