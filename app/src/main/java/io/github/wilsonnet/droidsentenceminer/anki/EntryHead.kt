package io.github.wilsonnet.droidsentenceminer.anki

import io.github.wilsonnet.droidsentenceminer.dict.Frequencies
import io.github.wilsonnet.droidsentenceminer.dict.GlossaryHtml
import io.github.wilsonnet.droidsentenceminer.dict.Ipa
import io.github.wilsonnet.droidsentenceminer.dict.KanjiHtml
import io.github.wilsonnet.droidsentenceminer.dict.PitchAccent
import io.github.wilsonnet.droidsentenceminer.dict.TermLookup

/** What the lookup popup shows above a headword's glossary: pitch graphs, IPA and frequency chips. */
internal object EntryHead {
    // Material's "edit" and "volume up" icons, as on the popup's own buttons.
    private const val EDIT_ICON =
        """<svg viewBox="0 0 24 24" width="1.1em" height="1.1em" fill="currentColor"><path d="M3 17.25V21h3.75L17.81 9.94l-3.75-3.75""" +
            """L3 17.25zM20.71 7.04a1 1 0 0 0 0-1.41l-2.34-2.34a1 1 0 0 0-1.41 0l-1.83 1.83 3.75 3.75 1.83-1.83z"/></svg>"""
    private const val PLAY_ICON =
        """<svg viewBox="0 0 24 24" width="1.35em" height="1.35em" fill="currentColor"><path d="M3 9v6h4l5 5V4L7 9H3zm13.5 3""" +
            """a4.5 4.5 0 0 0-2.5-4.03v8.05A4.47 4.47 0 0 0 16.5 12zM14 3.23v2.06a7 7 0 0 1 0 13.42v2.06a9 9 0 0 0 0-17.54z"/></svg>"""

    /** Yomitan's pitch-accent graphs for the looked-up word: the card's pitch field and the popup. */
    fun pitchGraphs(details: TermLookup.LookupDetails, word: String = details.baseForm): String {
        val expression = details.baseForm.ifBlank { word }
        val reading = details.reading.orEmpty().ifBlank { expression }
        val pitches = details.frequencies.filter { it.mode == "pitch" && it.expression == expression }
        return PitchAccent.ankiGraphs(reading, pitches.mapNotNull { PitchAccent.parse(it.dataJson) })
    }

    /**
     * Entry [index]'s headword row when a popup has several: headword, reading, speaker and add/edit
     * buttons (states set by the popup, see WebViewBlock). The old bottom panel handles no kanji or
     * speaker taps: not [isInteractive].
     */
    fun title(entry: TermLookup.Entry, index: Int, details: TermLookup.LookupDetails, isInteractive: Boolean): String {
        val known = if (isInteractive) details.kanji else emptySet()
        val headword = KanjiHtml.headword(expression = entry.expression, known = known)
        val reading = entry.reading.takeIf { it.isNotBlank() && it != entry.expression }
        val html = StringBuilder()
        html.append("""<div class="dsm-entry-head"><span class="dsm-headword">$headword</span>""")
        // Reading and speaker wrap together below a long headword on a phone.
        html.append("""<span class="dsm-say">""")
        if (reading != null) html.append("""<span class="dsm-reading">${GlossaryHtml.escape(reading)}</span>""")
        if (isInteractive) {
            html.append("""<button class="dsm-play" data-index="$index" aria-label="Play pronunciation">$PLAY_ICON</button>""")
        }
        html.append("""</span><span class="dsm-actions"><button class="dsm-add" data-index="$index">+ Anki</button>""")
        html.append("""<button class="dsm-edit" data-index="$index" aria-label="Edit card">$EDIT_ICON</button></span></div>""")
        return html.toString()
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
