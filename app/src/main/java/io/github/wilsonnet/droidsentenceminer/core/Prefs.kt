package io.github.wilsonnet.droidsentenceminer.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.wilsonnet.droidsentenceminer.anki.FrequencyPlacement
import io.github.wilsonnet.droidsentenceminer.audio.MicCalibration
import io.github.wilsonnet.droidsentenceminer.audio.MicEqProfile
import io.github.wilsonnet.droidsentenceminer.audio.MicFx
import io.github.wilsonnet.droidsentenceminer.lang.Languages
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "dsm_settings")

class DsmPrefs(private val context: Context) {
    private object Keys {
        val language = stringPreferencesKey("language")
        val ankiProvider = stringPreferencesKey("anki_provider")
        val ankiConnectUrl = stringPreferencesKey("anki_connect_url")
        val ankiDeck = stringPreferencesKey("anki_deck")
        val ankiModel = stringPreferencesKey("anki_model")
        val ankiTags = stringPreferencesKey("anki_tags")
        val ankiIncludeImage = booleanPreferencesKey("anki_include_image")
        val ankiImageMaxHeight = intPreferencesKey("anki_image_max_height")
        val ankiFieldMaps = stringPreferencesKey("anki_field_maps")
        val ankiFrequencyField = stringPreferencesKey("anki_frequency_field")
        val ankiFrequencyBefore = booleanPreferencesKey("anki_frequency_before")
        val ankiCardFrequencyDicts = stringSetPreferencesKey("anki_card_frequency_dicts")
        val ankiAnkiDroidPermissionRequested = booleanPreferencesKey("anki_permission_requested")

        val ocrTwoPass = booleanPreferencesKey("ocr_two_pass")
        val ocrDropNoise = booleanPreferencesKey("ocr_drop_noise")
        val ocrEngine = stringPreferencesKey("ocr_engine")
        val audioEnabled = booleanPreferencesKey("audio_enabled")
        val audioTrim = booleanPreferencesKey("audio_trim")
        val audioMicFallback = booleanPreferencesKey("audio_mic_fallback")
        val audioNormalize = booleanPreferencesKey("audio_normalize")
        val audioNoiseSuppression = booleanPreferencesKey("audio_noise_suppression")
        val audioMicCompressor = booleanPreferencesKey("audio_mic_compressor")
        val audioMicEq = booleanPreferencesKey("audio_mic_eq")
        val audioMicEqProfile = stringPreferencesKey("audio_mic_eq_profile")
        val wordAudio = booleanPreferencesKey("word_audio")
        val appUpdateCheck = booleanPreferencesKey("app_update_check")
        val whatsNewSeen = stringPreferencesKey("whats_new_seen")
        /** Legacy on/off for [GlossaryMode.FIRST]; read only when [glossaryMode] was never set. */
        val glossaryFirstDictionary = booleanPreferencesKey("glossary_first_dictionary")
        val glossaryMode = stringPreferencesKey("glossary_mode")
        val wordAudioCustomUrl = stringPreferencesKey("word_audio_custom_url")
        val audioBufferSeconds = intPreferencesKey("audio_buffer_seconds")
        val clipBeforeMs = intPreferencesKey("clip_before_ms")
        val clipAfterMs = intPreferencesKey("clip_after_ms")
        val autoOcrIntervalMs = intPreferencesKey("auto_ocr_interval_ms")
        val autoAreasPortrait = stringPreferencesKey("auto_areas_portrait")
        val autoAreasLandscape = stringPreferencesKey("auto_areas_landscape")
        val liveTextWindow = booleanPreferencesKey("live_text_window")
        val screenDictionary = booleanPreferencesKey("screen_dictionary")
        val bubbleMode = stringPreferencesKey("bubble_mode")
        val pauseOnLookup = booleanPreferencesKey("pause_on_lookup")
        val liveWindowX = intPreferencesKey("live_window_x")
        val liveWindowY = intPreferencesKey("live_window_y")
        val liveWindowMode = stringPreferencesKey("live_window_mode")
        val liveWindowWidthDp = intPreferencesKey("live_window_width_dp")
        val liveWindowHeightDp = intPreferencesKey("live_window_height_dp")
        val liveWindowXLand = intPreferencesKey("live_window_x_land")
        val liveWindowYLand = intPreferencesKey("live_window_y_land")
        val liveWindowWidthDpLand = intPreferencesKey("live_window_width_dp_land")
        val liveWindowHeightDpLand = intPreferencesKey("live_window_height_dp_land")

