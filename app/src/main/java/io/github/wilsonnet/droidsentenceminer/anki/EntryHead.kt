package io.github.wilsonnet.droidsentenceminer.anki

import io.github.wilsonnet.droidsentenceminer.dict.Frequencies
import io.github.wilsonnet.droidsentenceminer.dict.GlossaryHtml
import io.github.wilsonnet.droidsentenceminer.dict.Ipa
import io.github.wilsonnet.droidsentenceminer.dict.PitchAccent
import io.github.wilsonnet.droidsentenceminer.dict.TermLookup

/** What the lookup popup shows above a headword's glossary: pitch graphs, IPA and frequency chips. */
internal object EntryHead {
    /** Yomitan's pitch-accent graphs for the looked-up word: the card's pitch field and the popup. */
    fun pitchGraphs(details: TermLookup.LookupDetails, word: String = details.baseForm): String {
        val expression = details.baseForm.ifBlank { word }
        val reading = details.reading.orEmpty().ifBlank { expression }
        val pitches = details.frequencies.filter { it.mode == "pitch" && it.expression == expression }
        return PitchAccent.ankiGraphs(reading, pitches.mapNotNull { PitchAccent.parse(it.dataJson) })
    }

    /** The head of a single-entry popup (several entries carry their own, see `CardMiner.buildPopupHtml`). */
    fun html(details: TermLookup.LookupDetails): String {
        val graphs = pitchGraphs(details)
        val pitch = if (graphs.isEmpty()) "" else """<div class="dsm-pitch">$graphs</div>"""
        val ipa = Ipa.of(details.frequencies, details.baseForm)
        val ipaHtml = if (ipa.isEmpty()) "" else """<div class="dsm-ipa">${GlossaryHtml.escape(Ipa.line(ipa))}</div>"""
        val frequencies = Frequencies.popupFor(metas = details.frequencies, expression = details.baseForm, reading = details.reading)
        return pitch + ipaHtml + frequencies
    }
}
