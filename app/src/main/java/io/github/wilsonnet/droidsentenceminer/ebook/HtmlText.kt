package io.github.wilsonnet.droidsentenceminer.ebook

/** Plain text from bits of book HTML (table-of-contents labels). */
internal object HtmlText {
    private const val HEX = 16
    private val TAG = Regex("""<[^>]+>""")
    private val SPACES = Regex("""\s+""")
    private val ENTITY = Regex("""&(#[xX][0-9a-fA-F]+|#\d+|[a-zA-Z]+);""")
    private val NAMED_ENTITIES =
        mapOf("nbsp" to " ", "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "ensp" to " ", "emsp" to " ")

    /** [text] without tags, HTML entities decoded, whitespace collapsed. */
    fun clean(text: String): String {
        val decoded = text.replace(TAG, "").replace(ENTITY) { entity(it.groupValues[1]) ?: it.value }
        return decoded.replace(SPACES, " ").trim()
    }

    // `&name;`, `&#123;` or `&#x1F;` without the & and ;, null when unknown.
    private fun entity(name: String): String? {
        val code =
            when {
                name.startsWith("#x", ignoreCase = true) -> name.drop(2).toIntOrNull(radix = HEX)
                name.startsWith("#") -> name.drop(1).toIntOrNull()
                else -> null
            }
        val char = code?.takeIf { Character.isValidCodePoint(it) }?.let { String(Character.toChars(it)) }
        return char ?: NAMED_ENTITIES[name]
    }
}