        val captureLeft = floatPreferencesKey("capture_left")
        val captureTop = floatPreferencesKey("capture_top")
        val captureRight = floatPreferencesKey("capture_right")
        val captureBottom = floatPreferencesKey("capture_bottom")

        val bubbleX = intPreferencesKey("bubble_x")
        val bubbleY = intPreferencesKey("bubble_y")

        val overlayRunning = booleanPreferencesKey("overlay_running")
        val lastScan = stringPreferencesKey("last_scan")
        val driveRecent = stringPreferencesKey("drive_recent")
        val mangaDriveRecent = stringPreferencesKey("manga_drive_recent")
        val mangaReadingMode = stringPreferencesKey("manga_reading_mode")
        val mangaDirection = stringPreferencesKey("manga_direction")
        val mangaCoverOffset = booleanPreferencesKey("manga_cover_offset")
        val mangaOverlayStyle = stringPreferencesKey("manga_overlay_style")
        val mangaShowBorders = booleanPreferencesKey("manga_show_borders")
        val mangaTapZone = stringPreferencesKey("manga_tap_zone")
        val mangaCropPanelOnMine = booleanPreferencesKey("manga_crop_panel_on_mine")
        val mangaPreloadOcr = booleanPreferencesKey("manga_preload_ocr")
        val mangaPageFilter = stringPreferencesKey("manga_page_filter")
        val mangaAiUpscale = booleanPreferencesKey("manga_ai_upscale")
        val mangaOcrMode = stringPreferencesKey("manga_ocr_mode")
    }

    /** The study language's code ([io.github.wilsonnet.droidsentenceminer.lang.Languages]); null until picked. */
    val language: Flow<String?> = context.dataStore.data.map { it[Keys.language] }
    suspend fun setLanguage(code: String) = edit { it[Keys.language] = code }

    val ankiProvider: Flow<String> = context.dataStore.data.map { it[Keys.ankiProvider] ?: PROVIDER_ANKIDROID }
    val ankiConnectUrl: Flow<String> = context.dataStore.data.map { it[Keys.ankiConnectUrl] ?: DEFAULT_CONNECT_URL }

    /** The study language's deck (per language, like note type, tags and card contents; Japanese keeps the original keys). */
    val ankiDeck: Flow<String> = context.dataStore.data.map { it[perLanguage(Keys.ankiDeck, it)] ?: defaultDeck(studyLanguage(it)) }

    /** The study language's note type: an English card has other fields (IPA, no pitch graph). */
    val ankiModel: Flow<String> = context.dataStore.data.map { it[perLanguage(Keys.ankiModel, it)] ?: defaultModel(studyLanguage(it)) }

    /** The study language's card tags. */
    val ankiTags: Flow<String> = context.dataStore.data.map { it[perLanguage(Keys.ankiTags, it)] ?: DEFAULT_TAGS }

    val ankiIncludeImage: Flow<Boolean> = context.dataStore.data.map { it[Keys.ankiIncludeImage] ?: true }
    /** Max height in px of the card picture (aspect ratio kept, never upscaled); 0 = original size. */
    val ankiImageMaxHeight: Flow<Int> = context.dataStore.data.map { it[Keys.ankiImageMaxHeight] ?: DEFAULT_IMAGE_MAX_HEIGHT }
    val ankiPermissionRequested: Flow<Boolean> = context.dataStore.data.map { it[Keys.ankiAnkiDroidPermissionRequested] ?: false }

    val ocrTwoPass: Flow<Boolean> = context.dataStore.data.map { it[Keys.ocrTwoPass] ?: true }
    val ocrDropNoise: Flow<Boolean> = context.dataStore.data.map { it[Keys.ocrDropNoise] ?: true }

