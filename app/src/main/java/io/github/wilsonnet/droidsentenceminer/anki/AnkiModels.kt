package io.github.wilsonnet.droidsentenceminer.anki

import android.graphics.Bitmap
import io.github.wilsonnet.droidsentenceminer.audio.AudioSegment
import io.github.wilsonnet.droidsentenceminer.dict.GlossaryHtml
import io.github.wilsonnet.droidsentenceminer.lang.LanguageModule
import io.github.wilsonnet.droidsentenceminer.lang.Languages

/**
 * The card editor's result: the sentence as the user trimmed it, the sentence audio as trimmed
 * (null = no audio on the card), and an optional cropped picture. Replaces the source's
 * text, clip, and image when mining.
 */
data class CardEdits(
    val sentence: String,
    val audio: AudioSegment?,
    /** Optional cropped card image replacing the original full screenshot when set. */
    val image: Bitmap? = null,
)

/** Data needed to create one Anki note. */
data class AnkiCard(
    val expression: String,
    val reading: String,
    val meaningHtml: String,
    val sentence: String,
    val sentenceHtml: String,
    val imageBytes: ByteArray? = null,
    val imageName: String? = null,
    val audioBytes: ByteArray? = null,
    val audioName: String? = null,
    /** Pronunciation of the word itself (JapanesePod101/Jisho), separate from the sentence clip. */
    val wordAudioBytes: ByteArray? = null,
    val wordAudioName: String? = null,
    /** Yomitan-style pitch accent SVG(s) for the reading; empty without a pitch dictionary. */
    val pitchGraphHtml: String = "",
    /** IPA transcription (languages with `LanguageModule.hasIpaReading`). */
    val ipa: String = "",
    /** A noun's article / gender ("der", "die/das"); empty for other words and languages without gender. */
    val gender: String = "",
    /** A Korean word's Hanja (學校 for 학교); empty for native words and other languages. */
    val hanja: String = "",
    /** The popup's AI answer as HTML, for a field of its own ([CardFields.AI_EXPLANATION]); empty: none. */
    val aiExplanation: String = "",
    /** Yomitan's `{frequencies}` list for the word ([CardFields.FREQUENCY]); empty without a frequency dictionary. */
    val frequencyHtml: String = "",
    /** Yomitan's `{frequency-harmonic-rank}` ([CardFields.FREQ_SORT]); empty when the card has no frequency content. */
    val frequencySort: String = "",
    /** Where [frequencyHtml] is also added (Settings → Anki → Frequency). */
    val frequencyPlacement: FrequencyPlacement = FrequencyPlacement.NONE,
    /**
     * The contents this card carries ([CardFields] names: the study language's, minus the ones turned
     * off): our note type is created with these fields, other note types get only these filled.
     */
    val fields: List<String> = CardFields.current,
    val sourceTitle: String? = null,
    val tags: List<String> = emptyList(),
    /** Dictionary images referenced by [meaningHtml] (`src="<name>"`), stored as Anki media on add. */
    val glossaryMedia: List<GlossaryMedia> = emptyList(),
) {
    /** The contents field matching fills: [fields], plus the AI explanation and frequencies when there are some. */
    val mappedFields: List<String>
        get() {
            val extras =
                listOf(
                    CardFields.AI_EXPLANATION to aiExplanation,
                    CardFields.FREQUENCY to frequencyHtml,
                    CardFields.FREQ_SORT to frequencySort,
                ).filter { it.second.isNotBlank() }
            return fields + extras.map { it.first }
        }

    override fun equals(other: Any?): Boolean = this === other
    override fun hashCode(): Int = System.identityHashCode(this)
}

/** A glossary image for the card; [name] is what the glossary HTML references until the backend stores it. */
class GlossaryMedia(val name: String, val bytes: ByteArray, val mimeType: String)

sealed interface AnkiResult<out T> {
    data class Success<T>(val value: T) : AnkiResult<T>
    data class Error(val message: String) : AnkiResult<Nothing>
    data object NotAvailable : AnkiResult<Nothing>
}

interface AnkiBridge {
    val id: String
    val displayName: String
    suspend fun isAvailable(): Boolean
    suspend fun testConnection(): AnkiResult<String>
    suspend fun deckNames(): AnkiResult<List<String>>
    suspend fun modelNames(): AnkiResult<List<String>>
    suspend fun ensureDeck(name: String): AnkiResult<Unit>
    suspend fun ensureModel(name: String): AnkiResult<Unit>
    /** Field names of note type [model], in order. */
    suspend fun fieldNames(model: String): AnkiResult<List<String>>
    /** [fieldMap]: the note type's mapping from Settings → Anki → Fields, null = match fields by name. */
    suspend fun addNote(card: AnkiCard, deck: String, model: String, fieldMap: Map<String, String>? = null): AnkiResult<String>
    /** Whether [model] already has a note for [word] (its first field), like Yomitan's duplicate check. */
    suspend fun isDuplicate(word: String, deck: String, model: String): AnkiResult<Boolean>
}

object CardFields {
    const val EXPRESSION = "Expression"
    const val READING = "Reading"
    const val MEANING = "Meaning"
    const val SENTENCE = "Sentence"
    const val IMAGE = "Image"
    const val AUDIO = "Audio"
    const val SOURCE = "Source"
    const val WORD_AUDIO = "WordAudio"
    const val PITCH_GRAPH = "PitchGraph"

    /** IPA transcription, for languages whose cards have no kana-style reading. */
    const val IPA = "IPA"

    /** A noun's article (German der/die/das). */
    const val GENDER = "Gender"

    /** A Korean word's Hanja. */
    const val HANJA = "Hanja"

