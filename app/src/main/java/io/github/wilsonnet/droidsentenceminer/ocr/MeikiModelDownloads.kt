package io.github.wilsonnet.droidsentenceminer.ocr

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Process-wide state of the Japanese meikiocr model download ([MeikiModels]), so progress survives
 * switching tabs between Home and Settings.
 */
object MeikiModelDownloads {
    /**
     * Download state shown by the Home setup guide and Settings.
     *
     * @property isInstalled True when both ONNX model files are present on disk.
     * @property progress Download progress 0..100 while active, else null.
     * @property error Last failure message, cleared on the next attempt.
     */
    data class State(val isInstalled: Boolean = false, val progress: Int? = null, val error: String? = null)

    private val _state = MutableStateFlow(State())

    /** Current download state. */
    val state: StateFlow<State> = _state.asStateFlow()

    /** Re-reads whether the meikiocr models are installed on disk. */
    fun refresh(context: Context) {
        if (_state.value.progress == null) {
            _state.value = _state.value.copy(isInstalled = MeikiModels.installed(context))
        }
    }

    /** Starts downloading the meikiocr models on [scope] unless a download is already running. */
    fun start(context: Context, scope: CoroutineScope) {
        if (_state.value.progress != null) return
        _state.value = State(isInstalled = false, progress = 0)
        scope.launch {
            val error =
                MeikiModels.download(context = context) { percent ->
                    _state.value = _state.value.copy(progress = percent)
                }
            _state.value = State(isInstalled = MeikiModels.installed(context), progress = null, error = error)
        }
    }
}