    /** [ENGINE_MEIKI] (game-trained, needs a model download) or [ENGINE_MLKIT]. */
    val ocrEngine: Flow<String> = context.dataStore.data.map { it[Keys.ocrEngine] ?: ENGINE_MEIKI }
    val audioEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.audioEnabled] ?: true }
    // Off by default: energy VAD can't separate voice from loud BGM/ambience reliably.
    val audioTrim: Flow<Boolean> = context.dataStore.data.map { it[Keys.audioTrim] ?: false }
    val wordAudio: Flow<Boolean> = context.dataStore.data.map { it[Keys.wordAudio] ?: true }
    /** Release builds look for a newer GitHub release when Home opens (update/AppUpdater). */
    val appUpdateCheck: Flow<Boolean> = context.dataStore.data.map { it[Keys.appUpdateCheck] ?: true }

    /** App version (`name+code`) whose *What's new* notes were dismissed; null before the first one. */
    val whatsNewSeen: Flow<String?> = context.dataStore.data.map { it[Keys.whatsNewSeen] }

    /** Record the microphone when the playing app blocks audio capture (see AudioCaptureManager). */
    val audioMicFallback: Flow<Boolean> = context.dataStore.data.map { it[Keys.audioMicFallback] ?: false }

    /** Bring every sentence clip to the same loudness (AudioPcm.normalize). */
    val audioNormalize: Flow<Boolean> = context.dataStore.data.map { it[Keys.audioNormalize] ?: true }

    /** Android's NoiseSuppressor on the microphone fallback. */
    val audioNoiseSuppression: Flow<Boolean> = context.dataStore.data.map { it[Keys.audioNoiseSuppression] ?: true }
    val audioMicCompressor: Flow<Boolean> = context.dataStore.data.map { it[Keys.audioMicCompressor] ?: true }

    /** High-pass + calibrated speaker correction on the microphone fallback (MicFxChain). */
    val audioMicEq: Flow<Boolean> = context.dataStore.data.map { it[Keys.audioMicEq] ?: true }

    /** The calibration (MicCalibration), only if it was measured on this device model. */
    val audioMicEqProfile: Flow<MicEqProfile?> = context.dataStore.data.map { prefs ->
        MicEqProfile.decode(prefs[Keys.audioMicEqProfile])?.takeIf { it.model == MicCalibration.deviceModel() }
    }

    /** Everything the microphone fallback chain needs, as one value the service can compare. */
    val audioMicFx: Flow<MicFx> = context.dataStore.data.map { prefs ->
        MicFx(
            noiseSuppression = prefs[Keys.audioNoiseSuppression] ?: true,
            eq = prefs[Keys.audioMicEq] ?: true,
            profile = MicEqProfile.decode(prefs[Keys.audioMicEqProfile])?.takeIf { it.model == MicCalibration.deviceModel() },
            compressor = prefs[Keys.audioMicCompressor] ?: true,
        )
    }.distinctUntilChanged()

    /** Where the card's frequency list also goes, besides a Frequency field (default: nowhere). */
    val frequencyPlacement: Flow<FrequencyPlacement> =
        context.dataStore.data.map { prefs ->
            FrequencyPlacement(target = prefs[Keys.ankiFrequencyField].orEmpty(), isBefore = prefs[Keys.ankiFrequencyBefore] != false)
        }

    /**
     * Frequency dictionaries whose numbers go on cards (Frequency, FreqSort, the placed list), by
     * base title (`YomitanImporter.baseDictionaryTitle`); null = every one, including ones installed later.
     */
    val cardFrequencyDictionaries: Flow<Set<String>?> = context.dataStore.data.map { it[Keys.ankiCardFrequencyDicts] }

    /** Which dictionaries the card's glossary holds and whether it names them (Yomitan's glossary markers). */
    val glossaryMode: Flow<GlossaryMode> = context.dataStore.data.map { prefs ->
        GlossaryMode.fromId(prefs[Keys.glossaryMode])
            ?: if (prefs[Keys.glossaryFirstDictionary] == true) GlossaryMode.FIRST else GlossaryMode.DEFAULT
    }

    /** Yomitan-style custom audio URL with {term} and {reading}; tried before the built-in sources. */
    val wordAudioCustomUrl: Flow<String> = context.dataStore.data.map { it[Keys.wordAudioCustomUrl] ?: "" }
    val audioBufferSeconds: Flow<Int> = context.dataStore.data.map { it[Keys.audioBufferSeconds] ?: DEFAULT_AUDIO_BUFFER_SECONDS }
    val clipBeforeMs: Flow<Int> = context.dataStore.data.map { it[Keys.clipBeforeMs] ?: 500 }
    val clipAfterMs: Flow<Int> = context.dataStore.data.map { it[Keys.clipAfterMs] ?: 500 }
    val autoOcrIntervalMs: Flow<Int> = context.dataStore.data.map { it[Keys.autoOcrIntervalMs] ?: 400 }
    val liveTextWindow: Flow<Boolean> = context.dataStore.data.map { it[Keys.liveTextWindow] ?: true }

    /** Google Drive links opened on the Manga page, newest first, as (link, name). */
    val mangaDriveRecent: Flow<List<Pair<String, String>>> =
        context.dataStore.data.map { parseDriveRecent(it[Keys.mangaDriveRecent]) }

    /** Saved manga reader layout mode id ([io.github.wilsonnet.droidsentenceminer.manga.MangaReadingMode]). */
    val mangaReadingMode: Flow<String?> = context.dataStore.data.map { it[Keys.mangaReadingMode] }

    /** Saved manga reader paging direction id ([io.github.wilsonnet.droidsentenceminer.manga.MangaDirection]). */
    val mangaDirection: Flow<String?> = context.dataStore.data.map { it[Keys.mangaDirection] }

    /** Whether page 1 stands alone in double-page manga spreads. */
    val mangaCoverOffset: Flow<Boolean> = context.dataStore.data.map { it[Keys.mangaCoverOffset] != false }

    /** Saved manga text overlay style id ([io.github.wilsonnet.droidsentenceminer.manga.MangaOverlayStyle]). */
    val mangaOverlayStyle: Flow<String?> = context.dataStore.data.map { it[Keys.mangaOverlayStyle] }

    /** Whether subtle borders outline clickable OCR bubbles in the manga reader. */
    val mangaShowBorders: Flow<Boolean> = context.dataStore.data.map { it[Keys.mangaShowBorders] != false }

    /** Saved manga tap-zone navigation preset id ([io.github.wilsonnet.droidsentenceminer.manga.MangaTapZone]). */
    val mangaTapZone: Flow<String?> = context.dataStore.data.map { it[Keys.mangaTapZone] }

    /** Opens the panel cropper automatically when mining from the manga reader (on by default). */
    val mangaCropPanelOnMine: Flow<Boolean> = context.dataStore.data.map { it[Keys.mangaCropPanelOnMine] != false }

    /** Whether adjacent manga pages run OCR ahead of time when no `.mokuro` is present. */
    val mangaPreloadOcr: Flow<Boolean> = context.dataStore.data.map { it[Keys.mangaPreloadOcr] != false }

    /** Saved manga page filter id ([io.github.wilsonnet.droidsentenceminer.manga.MangaPageFilter]); null = default. */
    val mangaPageFilter: Flow<String?> = context.dataStore.data.map { it[Keys.mangaPageFilter] }

    /** Whether the manga page filter runs the Anime4K AI 2x upscaler on small pages (default on). */
    val mangaAiUpscale: Flow<Boolean> = context.dataStore.data.map { it[Keys.mangaAiUpscale] != false }

    /** Saved manga OCR engine mode id ([io.github.wilsonnet.droidsentenceminer.manga.MangaOcrMode]). */
    val mangaOcrMode: Flow<String?> = context.dataStore.data.map { it[Keys.mangaOcrMode] }
    /** Live text window position in px, per orientation (a portrait spot is wrong in landscape). */
    fun liveWindowPosition(landscape: Boolean): Flow<Pair<Int, Int>?> = context.dataStore.data.map {
        val x = it[if (landscape) Keys.liveWindowXLand else Keys.liveWindowX] ?: return@map null
        val y = it[if (landscape) Keys.liveWindowYLand else Keys.liveWindowY] ?: return@map null
        x to y
    }

    fun autoAreas(landscape: Boolean): Flow<List<io.github.wilsonnet.droidsentenceminer.capture.TextArea>> =
        context.dataStore.data.map {
            io.github.wilsonnet.droidsentenceminer.capture.TextArea.decode(
                it[if (landscape) Keys.autoAreasLandscape else Keys.autoAreasPortrait],
            )
        }

    suspend fun setAutoAreas(landscape: Boolean, areas: List<io.github.wilsonnet.droidsentenceminer.capture.TextArea>) = edit {
        it[if (landscape) Keys.autoAreasLandscape else Keys.autoAreasPortrait] =
            io.github.wilsonnet.droidsentenceminer.capture.TextArea.encode(areas)
    }

    suspend fun setLiveTextWindow(value: Boolean) = edit { it[Keys.liveTextWindow] = value }

    /** Tap the real on-screen text (over any app) to look it up while auto OCR runs. */
    val screenDictionary: Flow<Boolean> = context.dataStore.data.map { it[Keys.screenDictionary] ?: true }
    suspend fun setScreenDictionary(value: Boolean) = edit { it[Keys.screenDictionary] = value }

    /** Pause the playing video while a screen-dictionary lookup is open. */
    val pauseOnLookup: Flow<Boolean> = context.dataStore.data.map { it[Keys.pauseOnLookup] ?: true }
    suspend fun setPauseOnLookup(value: Boolean) = edit { it[Keys.pauseOnLookup] = value }
    suspend fun setLiveWindowPosition(landscape: Boolean, x: Int, y: Int) = edit {
        it[if (landscape) Keys.liveWindowXLand else Keys.liveWindowX] = x
        it[if (landscape) Keys.liveWindowYLand else Keys.liveWindowY] = y
    }

    /** What a bubble tap does: an `overlay.BubbleMode` name (quick, region); quick lookup by default. */
    val bubbleMode: Flow<String?> = context.dataStore.data.map { it[Keys.bubbleMode] }
    suspend fun setBubbleMode(value: String) = edit { it[Keys.bubbleMode] = value }

    /** Live text window mode: an `overlay.LiveMode` name (compact, normal, fullscreen). */
    val liveWindowMode: Flow<String?> = context.dataStore.data.map { it[Keys.liveWindowMode] }
    suspend fun setLiveWindowMode(value: String) = edit { it[Keys.liveWindowMode] = value }

    /** Live text window size in dp (normal mode; compact keeps the width), per orientation. */
    fun liveWindowSizeDp(landscape: Boolean): Flow<Pair<Int, Int>?> = context.dataStore.data.map {
        val w = it[if (landscape) Keys.liveWindowWidthDpLand else Keys.liveWindowWidthDp] ?: return@map null
        val h = it[if (landscape) Keys.liveWindowHeightDpLand else Keys.liveWindowHeightDp] ?: return@map null
        w to h
    }
    suspend fun setLiveWindowSizeDp(landscape: Boolean, width: Int, height: Int) = edit {
        it[if (landscape) Keys.liveWindowWidthDpLand else Keys.liveWindowWidthDp] = width
        it[if (landscape) Keys.liveWindowHeightDpLand else Keys.liveWindowHeightDp] = height
    }

    val captureRegion: Flow<CaptureRegion> = context.dataStore.data.map {
        CaptureRegion(
            left = it[Keys.captureLeft] ?: 0.06f,
            top = it[Keys.captureTop] ?: 0.62f,
            right = it[Keys.captureRight] ?: 0.94f,
            bottom = it[Keys.captureBottom] ?: 0.82f,
        )
    }

    val bubblePosition: Flow<Pair<Int, Int>?> = context.dataStore.data.map {
        val x = it[Keys.bubbleX] ?: return@map null
        val y = it[Keys.bubbleY] ?: return@map null
        x to y
    }

    val overlayRunning: Flow<Boolean> = context.dataStore.data.map { it[Keys.overlayRunning] ?: false }
    val lastScanText: Flow<String> = context.dataStore.data.map { it[Keys.lastScan] ?: "" }

    suspend fun setAnkiProvider(value: String) = edit { it[Keys.ankiProvider] = value }
    suspend fun setAnkiConnectUrl(value: String) = edit { it[Keys.ankiConnectUrl] = value.trim() }
    suspend fun setAnkiDeck(value: String) = edit { it[perLanguage(Keys.ankiDeck, it)] = value.trim() }
    suspend fun setAnkiModel(value: String) = edit { it[perLanguage(Keys.ankiModel, it)] = value.trim() }
    suspend fun setAnkiTags(value: String) = edit { it[perLanguage(Keys.ankiTags, it)] = value }

    suspend fun setAnkiIncludeImage(value: Boolean) = edit { it[Keys.ankiIncludeImage] = value }
    suspend fun setAnkiImageMaxHeight(value: Int) = edit { it[Keys.ankiImageMaxHeight] = value.coerceAtLeast(0) }
    /** Mapping picked in Settings → Anki → Fields for note type [model] (field -> CardFields name, "" = empty); null = automatic. */
    suspend fun ankiFieldMap(model: String): Map<String, String>? =
        parseFieldMaps(context.dataStore.data.first()[Keys.ankiFieldMaps])[model]

    suspend fun setAnkiFieldMap(model: String, map: Map<String, String>?) = edit {
        val all = parseFieldMaps(it[Keys.ankiFieldMaps]).toMutableMap()
        if (map == null) all.remove(model) else all[model] = map
        it[Keys.ankiFieldMaps] = Json.encodeToString<Map<String, Map<String, String>>>(all)
    }

    /** Google Drive links opened on the Dictionaries page, newest first, as (link, name). */
    val driveRecent: Flow<List<Pair<String, String>>> = context.dataStore.data.map { parseDriveRecent(it[Keys.driveRecent]) }

    suspend fun addDriveRecent(link: String, name: String) = edit {
        val list = listOf(link to name) + parseDriveRecent(it[Keys.driveRecent]).filter { (l, _) -> l != link }
        it[Keys.driveRecent] = Json.encodeToString(list.take(MAX_DRIVE_RECENT).map { (l, n) -> listOf(l, n) })
    }

    suspend fun removeDriveRecent(link: String) = edit {
        val list = parseDriveRecent(it[Keys.driveRecent]).filter { (l, _) -> l != link }
        it[Keys.driveRecent] = Json.encodeToString(list.map { (l, n) -> listOf(l, n) })
    }

    /** Records a Google Drive link opened from the Manga sheet. */
    suspend fun addMangaDriveRecent(link: String, name: String) {
        edit { prefs ->
            val list = listOf(link to name) + parseDriveRecent(prefs[Keys.mangaDriveRecent]).filter { (l, _) -> l != link }
            prefs[Keys.mangaDriveRecent] = Json.encodeToString(list.take(MAX_DRIVE_RECENT).map { (l, n) -> listOf(l, n) })
        }
    }

    /** Removes a previously saved Manga Google Drive link. */
    suspend fun removeMangaDriveRecent(link: String) {
        edit { prefs ->
            val list = parseDriveRecent(prefs[Keys.mangaDriveRecent]).filter { (l, _) -> l != link }
            prefs[Keys.mangaDriveRecent] = Json.encodeToString(list.map { (l, n) -> listOf(l, n) })
        }
    }

    /** Updates the manga reader layout mode preference. */
    suspend fun setMangaReadingMode(value: String) {
        edit { it[Keys.mangaReadingMode] = value }
    }

    /** Updates the manga reader direction preference. */
    suspend fun setMangaDirection(value: String) {
        edit { it[Keys.mangaDirection] = value }
    }

    /** Updates whether double-page spreads treat the first page as a solo cover. */
    suspend fun setMangaCoverOffset(value: Boolean) {
        edit { it[Keys.mangaCoverOffset] = value }
    }

    /** Updates whether the manga page filter uses AI upscaling. */
    suspend fun setMangaAiUpscale(value: Boolean) {
        edit { it[Keys.mangaAiUpscale] = value }
    }

    /** Updates the manga page filter preference. */
    suspend fun setMangaPageFilter(value: String) {
        edit { it[Keys.mangaPageFilter] = value }
    }

    /** Updates the manga reader text overlay style preference. */
    suspend fun setMangaOverlayStyle(value: String) {
        edit { it[Keys.mangaOverlayStyle] = value }
    }

    /** Updates whether manga OCR bubbles draw an outline border. */
    suspend fun setMangaShowBorders(value: Boolean) {
        edit { it[Keys.mangaShowBorders] = value }
    }

    /** Updates the manga reader tap-zone preset preference. */
    suspend fun setMangaTapZone(value: String) {
        edit { it[Keys.mangaTapZone] = value }
    }

    /** Updates whether `+ Anki` opens the panel cropper automatically in the manga reader. */
    suspend fun setMangaCropPanelOnMine(value: Boolean) {
        edit { it[Keys.mangaCropPanelOnMine] = value }
    }

    /** Updates whether adjacent un-OCR'd manga pages are preloaded in the background. */
    suspend fun setMangaPreloadOcr(value: Boolean) {
        edit { it[Keys.mangaPreloadOcr] = value }
    }

    /** Updates the preferred OCR engine mode for raw manga pages. */
    suspend fun setMangaOcrMode(value: String) {
        edit { it[Keys.mangaOcrMode] = value }
    }

    private fun parseDriveRecent(raw: String?): List<Pair<String, String>> =
        raw?.let { runCatching { Json.decodeFromString<List<List<String>>>(it) }.getOrNull() }.orEmpty()
            .mapNotNull { if (it.size == 2) it[0] to it[1] else null }

    private fun parseFieldMaps(raw: String?): Map<String, Map<String, String>> =
        raw?.let { runCatching { Json.decodeFromString<Map<String, Map<String, String>>>(it) }.getOrNull() }.orEmpty()

    suspend fun setAnkiPermissionRequested(value: Boolean) = edit { it[Keys.ankiAnkiDroidPermissionRequested] = value }

    suspend fun setOcrTwoPass(value: Boolean) = edit { it[Keys.ocrTwoPass] = value }
    suspend fun setOcrDropNoise(value: Boolean) = edit { it[Keys.ocrDropNoise] = value }
    suspend fun setOcrEngine(value: String) = edit { it[Keys.ocrEngine] = value }
    suspend fun setAudioEnabled(value: Boolean) = edit { it[Keys.audioEnabled] = value }
    suspend fun setAudioTrim(value: Boolean) = edit { it[Keys.audioTrim] = value }
    suspend fun setAudioMicFallback(value: Boolean) = edit { it[Keys.audioMicFallback] = value }
    suspend fun setAudioNormalize(value: Boolean) = edit { it[Keys.audioNormalize] = value }
    suspend fun setAudioNoiseSuppression(value: Boolean) = edit { it[Keys.audioNoiseSuppression] = value }
    suspend fun setAudioMicCompressor(value: Boolean) = edit { it[Keys.audioMicCompressor] = value }
    suspend fun setAudioMicEq(value: Boolean) = edit { it[Keys.audioMicEq] = value }
    suspend fun setAudioMicEqProfile(profile: MicEqProfile?) = edit {
        if (profile == null) it.remove(Keys.audioMicEqProfile) else it[Keys.audioMicEqProfile] = profile.encode()
    }
    suspend fun setWordAudio(value: Boolean) = edit { it[Keys.wordAudio] = value }
    suspend fun setAppUpdateCheck(value: Boolean) = edit { it[Keys.appUpdateCheck] = value }

    /** Records the version whose *What's new* was dismissed; null forgets it. */
    suspend fun setWhatsNewSeen(value: String?) {
        edit { prefs ->
            if (value == null) prefs.remove(Keys.whatsNewSeen) else prefs[Keys.whatsNewSeen] = value
        }
    }

    /** Saves where the frequency list also goes ([FrequencyPlacement.NONE]: only its own field). */
    suspend fun setFrequencyPlacement(value: FrequencyPlacement) {
        edit { prefs ->
            prefs[Keys.ankiFrequencyField] = value.target
            prefs[Keys.ankiFrequencyBefore] = value.isBefore
        }
    }

    /** Saves the frequency dictionaries cards get; null = all of them. */
    suspend fun setCardFrequencyDictionaries(value: Set<String>?) {
        edit { prefs ->
            if (value == null) prefs.remove(Keys.ankiCardFrequencyDicts) else prefs[Keys.ankiCardFrequencyDicts] = value
        }
    }

    suspend fun setGlossaryMode(value: GlossaryMode) = edit {
        it[Keys.glossaryMode] = value.id
        it.remove(Keys.glossaryFirstDictionary)
    }
    suspend fun setWordAudioCustomUrl(value: String) = edit { it[Keys.wordAudioCustomUrl] = value.trim() }
    suspend fun setAudioBufferSeconds(value: Int) = edit { it[Keys.audioBufferSeconds] = value }
    suspend fun setClipBeforeMs(value: Int) = edit { it[Keys.clipBeforeMs] = value }
    suspend fun setClipAfterMs(value: Int) = edit { it[Keys.clipAfterMs] = value }
    suspend fun setAutoOcrIntervalMs(value: Int) = edit { it[Keys.autoOcrIntervalMs] = value }

    suspend fun setCaptureRegion(region: CaptureRegion) = edit {
        it[Keys.captureLeft] = region.left
        it[Keys.captureTop] = region.top
        it[Keys.captureRight] = region.right
        it[Keys.captureBottom] = region.bottom
    }

    suspend fun setBubblePosition(x: Int, y: Int) = edit {
        it[Keys.bubbleX] = x
        it[Keys.bubbleY] = y
    }

    suspend fun setOverlayRunning(value: Boolean) = edit { it[Keys.overlayRunning] = value }
    suspend fun setLastScanText(value: String) = edit { it[Keys.lastScan] = value }

    suspend fun snapshot(): Snapshot = Snapshot(
        ankiProvider = ankiProvider.first(),
        ankiConnectUrl = ankiConnectUrl.first(),
        ankiDeck = ankiDeck.first(),
        ankiModel = ankiModel.first(),
        ankiTags = ankiTags.first(),
        ankiIncludeImage = ankiIncludeImage.first(),
        ankiImageMaxHeight = ankiImageMaxHeight.first(),
        ocrTwoPass = ocrTwoPass.first(),
        ocrDropNoise = ocrDropNoise.first(),
        captureRegion = captureRegion.first(),
    )

    private fun studyLanguage(prefs: Preferences): String = prefs[Keys.language] ?: Languages.DEFAULT_CODE

    // Japanese uses the keys from before languages existed, other languages `<key>_<code>`.
    private fun perLanguage(key: Preferences.Key<String>, prefs: Preferences): Preferences.Key<String> {
        val code = studyLanguage(prefs)
        return if (code == Languages.DEFAULT_CODE) key else stringPreferencesKey("${key.name}_$code")
    }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit(block)
    }

    data class CaptureRegion(
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
    )

    data class Snapshot(
        val ankiProvider: String,
        val ankiConnectUrl: String,
        val ankiDeck: String,
        val ankiModel: String,
        val ankiTags: String,
        val ankiIncludeImage: Boolean,
        val ankiImageMaxHeight: Int = DEFAULT_IMAGE_MAX_HEIGHT,
        val ocrTwoPass: Boolean,
        val ocrDropNoise: Boolean,
        val captureRegion: CaptureRegion,
    )

    companion object {
        const val PROVIDER_ANKIDROID = "ankidroid"
        const val PROVIDER_ANKICONNECT = "ankiconnect"
        const val DEFAULT_CONNECT_URL = "http://127.0.0.1:8765"
        const val DEFAULT_DECK = "Droid Sentence Miner"
        const val DEFAULT_MODEL = "Droid Sentence Miner"
        const val DEFAULT_IMAGE_MAX_HEIGHT = 462
        const val MAX_DRIVE_RECENT = 5
        const val DEFAULT_TAGS = "DroidSentenceMiner"
        const val DEFAULT_AUDIO_BUFFER_SECONDS = 300
        const val ENGINE_MEIKI = "meiki"
        const val ENGINE_MLKIT = "mlkit"

        /** Japanese: "Droid Sentence Miner"; others get a subdeck, "Droid Sentence Miner::English". */
        fun defaultDeck(code: String): String =
            if (code == Languages.DEFAULT_CODE) DEFAULT_DECK else "$DEFAULT_DECK::${Languages.byCode(code).displayName}"

        /** Each language's own note type (its fields differ): "Droid Sentence Miner (English)". */
        fun defaultModel(code: String): String =
            if (code == Languages.DEFAULT_CODE) DEFAULT_MODEL else "$DEFAULT_MODEL (${Languages.byCode(code).displayName})"

        /** One of the note types this app creates (target word bolded in the sentence). */
        fun isOwnModel(model: String): Boolean = Languages.ALL.any { model == defaultModel(it.code) }
    }
}

/** Yomitan's card glossary markers: which dictionaries go on the card, and whether each is named. */
enum class GlossaryMode(val id: String) {
    /** {glossary-no-dictionary}: every dictionary, without the dictionary names. */
    NO_DICTIONARY("glossary-no-dictionary"),

    /** {glossary}: every dictionary, each under its name. */
    ALL("glossary"),

    /** {glossary-first}: only the highest-priority dictionary (another one can be picked per card in the popup). */
    FIRST("glossary-first"),
    ;

    companion object {
        val DEFAULT = FIRST

        fun fromId(id: String?): GlossaryMode? = entries.firstOrNull { it.id == id }
    }
}
