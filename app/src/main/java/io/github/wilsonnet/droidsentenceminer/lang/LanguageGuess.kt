package io.github.wilsonnet.droidsentenceminer.lang

/**
 * Which study languages a text is written in, judged by script only ([LanguageModule.isTargetChar]):
 * a lookup that found nothing can then tell the user the study language looks wrong (Japanese
 * subtitles tapped with German set up by mistake).
 */
object LanguageGuess {
    private const val MAJORITY = 0.5

    /**
     * The languages other than [current] whose script holds most of [text]'s letters, in
     * [Languages.ALL] order; empty when [current]'s script does, or the text has no letters.
     * Latin text gives every Latin-script language: the script can't tell them apart.
     */
    fun otherLanguages(
        text: String,
        current: LanguageModule,
        all: List<LanguageModule> = Languages.ALL,
    ): List<LanguageModule> {
        val letters = text.filter { it.isLetter() }
        val isCurrentScript = letters.isEmpty() || share(letters = letters, language = current) >= MAJORITY
        return if (isCurrentScript) {
            emptyList()
        } else {
            all.filter { it.code != current.code && share(letters = letters, language = it) > MAJORITY }
        }
    }

    // The fraction of [letters] in [language]'s script.
    private fun share(letters: String, language: LanguageModule): Double =
        letters.count(language::isTargetChar).toDouble() / letters.length
}
