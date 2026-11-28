package io.github.wilsonnet.droidsentenceminer.video.jimaku

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.wilsonnet.droidsentenceminer.ai.AiKeyStore
import io.github.wilsonnet.droidsentenceminer.core.dataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Jimaku settings in the app's DataStore (own `jimaku_*` keys): the API key, encrypted with the
 * Android Keystore like the AI keys ([AiKeyStore]), and whether the last search was for anime.
 */
class JimakuPrefs(context: Context) {
    private val store = context.applicationContext.dataStore

    /** The API key, decrypted; empty when none is saved (or the Keystore was reset). */
    val apiKey: Flow<String> = store.data.map { AiKeyStore.decrypt(it[API_KEY]) }

    /** Search anime (true, Jimaku's default) or live-action shows (false). */
    val searchesAnime: Flow<Boolean> = store.data.map { it[IS_ANIME] != false }

    /** The saved key, read once. */
    suspend fun currentKey(): String = apiKey.first()

    /** Saves [key] (trimmed); blank removes it. */
    suspend fun setApiKey(key: String) {
        val trimmed = key.trim()
        val encrypted = if (trimmed.isEmpty()) "" else AiKeyStore.encrypt(trimmed)
        store.edit { prefs ->
            if (encrypted.isEmpty()) prefs.remove(API_KEY) else prefs[API_KEY] = encrypted
        }
    }

    /** Remembers the anime/live-action choice for the next search. */
    suspend fun setAnime(isAnime: Boolean) {
        store.edit { it[IS_ANIME] = isAnime }
    }

    private companion object {
        val API_KEY = stringPreferencesKey("jimaku_api_key")
        val IS_ANIME = booleanPreferencesKey("jimaku_anime")
    }
}
