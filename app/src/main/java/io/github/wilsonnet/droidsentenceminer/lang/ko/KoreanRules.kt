package io.github.wilsonnet.droidsentenceminer.lang.ko

/**
 * One way to undo an ending: [suffix] (jamo) becomes [replacement], allowed on text in a state of
 * [from] (0 = only the word as written) and leaving a word in the states [to].
 *
 * @property suffix the ending as written, in jamo.
 * @property replacement what the dictionary form has instead, in jamo.
 * @property from [KoreanState] bits it can follow; the written word always qualifies.
 * @property to [KoreanState] bits of the result.
 * @property reason the ending's name, shown in the popup; empty for a silent step.
 * @property host what the rest must end in.
 */
internal data class KoreanRule(
    val suffix: String,
    val replacement: String,
    val from: Long,
    val to: Long,
    val reason: String,
    val host: Host = Host.ANY,
) {
    /** What the text before a particle must end in: 은 follows a consonant, 는 a vowel. */
    enum class Host {
        /** Anything. */
        ANY,

        /** A vowel (나는, 친구다). */
        VOWEL,

        /** A consonant (사람은). */
        CONSONANT,

        /** A vowel or ㄹ (학교로, 서울로). */
        VOWEL_OR_RIEUL,
    }
}

/** Parts of speech of a dictionary form and the states between two endings, as bits. */
internal object KoreanState {
    /** Verb. */
    const val V = 1L

    /** Adjective. */
    const val ADJ = 1L shl 1

    /** The copula 이다. */
    const val IDA = 1L shl 2

    /** Noun. */
    const val N = 1L shl 3

    /** Pronoun, numeral, bound noun or particle. */
    const val PN = 1L shl 4

    /** What dictionaries list; every other bit is a state inside a chain. */
    const val DICTIONARY = V or ADJ or IDA or N or PN

    /** Left after the polite 요 (하는데요). */
    const val YO = 1L shl 5

    /** Left after a topic, object or subject particle (먹기는): only nominal endings follow. */
    const val OUTER = 1L shl 6

    /** Left after 만, 까지, 부터…. */
    const val MID = 1L shl 7

    /** Left after 에서, 에게, 으로…. */
    const val CASE = 1L shl 8

    /** Left after the plural 들. */
    const val PLURAL = 1L shl 9
    private const val FIRST_PREFINAL = 10

    // Pre-final endings, by their letter in KoreanEndings.
    private const val PREFINALS = "pfeobstujkld"

    /** The state written [code] in [KoreanEndings]: `v`, `a`, `i` or a pre-final ending's letter. */
    fun parse(code: Char): Long {
        val bit =
            when (code) {
                'v' -> V
                'a' -> ADJ
                'i' -> IDA
                '-' -> 0L
                else -> 1L shl FIRST_PREFINAL + PREFINALS.indexOf(code)
            }
        return bit
    }

    /** All states of [codes] ("vai", "pfe"). */
    fun parseAll(codes: String): Long = codes.fold(0L) { mask, code -> mask or parse(code) }
}

/**
 * [KoreanEndings]' lines as [KoreanRule]s, by suffix. The shapes (Yomitan's helpers of the same names):
 * - `after`: only after a consonant (-습니다's kin: -소, -는다);
 * - `plain`: the same after every stem, ㄹ dropping before ㄴ ㅂ ㅅ 오 (사는 → 살다);
 * - `eu`: with 으 after a consonant, over the ㅂ ㅅ ㄷ ㅎ irregular stems (도우면, 지으면, 들으면, 그러면);
 * - `euneun`: -(으)ㄴ… after adjectives, -는… after verbs; `nda`: built on -ㄴ다/-는다/-다;
 * - `seup`: -ㅂ… / -습…; `copula`: only 이다 and 아니다; `exist`: 있다 and 없다 taking the verb form;
 * - `aeo`: -아/어… with every contraction (봐, 써, 들어, 몰라, 해, 파래).
 */
