package io.github.wilsonnet.droidsentenceminer.localaudio

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.wilsonnet.droidsentenceminer.core.dataStore
import io.github.wilsonnet.droidsentenceminer.lang.Languages
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * The collection folder of one study language.
 *
 * @property language the study language's code.
 * @property uri the picked folder (a SAF tree URI), null until one is chosen.
 */
data class LocalAudioFolder(val language: String, val uri: String?)

/**
 * Settings → Advanced → Local audio. Each study language has its own collection folder (a
 * Japanese one, a French one…); the switches are shared.
 */
class LocalAudioPrefs(private val context: Context) {
    private val languageKey = stringPreferencesKey("language")
    private val enabledKey = booleanPreferencesKey("local_audio_enabled")
    private val serverKey = booleanPreferencesKey("local_audio_server")

    /** The study language's folder; changes when the study language does. */
    val folder: Flow<LocalAudioFolder> =
        context.dataStore.data.map { prefs ->
            val code = language(prefs)
            LocalAudioFolder(language = code, uri = prefs[folderKey(code)]?.takeIf(String::isNotBlank))
        }

    /** Cards take word audio from the collection first. On by default once a folder is picked. */
    val enabled: Flow<Boolean> = context.dataStore.data.map { it[enabledKey] != false }

    /** Answer Yomitan's custom audio URL on `127.0.0.1:5050`, like the Anki add-on. */
    val serverEnabled: Flow<Boolean> = context.dataStore.data.map { it[serverKey] == true }

    /** Stores the study language's folder ([uri] null forgets it). */
    suspend fun setFolder(uri: String?) {
        context.dataStore.edit { prefs ->
            val key = folderKey(language(prefs))
            if (uri == null) prefs.remove(key) else prefs[key] = uri
        }
    }

    /** Turns local word audio on cards on or off. */
    suspend fun setEnabled(isOn: Boolean) {
        context.dataStore.edit { it[enabledKey] = isOn }
    }

    /** Turns the Yomitan server on or off. */
    suspend fun setServerEnabled(isOn: Boolean) {
        context.dataStore.edit { it[serverKey] = isOn }
    }

    private fun language(prefs: Preferences): String = prefs[languageKey] ?: Languages.DEFAULT_CODE

    // Japanese keeps the key from before folders were per language.
    private fun folderKey(code: String): Preferences.Key<String> {
        val name = if (code == Languages.DEFAULT_CODE) FOLDER else "${FOLDER}_$code"
        return stringPreferencesKey(name)
    }

    private companion object {
        const val FOLDER = "local_audio_folder"
    }
}
