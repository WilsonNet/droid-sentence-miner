package io.github.wilsonnet.droidsentenceminer.anki

import okhttp3.FormBody
import okhttp3.Request

/** KoreanClass101's dictionary search: native recordings of about the first few thousand words. */
object KoreanClass101 {
    private const val URL = "https://www.koreanclass101.com/learningcenter/reference/dictionary_post"
    private val ROW = Regex("""class=["'][^"']*\bdc-result-row(?=[\s"'])""")
    private val AUDIO = Regex("""<source[^>]+src=["']([^"']+)["']""")
    private val WORD = Regex("""dc-vocab["'][^>]*>([^<]*)<""")

    /** The search for [term]. */
    fun request(term: String): Request {
        val form = FormBody.Builder()
        form.add(name = "post", value = "dictionary_reference")
        form.add(name = "match_type", value = "exact")
        form.add(name = "search_query", value = term)
        form.add(name = "vulgar", value = "true")
        return Request
            .Builder()
            .url(URL)
            .post(form.build())
            .build()
    }

    /** Audio URLs of the result rows in [html] whose word is exactly [term]. */
    fun parse(html: String, term: String): List<String> {
        val rows = html.split(ROW).drop(1).filter { firstGroup(WORD, it)?.trim() == term }
        return rows.mapNotNull { firstGroup(AUDIO, it) }.distinct()
    }

    private fun firstGroup(pattern: Regex, text: String): String? {
        val groups = pattern.find(text)?.groupValues
        return groups?.get(1)
    }
}