@Suppress("TooManyFunctions") // One small function per shape listed above.
internal object KoreanRules {
    private const val DA = "다"
    private const val STEM = "어간"
    private const val VERBS = "va"
    private const val VERB = "v"
    private const val ADJECTIVE = "a"
    private const val COPULA = "i"
    private const val NEUN = "는"
    private const val ALL = "vai"
    private const val NONE = "-"
    private const val HOSTS = 1
    private const val PREFINALS = 2
    private const val EXTRA = 3
    private val NAMES =
        mapOf("eu" to "-(으)", "euneun" to "-(으/느)ㄴ", "nda" to "-((느)ㄴ)", "seup" to "-(스)ㅂ")
    private val DROPS_RIEUL = Regex("^(?:[ㄴㅂㅅ]|ㅇㅗ|ㄹ(?![ㅏ-ㅣ]))")
    private const val STEM_FINALS = "ㅂㅃㅈㅉㄷㄸㄱㄲㅅㅆㅁㄴㅇㄹㅎㅋㅌㅊㅍㅛㅕㅑㅐㅒㅔㅖㅗㅓㅏㅣㅠㅜㅡ"

    // How 아/어 joins a stem: written, dictionary form, hosts.
    private val AEO_STEMS =
        listOf(
            "아 다 va", "어 다 vai", "ㅘ ㅗ다 va", "ㅝ ㅜ다 va", "ㅙ ㅚ다 va", "ㅕ ㅣ다 va", "여 이다 vai", "해 하다 va", "하여 하다 va",
            "ㅏ ㅡ다 va", "ㅓ ㅡ다 va", "와 ㅂ다 va", "워 ㅂ다 va", "아 ㅅ다 va", "어 ㅅ다 va", "ㄹ아 ㄷ다 va", "ㄹ어 ㄷ다 va",
            "ㄹ라 르다 va", "ㄹ러 르다 va", "르러 르다 va", "ㅐ ㅏㅎ다 a", "ㅐ ㅓㅎ다 a", "ㅔ ㅓㅎ다 a", "ㅒ ㅑㅎ다 a", "ㅖ ㅕㅎ다 a",
            "래 러다 v", "놔 놓다 v", "퍼 푸다 v",
        ).map { it.split(' ') }

    // Vowels that swallow 아/어 (가서, 보내서); ㅚ only in the common misspelling 되서.
    private val ABSORBING_VOWELS = listOf("ㅏ", "ㅓ", "ㅐ", "ㅔ", "ㅕ", "ㅚ")

    // Endings that end the sentence themselves: 요 never follows them.
    private val NO_YO = setOf("-다", "-아/어", "-(느)ㄴ다", "-요", "-아/어요", "-(으)세요", "-(으)셔요", "-지요", "-죠")

    // Endings a particle can follow (먹기는, 했음을, 가면서도, 하는지를, 먹어서는).
    private val NOMINAL =
        setOf(
            "-기", "-(으)ㅁ", "-지", "-고", "-고서", "-아/어서", "-(으)면서", "-(으/느)ㄴ데", "-(으/느)ㄴ지", "-(으)ㄹ지", "-게",
            "-(으)려고", "-다가", "-(으)니까", "-기에", "-도록", "-던지", "-(으)ㄹ까", "-(으/느)ㄴ가", "-느냐", "-(으)냐", "-아/어야",
            "-((느)ㄴ)다고", "-(으)라고", "-자고", "-(으)냐고", "-느냐고", "-(으)ㄹ수록", "-자마자", "-(으)ㄴ", "-(으)러",
        )

    /** Every rule, by its suffix. */
    val BY_SUFFIX: Map<String, List<KoreanRule>> by lazy {
        (endings() + KoreanParticles.rules()).distinct().groupBy { it.suffix }
    }

    /** The longest suffix, in jamo. */
    val MAX_SUFFIX: Int by lazy { BY_SUFFIX.keys.maxOf { it.length } }

