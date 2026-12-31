package io.github.wilsonnet.droidsentenceminer.remote

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.SecureRandom

/** Remote control settings, in their own SharedPreferences file (read synchronously). */
class RemotePrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("remote", Context.MODE_PRIVATE)
    private val mutablePauseOnLookup = MutableStateFlow(prefs.getBoolean(KEY_PAUSE, true))

    /** Pause the video on the computer while a definition is open. */
    val pauseOnLookup: StateFlow<Boolean> = mutablePauseOnLookup.asStateFlow()

    /** The secret part of the address asbplayer connects to; made once per install. */
    val token: String by lazy {
        prefs.getString(KEY_TOKEN, null) ?: newToken().also { made -> prefs.edit { putString(KEY_TOKEN, made) } }
    }

    /** Stores [pauseOnLookup]. */
    fun setPauseOnLookup(isOn: Boolean) {
        mutablePauseOnLookup.value = isOn
        prefs.edit { putBoolean(KEY_PAUSE, isOn) }
    }

    private fun newToken(): String {
        val random = SecureRandom()
        return String(CharArray(TOKEN_LENGTH) { ALPHABET[random.nextInt(ALPHABET.length)] })
    }

    private companion object {
        const val KEY_PAUSE = "pause_on_lookup"
        const val KEY_TOKEN = "token"
        const val TOKEN_LENGTH = 8

        // Typed by hand on the computer: no characters that look alike.
        const val ALPHABET = "abcdefghjkmnpqrstuvwxyz23456789"
    }
}
