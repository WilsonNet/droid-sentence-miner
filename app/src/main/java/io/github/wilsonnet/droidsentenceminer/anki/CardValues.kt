package io.github.wilsonnet.droidsentenceminer.anki

/**
 * Where the frequency list also goes, besides a Frequency field: before or after another card
 * content (Yomitan users often put `{frequencies}` at the top of the glossary).
 *
 * @property target The [CardFields] content it joins; empty = nowhere.
 * @property isBefore Before that content (true) or after it.
 */
data class FrequencyPlacement(val target: String, val isBefore: Boolean) {
    /** Whether the list goes into another field at all. */
    val isOn: Boolean get() = target.isNotEmpty()

    /** Placements and their stored ids. */
    companion object {
        /** Not added to another field (default). */
        val NONE = FrequencyPlacement(target = "", isBefore = true)

        /** Contents the list can join (also the order Settings lists them in). */
        val TARGETS =
            listOf(CardFields.MEANING, CardFields.SENTENCE, CardFields.READING, CardFields.IPA, CardFields.SOURCE)
    }
}

/** The text each [CardFields] content gets on a note, shared by the AnkiDroid and AnkiConnect bridges. */
object CardValues {
    /**
     * [card]'s contents for note type [model]; [meaningHtml] and the media fields are what the
     * backend stored (AnkiDroid renames media files).
     */
    fun forCard(card: AnkiCard, model: String, meaningHtml: String, media: StoredMedia): Map<String, String> {
        val values =
            mapOf(
                CardFields.EXPRESSION to card.expression,
                CardFields.READING to card.reading,
                CardFields.MEANING to meaningHtml,
                // Our note type bolds the word; other note types (Anime Cards, Lapis...) get the sentence as
                // plain text like Yomitan's {sentence}.
                CardFields.SENTENCE to CardHtml.sentenceFor(model, card),
                CardFields.IMAGE to media.image,
                CardFields.AUDIO to media.audio,
                CardFields.SOURCE to card.sourceTitle.orEmpty(),
                CardFields.WORD_AUDIO to media.wordAudio,
                CardFields.PITCH_GRAPH to card.pitchGraphHtml,
                CardFields.IPA to card.ipa,
                CardFields.GENDER to card.gender,
                CardFields.HANJA to card.hanja,
                CardFields.AI_EXPLANATION to card.aiExplanation,
                CardFields.FREQUENCY to card.frequencyHtml,
                CardFields.FREQ_SORT to card.frequencySort,
            )
        return withFrequency(values = values, html = card.frequencyHtml, placement = card.frequencyPlacement)
    }

    /** [values] with the frequency list [html] joined to the content [placement] names. */
    fun withFrequency(values: Map<String, String>, html: String, placement: FrequencyPlacement): Map<String, String> {
        val target = placement.target
        val current = values[target]
        val isPlaced = html.isNotBlank() && placement.isOn && current != null
        return if (isPlaced) values + (target to if (placement.isBefore) html + current else current + html) else values
    }

    /**
     * The field text of the card's stored media (`<img src=…>`, `[sound:…]`), empty when none.
     *
     * @property image The screenshot.
     * @property audio The sentence clip.
     * @property wordAudio The word's pronunciation.
     */
    data class StoredMedia(val image: String = "", val audio: String = "", val wordAudio: String = "")
}
