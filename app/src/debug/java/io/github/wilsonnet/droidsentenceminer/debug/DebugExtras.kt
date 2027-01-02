package io.github.wilsonnet.droidsentenceminer.debug

import android.app.Application
import com.ichi2.anki.api.AddContentApi
import io.github.wilsonnet.droidsentenceminer.AppContainer
import io.github.wilsonnet.droidsentenceminer.anki.AnkiFieldMapper
import io.github.wilsonnet.droidsentenceminer.anki.CardFields
import io.github.wilsonnet.droidsentenceminer.anki.CardValues
import io.github.wilsonnet.droidsentenceminer.lang.Languages
import io.github.wilsonnet.droidsentenceminer.update.WhatsNew
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject

/**
 * Debug endpoints routed before [DebugApi]'s big `when` (adding a branch there resurfaces its
 * baselined lint findings, see the dsm-lint skill). Add new endpoints here.
 */
object DebugExtras {
    private val OWN_PATHS =
        setOf("/whats_new", "/card_contents", "/card_fields", "/manga_ocr", "/manga_enhance", "/manga_volume", "/preview_fields")

    private val BOOK_PATHS = EbookDebug.PATHS + LibraryDebug.PATHS

    /** Paths answered by [handle]. */
    val PATHS =
        OWN_PATHS +
            WordDebug.PATHS +
            AiDebug.PATHS +
            VideoDebug.PATHS +
            JimakuDebug.PATHS +
            LocalAudioDebug.PATHS +
            BOOK_PATHS +
            RemoteDebug.PATHS

    /** Answers one request for a path in [PATHS]. */
    fun handle(app: Application, path: String, params: Map<String, String>): JSONObject {
        val response =
            when (path) {
                in WordDebug.PATHS -> WordDebug.handle(app = app, path = path, params = params)
                "/whats_new" -> whatsNew(app, params)
                "/card_contents" -> cardContents(app)
                "/card_fields" -> cardFields(app = app, word = params["word"].orEmpty(), sentence = params["sentence"].orEmpty())
                "/preview_fields" -> previewFields(app, params)
                in AiDebug.PATHS -> AiDebug.handle(app, path, params)
                in VideoDebug.PATHS -> VideoDebug.handle(app, path, params)
                in JimakuDebug.PATHS -> JimakuDebug.handle(app, path, params) ?: JSONObject()
                in LocalAudioDebug.PATHS -> LocalAudioDebug.handle(app, params)
                in RemoteDebug.PATHS -> RemoteDebug.handle(app, path, params)
                in BOOK_PATHS -> books(app = app, path = path, params = params)
                else -> manga(app = app, path = path, params = params)
            }
        return response
    }

    // `/whats_new`: seen version and what the dialog would show; `?reset=1` looks like an update
    // (the next launch shows it), `?show=1` opens it now.
    private fun whatsNew(app: Application, params: Map<String, String>): JSONObject {
        val container = AppContainer.from(app)
        return runBlocking {
            if (params["reset"] == "1") container.prefs.setWhatsNewSeen("0.0.0+0")
            val sections = WhatsNew.load(app)
            if (params["show"] == "1") container.whatsNew.value = sections
            JSONObject()
                .put("ok", true)
                .put("version", WhatsNew.versionKey)
                .put("seen", container.prefs.whatsNewSeen.first() ?: JSONObject.NULL)
                .put("pending", JSONArray(WhatsNew.pending(app, container.prefs).map { it.version }))
                .put("sections", JSONArray(sections.map { it.version }))
        }
    }

    // `/card_contents`: the study language's contents and the ones the current note type's field
    // mapping receives (a field set to Nothing leaves its content out).
    private fun cardContents(app: Application): JSONObject {
        val container = AppContainer.from(app)
        return runBlocking {
            JSONObject()
                .put("ok", true)
                .put("language", Languages.current.code)
                .put("all", JSONArray(CardFields.current))
                .put("enabled", JSONArray(container.miner.cardFields()))
        }
    }

    // `/card_fields?word=&sentence=`: the language-specific contents a card for [word] gets (built, not added):
    // the dictionary form, IPA, gender article, reading and word audio.
    private fun cardFields(app: Application, word: String, sentence: String): JSONObject {
        val container = AppContainer.from(app)
        return runBlocking {
            val details = container.lookup.lookup(word = word, sentence = sentence)
            val card = container.miner.buildCard(word, "", details = details)
            val terms = details.terms.map { "${it.expression} ${it.deinflectionReasons}" }
            JSONObject()
                .put("terms", JSONArray(terms))
                .put("ok", true)
                .put("expression", card.expression)
                .put("reading", card.reading)
                .put("ipa", card.ipa)
                .put("gender", card.gender)
                .put("wordAudio", card.wordAudioName ?: JSONObject.NULL)
                .put("wordAudioBytes", card.wordAudioBytes?.size ?: 0)
                .put("frequency", card.frequencyHtml)
                .put("freqSort", card.frequencySort)
        }
    }

    // `/preview_fields?word=&sentence=&model=`: the card for [word] mapped onto note type `model` (default:
    // the configured one) the way the bridges map it, frequency placement included; nothing is added.
    private fun previewFields(app: Application, params: Map<String, String>): JSONObject {
        val container = AppContainer.from(app)
        return runBlocking {
            val word = params["word"].orEmpty()
            val sentence = params["sentence"].orEmpty()
            val details = container.lookup.lookup(word = word, sentence = sentence)
            val card = container.miner.buildCard(word, sentence, details = details)
            val model = params["model"] ?: container.prefs.ankiModel.first()
            val api = AddContentApi(app)
            val models = api.modelList.orEmpty()
            val modelId = models.entries.firstOrNull { it.value == model }?.key
            val fieldNames = modelId?.let { api.getFieldList(it)?.toList() } ?: card.fields
            val media = CardValues.StoredMedia(image = "<img src=(screenshot)>", audio = "[sound:(sentence)]", wordAudio = "[sound:(word)]")
            val values = CardValues.forCard(card = card, model = model, meaningHtml = card.meaningHtml, media = media)
            val mapped =
                AnkiFieldMapper.mapToNamedFields(
                    fieldNames = fieldNames,
                    values = values,
                    custom = container.prefs.ankiFieldMap(model),
                    canonicals = card.mappedFields,
                )
            val fields = JSONObject()
            fieldNames.forEach { fields.put(it, mapped[it].orEmpty()) }
            JSONObject().put("ok", true).put("model", model).put("fields", fields)
        }
    }

    // Manga volumes, the page filter benchmark and page OCR.
    private fun manga(app: Application, path: String, params: Map<String, String>): JSONObject {
        val response =
            when (path) {
                "/manga_enhance" -> EnhanceDebug.handle(app, params)
                "/manga_volume" -> VolumeDebug.handle(app, params)
                else -> MangaDebug.handle(app, params)
            }
        return response
    }

    // The ebook library and the Public Library.
    private fun books(app: Application, path: String, params: Map<String, String>): JSONObject =
        if (path in LibraryDebug.PATHS) LibraryDebug.handle(app, params) else EbookDebug.handle(app, params)
}
