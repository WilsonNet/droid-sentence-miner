package io.github.wilsonnet.droidsentenceminer.anki

import io.github.wilsonnet.droidsentenceminer.dict.GlossaryHtml
import io.github.wilsonnet.droidsentenceminer.dict.Ipa
import io.github.wilsonnet.droidsentenceminer.dict.TermLookup
import io.github.wilsonnet.droidsentenceminer.lang.Languages

/**
 * A headword's written pronunciation: the pronunciation dictionaries' transcriptions, or the study
 * language's own respelling ([io.github.wilsonnet.droidsentenceminer.lang.LanguageModule.respell],
 * Korean) where they have none, plus the respelling of the form met in the text (읽는 [잉는]).
 */
internal object PronunciationLine {
    private const val SEPARATOR = "  ·  "

    /** The transcription for [expression]'s card field; empty when nothing gives one. */
    fun card(details: TermLookup.LookupDetails, expression: String): String {
        val listed = Ipa.of(details.frequencies, expression).firstOrNull()?.ipa
        return listed ?: respelled(word = expression, isDictionaryForm = true).orEmpty()
    }

    /** The popup's line for [expression]. */
    fun text(details: TermLookup.LookupDetails, expression: String): String {
        val listed = Ipa.of(details.frequencies, expression)
        val headword = if (listed.isEmpty()) respelled(word = expression, isDictionaryForm = true) else Ipa.line(listed)
        val form = details.surface.takeIf { it != expression }?.let { respelled(word = it, isDictionaryForm = false) }
        val inflected = form?.takeIf { it != "[${details.surface}]" }?.let { "${details.surface} $it" }
        return listOfNotNull(headword, inflected).joinToString(SEPARATOR)
    }

    /** [text] as the popup's HTML; empty when there is none. */
    fun html(details: TermLookup.LookupDetails, expression: String): String {
        val line = text(details = details, expression = expression)
        return if (line.isEmpty()) "" else """<div class="dsm-ipa">${GlossaryHtml.escape(line)}</div>"""
    }

    private fun respelled(word: String, isDictionaryForm: Boolean): String? {
        val spelling = Languages.current.respell(word = word, isDictionaryForm = isDictionaryForm)
        return spelling?.let { "[$it]" }
    }
}