    /** The lookup popup's AI answer, when Settings → AI puts it in a field of its own (never part of our note types). */
    const val AI_EXPLANATION = "AiExplanation"

    /** Yomitan's `{frequencies}`: one line per frequency dictionary (Lapis' *Frequency*). Never part of our note types. */
    const val FREQUENCY = "Frequency"

    /** Yomitan's `{frequency-harmonic-rank}`, a number to sort cards by (Lapis' *FreqSort*). Never part of our note types. */
    const val FREQ_SORT = "FreqSort"

    /** Japanese cards (and the historic order of the "Droid Sentence Miner" note type). */
    val ORDER = listOf(EXPRESSION, READING, MEANING, SENTENCE, IMAGE, AUDIO, SOURCE, WORD_AUDIO, PITCH_GRAPH)

    /** Always on: the word is the note's first field (Anki's duplicate check and sort field). */
    val REQUIRED = setOf(EXPRESSION)

    /** The fields of the study language's cards. */
    val current: List<String> get() = forLanguage(Languages.current)

    /** Contents filled only when a field matches them by name or mapping: never fields of our note types. */
    val EXTRAS = listOf(AI_EXPLANATION, FREQUENCY, FREQ_SORT)

    /** Everything a field can be mapped to for the study language. */
    val mappable: List<String> get() = current + EXTRAS

    /**
     * The fields cards of [language] have, in note-type order: Japanese = [ORDER] (kana reading,
     * pitch graph); English = IPA instead of Reading, no pitch graph; German adds Gender (der/die/das).
     */
    fun forLanguage(language: LanguageModule): List<String> {
        val fields = mutableListOf(EXPRESSION)
        if (language.hasNounGender) fields += GENDER
        fields += if (language.hasIpaReading) IPA else READING
        if (language.hasHanja) fields += HANJA
        fields += listOf(MEANING, SENTENCE, IMAGE, AUDIO, SOURCE, WORD_AUDIO)
        if (language.hasPitchAccent) fields += PITCH_GRAPH
        return fields
    }

    /** [language]'s fields without the [disabled] ones ([REQUIRED] always stay). */
    fun enabled(language: LanguageModule, disabled: Set<String>): List<String> =
        forLanguage(language).filter { it in REQUIRED || it !in disabled }

    /** Names shown in the Fields editor. */
    @Suppress(
        "MultilineExpressionWrapping", // Legacy expression body; ktlint's wrapping rules disagree on these (dsm-lint skill).
        "CyclomaticComplexMethod", // One branch per card content.
    )
    fun label(canonical: String): String = when (canonical) {
        EXPRESSION -> "Word"
        READING -> "Reading"
        MEANING -> "Glossary"
        SENTENCE -> "Sentence"
        IMAGE -> "Screenshot"
        AUDIO -> "Sentence audio"
        SOURCE -> "Source"
        WORD_AUDIO -> "Word audio"
        PITCH_GRAPH -> "Pitch graph"
        IPA -> "IPA pronunciation"
        GENDER -> "Gender (article)"
        HANJA -> "Hanja"
        AI_EXPLANATION -> "AI explanation"
        FREQUENCY -> "Frequency list"
        FREQ_SORT -> "Frequency sort rank"
        else -> "Nothing"
    }
}

object CardHtml {
    fun sentenceFor(model: String, card: AnkiCard): String =
        if (io.github.wilsonnet.droidsentenceminer.core.DsmPrefs.isOwnModel(model)) {
            card.sentenceHtml
        } else {
            GlossaryHtml.escape(card.sentence)
        }

    /** Bold the target word inside the OCR sentence. */
    fun highlightSentence(sentence: String, word: String): String {
        val escaped = GlossaryHtml.escape(sentence)
        if (word.isBlank()) return escaped
        val escapedWord = GlossaryHtml.escape(word)
        val index = escaped.indexOf(escapedWord)
        if (index < 0) return escaped
        return escaped.substring(0, index) +
            "<b class=\"target\">" + escapedWord + "</b>" +
            escaped.substring(index + escapedWord.length)
    }

    /** Wrapped like Yomitan's glossary so note types styled for Yomitan cards render it the same. */
    fun meaning(entriesHtml: String, styles: String? = null): String {
        val sb = StringBuilder("<div style=\"text-align: left;\" class=\"yomitan-glossary\">")
        sb.append(entriesHtml)
        if (!styles.isNullOrBlank()) {
            sb.append("<style>.yomitan-glossary {\n").append(styles.trim()).append("\n}</style>")
        }
        sb.append("</div>")
        return sb.toString()
    }

    /**
     * Stores each glossary image with [store] (returns the name the collection saved it under, null
     * on failure) and points [meaningHtml] at those names. Failed images become their placeholder name,
     * which Anki shows as a missing image rather than dropping the glossary.
     */
    inline fun withStoredMedia(meaningHtml: String, media: List<GlossaryMedia>, store: (GlossaryMedia) -> String?): String {
        var html = meaningHtml
        for (item in media) {
            val stored = runCatching { store(item) }.getOrNull()
            if (stored != null && stored != item.name) html = html.replace(item.name, stored)
        }
        return html
    }

    /** File name in AnkiDroid's `addMediaFromUri` result (`<img src="name" />` or `[sound:name]`). */
    fun mediaNameOf(fieldText: String?): String? {
        if (fieldText == null) return null
        Regex("src=\"([^\"]+)\"").find(fieldText)?.let { return it.groupValues[1] }
        Regex("\\[sound:([^\\]]+)]").find(fieldText)?.let { return it.groupValues[1] }
        return fieldText.trim().takeIf { it.isNotEmpty() && !it.contains('<') }
    }
}
