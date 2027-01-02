package io.github.wilsonnet.droidsentenceminer.ui.screens

import android.view.KeyEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import androidx.core.view.ViewCompat
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val KEY_STEP = 0.05f
private const val PERCENT = 100
private const val SHOWN_MS = 2_500L
private const val SLIDER_DP = 200
private const val LEVEL_DP = 48

/**
 * The computer's volume: a button with a slider. This device's volume keys move it too, as nothing
 * plays here; the slider then shows for a moment.
 */
@Composable
internal fun ComputerVolume(volume: Float, onChange: (Float) -> Unit, modifier: Modifier = Modifier) {
    var isOpen by remember { mutableStateOf(false) }
    val level = (volume * PERCENT).roundToInt()
    VolumeKeys { step ->
        isOpen = true
        onChange((volume + step).coerceIn(minimumValue = 0f, maximumValue = 1f))
    }
    LaunchedEffect(isOpen, volume) {
        delay(SHOWN_MS)
        isOpen = false
    }
    Box(modifier) {
        IconButton(onClick = { isOpen = !isOpen }) {
            val icon = if (level == 0) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp
            Icon(imageVector = icon, contentDescription = "Volume on the computer, $level %")
        }
        DropdownMenu(
            expanded = isOpen,
            onDismissRequest = { isOpen = false },
            // A focused menu would take the volume keys.
            properties = PopupProperties(focusable = false),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp)) {
                Slider(
                    value = volume,
                    onValueChange = onChange,
                    modifier = Modifier.width(SLIDER_DP.dp).semantics { contentDescription = "Volume on the computer" },
                )
                Text(text = "$level %", textAlign = TextAlign.End, modifier = Modifier.width(LEVEL_DP.dp))
            }
        }
    }
}

@Composable
private fun VolumeKeys(onStep: (Float) -> Unit) {
    val view = LocalView.current
    val step by rememberUpdatedState(onStep)
    DisposableEffect(view) {
        val listener =
            ViewCompat.OnUnhandledKeyEventListenerCompat { _, event ->
                val change =
                    when (event.keyCode) {
                        KeyEvent.KEYCODE_VOLUME_UP -> KEY_STEP
                        KeyEvent.KEYCODE_VOLUME_DOWN -> -KEY_STEP
                        else -> 0f
                    }
                if (change != 0f && event.action == KeyEvent.ACTION_DOWN) step(change)
                change != 0f
            }
        ViewCompat.addOnUnhandledKeyEventListener(view, listener)
        onDispose { ViewCompat.removeOnUnhandledKeyEventListener(view, listener) }
    }
}
