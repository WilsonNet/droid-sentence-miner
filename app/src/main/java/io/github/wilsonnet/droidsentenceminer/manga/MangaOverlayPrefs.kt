package io.github.wilsonnet.droidsentenceminer.manga

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.wilsonnet.droidsentenceminer.core.dataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Reader text-overlay settings beyond the overlay style itself.
 *
 * @property lettering how Paper and Ink letter text
 * @property isHidingSoundEffects whether blocks flagged as sound effects stay off the page
 */
data class MangaOverlaySettings(
    val lettering: MangaLetteringStyle = MangaLetteringStyle(),
    val isHidingSoundEffects: Boolean = true,
)

/** DataStore access for [MangaOverlaySettings]. */
class MangaOverlayPrefs(private val context: Context) {
    /** The current settings. */
    val settings: Flow<MangaOverlaySettings> = context.dataStore.data.map { read(it) }

    /** Reading mode for webtoons (tall images cut into strips), apart from the one for paged comics. */
    val webtoonMode: Flow<String?> = context.dataStore.data.map { it[WEBTOON_MODE] }

    /** Lettering typeface. */
    suspend fun setFont(font: MangaLetteringFont) {
        edit { it[FONT] = font.id }
    }

    /** Lettering weight. */
    suspend fun setWeight(weight: MangaLetteringWeight) {
        edit { it[WEIGHT] = weight.id }
    }

    /** Lettering size in percent of the page's own lettering. */
    suspend fun setSizePercent(percent: Int) {
        val clamped =
            percent.coerceIn(
                minimumValue = MangaLetteringStyle.MIN_SIZE_PERCENT,
                maximumValue = MangaLetteringStyle.MAX_SIZE_PERCENT,
            )
        edit { it[SIZE] = clamped }
    }

    /** Paper and ink grain. */
    suspend fun setTextured(isTextured: Boolean) {
        edit { it[TEXTURE] = isTextured }
    }

    /** Saves [webtoonMode]. */
    suspend fun setWebtoonMode(mode: MangaReadingMode) {
        edit { it[WEBTOON_MODE] = mode.id }
    }

    /** Hide blocks flagged as sound effects. */
    suspend fun setHidingSoundEffects(isHiding: Boolean) {
        edit { it[HIDE_SFX] = isHiding }
    }

    private fun read(prefs: Preferences): MangaOverlaySettings {
        val lettering =
            MangaLetteringStyle(
                font = MangaLetteringFont.fromId(prefs[FONT]),
                weight = MangaLetteringWeight.fromId(prefs[WEIGHT]),
                sizePercent = prefs[SIZE] ?: MangaLetteringStyle.DEFAULT_SIZE_PERCENT,
                isTextured = prefs[TEXTURE] != false,
            )
        return MangaOverlaySettings(lettering = lettering, isHidingSoundEffects = prefs[HIDE_SFX] != false)
    }

    private suspend fun edit(change: (MutablePreferences) -> Unit) {
        context.dataStore.edit { change(it) }
    }

    // Preference keys.
    private companion object {
        val FONT = stringPreferencesKey("manga_lettering_font")
        val WEIGHT = stringPreferencesKey("manga_lettering_weight")
        val SIZE = intPreferencesKey("manga_lettering_size")
        val TEXTURE = booleanPreferencesKey("manga_lettering_texture")
        val HIDE_SFX = booleanPreferencesKey("manga_hide_sfx")
        val WEBTOON_MODE = stringPreferencesKey("webtoon_reading_mode")
    }
}

/**
 * Everything the reader needs to draw OCR text over a page.
 *
 * @property style how text boxes draw
 * @property settings lettering and sound-effect settings
 */
data class MangaOverlay(val style: MangaOverlayStyle, val settings: MangaOverlaySettings = MangaOverlaySettings()) {
    /** True when text is re-lettered on patches (Paper, Ink). */
    val isLettered: Boolean get() = style == MangaOverlayStyle.LIGHT_BOX || style == MangaOverlayStyle.DARK_BOX
}

/** True when [block] stays off the page (a sound effect while they're hidden, outside box editing). */
fun MangaOverlay.isHiding(block: MangaBlock, isEditMode: Boolean): Boolean =
    block.isSoundEffect && settings.isHidingSoundEffects && !isEditMode