    private fun endings(): List<KoreanRule> {
        val simple = KoreanEndings.SIMPLE.lines().flatMap(::simpleLine)
        val special = (KoreanEndings.SPECIAL.lines() + KoreanEndings.EXTRA.lines()).flatMap(::specialLine)
        val stems = STEM_FINALS.map { rule(written = "$it", stem = "$it$DA", to = VERBS).copy(reason = STEM) }
        return simple + special + stems
    }

    // "eu v e p : 려 려거든 …"
    private fun simpleLine(line: String): List<KoreanRule> {
        val (spec, endings) = line.split(" : ")
        val args = spec.split(' ')
        return endings.split(' ').flatMap { ending ->
            val name = (NAMES[args[0]] ?: "-") + ending
            named(name = name, chain = NONE, rules = shape(kind = args[0], ending = unspaced(ending), args = args))
        }
    }

    // "e -(으)시 = eu 시 vai tbj + …"
    private fun specialLine(line: String): List<KoreanRule> {
        val (head, specs) = line.split(" = ")
        val (chain, name) = head.split(' ')
        val rules =
            specs.split(" + ").flatMap { spec ->
                val args = spec.split(' ')
                shape(kind = args[0], ending = unspaced(args[1]), args = args.drop(1))
            }
        return named(name = name, chain = chain, rules = rules)
    }

    // The rules under one name: chained ones follow what an outer ending left, others end the word.
    private fun named(name: String, chain: String, rules: List<KoreanRule>): List<KoreanRule> {
        val yo = if (name in NO_YO) 0L else KoreanState.YO
        val outer = if (name in NOMINAL) KoreanState.OUTER or KoreanState.MID or KoreanState.CASE else 0L
        val from = if (chain == NONE) yo or outer else KoreanState.parseAll(chain)
        return rules.map { it.copy(from = from, reason = unspaced(name)) }
    }

    private fun shape(kind: String, ending: String, args: List<String>): List<KoreanRule> {
        val hosts = args.getOrElse(HOSTS) { NONE }
        val prefinals = args.getOrElse(PREFINALS) { NONE }
        val extra = args.getOrElse(EXTRA) { NONE }
        val rules =
            when (kind) {
                "after" -> {
                    after(ending = ending, hosts = hosts, prefinals = prefinals)
                }

                "plain" -> {
                    plain(ending = ending, hosts = hosts, prefinals = prefinals)
                }

                "eu" -> {
                    withEu(ending = ending, hosts = hosts, prefinals = prefinals, euPrefinals = extra)
                }

                "euneun" -> {
                    euNeun(ending = ending, hosts = hosts, prefinals = if (args.size > PREFINALS) prefinals else "e")
                }

                "nda" -> {
                    nda(ending = ending, hosts = hosts, ndaHosts = if (args.size > PREFINALS) prefinals else VERB)
                }

                "seup" -> {
                    plain(
                        ending = "ㅂ$ending",
                        hosts = ALL,
                        prefinals = "e",
                    ) +
                        after(ending = "습$ending", hosts = VERBS, prefinals = "pf")
                }

                "exist" -> {
                    exist(ending)
                }

                "anida" -> {
                    listOf(anida(ending))
                }

                "copula" -> {
                    after(ending = ending, hosts = COPULA, prefinals = prefinals) + anida(ending)
                }

                "aeo" -> {
                    aeo(ending = ending.removePrefix("0"), prefinals = prefinals, options = extra)
                }

                else -> {
                    listOf(suffix(ending = ending, hosts = hosts))
                }
            }
        return rules
    }

    private fun after(ending: String, hosts: String, prefinals: String = NONE): List<KoreanRule> {
        val rules = mutableListOf<KoreanRule>()
        if (hosts != NONE) rules += rule(written = ending, stem = DA, to = hosts)
        if (prefinals != NONE) rules += rule(written = ending, stem = "", to = prefinals)
        return rules
    }

    private fun plain(ending: String, hosts: String, prefinals: String = NONE): List<KoreanRule> {
        val rules = after(ending = ending, hosts = hosts, prefinals = prefinals)
        val stems = hosts.replace(oldValue = COPULA, newValue = "").ifEmpty { NONE }
        val isDroppingRieul = stems != NONE && DROPS_RIEUL.containsMatchIn(HangulJamo.split(ending))
        return if (isDroppingRieul) rules + rule(written = ending, stem = "ㄹ다", to = stems) else rules
    }

    private fun withEu(ending: String, hosts: String, prefinals: String, euPrefinals: String): List<KoreanRule> {
        val rules = plain(ending = ending, hosts = hosts, prefinals = prefinals).toMutableList()
        val stems = hosts.replace(oldValue = COPULA, newValue = "").ifEmpty { NONE }
        val linked = "으$ending"
        if (stems != NONE) {
            rules += rule(written = linked, stem = DA, to = stems)
            rules += rule(written = "우$ending", stem = "ㅂ다", to = stems)
            rules += rule(written = linked, stem = "ㅅ다", to = stems)
            rules += rule(written = "ㄹ으$ending", stem = "ㄷ다", to = stems)
        }
        if (ADJECTIVE in hosts) rules += rule(written = ending, stem = "ㅎ다", to = ADJECTIVE)
        if (euPrefinals != NONE) rules += rule(written = linked, stem = "", to = euPrefinals)
        return rules
    }

    private fun euNeun(ending: String, hosts: String, prefinals: String): List<KoreanRule> =
        withEu(ending = "ㄴ$ending", hosts = hosts, prefinals = prefinals, euPrefinals = NONE) +
            plain(ending = NEUN + ending, hosts = VERB, prefinals = "pfe") +
            exist(NEUN + ending)

    private fun nda(ending: String, hosts: String, ndaHosts: String): List<KoreanRule> =
        plain(ending = "ㄴ$ending", hosts = ndaHosts, prefinals = "e") +
            after(ending = NEUN + ending, hosts = VERB) +
            plain(ending = ending, hosts = hosts, prefinals = "pfe")

    private fun exist(ending: String): List<KoreanRule> =
        listOf("있", "없").map { rule(written = it + ending, stem = it + DA, to = ADJECTIVE) }

    private fun anida(ending: String): KoreanRule = rule(written = "아니$ending", stem = "아니다", to = ADJECTIVE)

    // Options: h = also after (으)시 (하셔서), n = not after a swallowed vowel, x = not after 이다.
    private fun aeo(ending: String, prefinals: String, options: String): List<KoreanRule> {
        val rules = mutableListOf<KoreanRule>()
        for ((written, stem, hosts) in AEO_STEMS) {
            val allowed = if ('x' in options) hosts.replace(oldValue = COPULA, newValue = "") else hosts
            rules += rule(written = written + ending, stem = stem, to = allowed)
        }
        if ('n' !in options) rules += ABSORBING_VOWELS.map { rule(written = it + ending, stem = it + DA, to = VERBS) }
        if (prefinals != NONE) rules += rule(written = "어$ending", stem = "", to = prefinals)
        if ('h' in options) rules += listOf("셔", "시어").map { rule(written = it + ending, stem = "시", to = "e") }
        return rules
    }

    // "네>ㅎ다": written > dictionary form (either may be empty).
    private fun suffix(ending: String, hosts: String): KoreanRule {
        val (written, stem) = ending.split('>')
        return rule(written = written, stem = stem, to = hosts)
    }

    private fun rule(written: String, stem: String, to: String): KoreanRule {
        val states = KoreanState.parseAll(to)
        return KoreanRule(
            suffix = HangulJamo.split(written),
            replacement = HangulJamo.split(stem),
            from = 0L,
            to = states,
            reason = "",
        )
    }

    private fun unspaced(text: String): String = text.replace(oldChar = '_', newChar = ' ')
}
