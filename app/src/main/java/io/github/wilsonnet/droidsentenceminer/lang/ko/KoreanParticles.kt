package io.github.wilsonnet.droidsentenceminer.lang.ko

/**
 * What gets glued onto Korean nouns: particles in the order they stack (사람들에게만은 = 사람 + 들 +
 * 에게 + 만 + 은), the copula 이다 (학생입니다, 친구였다) and 하다/되다 making verbs of nouns. Yomitan
 * leaves these to the reader (it shows a match for every prefix of the text); here a tap selects
 * the whole word, so its noun has to be found.
 */
@Suppress("MultilineRawStringIndentation") // ktlint wants the tables level with their quotes.
internal object KoreanParticles {
    private const val NOUN = KoreanState.N or KoreanState.PN

    // Particles, outermost group first: what they follow : particles. c = after a consonant, v = after a
    // vowel, r = after a vowel or ㄹ, * = after anything.
    private val OUTER =
        """
        c : 은 이 을 이나 이란 이라도 이라고 이라는 이야 이든 이든지 이며 이랑 과 아 이여
        v : 는 가 를 나 란 라도 라고 라는 야 든 든지 며 랑 와 여
        * : 도 의 요 이야말로 야말로 인들 이라면 하고 커녕 은커녕 는커녕 들도 만이 만은 만을
        """.trimIndent()
    private val MID =
        """
        * : 만 까지 부터 조차 마저 밖에 뿐 마다 대로 만큼 처럼 보다 같이 치고 까지만 만치 마냥 이나마 정도 쯤
        """.trimIndent()
    private val CASE =
        """
        c : 으로 으로서 으로써 이랑 과 으로부터
        r : 로 로서 로써 로부터
        v : 랑 와
        * : 에 에서 에게 에게서 한테 한테서 께 께서 하고 더러 보고 에서부터 에다 에다가 엔 에선 에겐 한텐 서 부로
        """.trimIndent()
    private val HOSTS =
        mapOf(
            "c" to KoreanRule.Host.CONSONANT,
            "v" to KoreanRule.Host.VOWEL,
            "r" to KoreanRule.Host.VOWEL_OR_RIEUL,
            "*" to KoreanRule.Host.ANY,
        )

    // Pronouns that change before a particle, and 것 worn down to 거/게.
    private val IRREGULAR =
        mapOf(
            "내가" to "나 가", "네가" to "너 가", "니가" to "너 가", "제가" to "저 가", "누가" to "누구 가",
            "내게" to "나 에게", "네게" to "너 에게", "제게" to "저 에게", "내" to "나 의", "네" to "너 의", "제" to "저 의",
            "이게" to "이것 이", "그게" to "그것 이", "저게" to "저것 이", "이건" to "이것 은", "그건" to "그것 은",
            "저건" to "저것 은", "이걸" to "이것 을", "그걸" to "그것 을", "저걸" to "저것 을", "게" to "것 이", "건" to "것 은",
            "걸" to "것 을", "거" to "것", "거야" to "것 이야", "거예요" to "것 이에요", "겁니다" to "것 입니다", "뭘" to "무엇 을",
            "뭐" to "무엇", "뭐가" to "무엇 이", "뭔" to "무엇 인", "뭔가" to "무엇 인가", "여기서" to "여기 에서",
            "거기서" to "거기 에서", "저기서" to "저기 에서", "어디서" to "어디 에서", "우릴" to "우리 를", "우린" to "우리 는",
        )

    // Verbs made from nouns: 공부하다 is listed, newer ones (구글링하다) only as the noun.
    private val NOUN_VERBS = listOf("하다", "되다", "시키다", "당하다", "받다", "스럽다", "답다")

    /** Rules for particles, the copula and noun + 하다. */
    fun rules(): List<KoreanRule> {
        val outer = layer(text = OUTER, from = 0L, to = NOUN or KoreanState.OUTER)
        val mid = layer(text = MID, from = KoreanState.OUTER, to = NOUN or KoreanState.MID)
        val case = layer(text = CASE, from = KoreanState.OUTER or KoreanState.MID, to = NOUN or KoreanState.CASE)
        val beforePlural = KoreanState.OUTER or KoreanState.MID or KoreanState.CASE
        val plural =
            particle(text = "들", host = KoreanRule.Host.ANY, from = beforePlural, to = NOUN or KoreanState.PLURAL)
        return outer + mid + case + plural + polite() + contracted() + copula() + nounVerbs()
    }

    /** The dictionary form behind an irregular pronoun + particle and the particle, if [word] is one. */
    fun irregular(word: String): Pair<String, String>? {
        val parts = IRREGULAR[word]?.split(' ')
        return parts?.let { it.first() to it.drop(1).joinToString("") }
    }

    private fun layer(text: String, from: Long, to: Long): List<KoreanRule> {
        val rules =
            text.lines().flatMap { line ->
                val (host, particles) = line.split(" : ")
                particles.split(' ').map { particle(text = it, host = HOSTS.getValue(host), from = from, to = to) }
            }
        return rules
    }

    private fun particle(text: String, host: KoreanRule.Host, from: Long, to: Long): KoreanRule =
        KoreanRule(suffix = HangulJamo.split(text), replacement = "", from = from, to = to, reason = text, host = host)

    // 요 after a finished ending: 하는데요, 갈게요, 하거든요.
    private fun polite(): KoreanRule = particle(text = "요", host = KoreanRule.Host.ANY, from = 0L, to = KoreanState.YO)

    // 난, 이걸, 친굴: 는/를 worn down to a final consonant.
    private fun contracted(): List<KoreanRule> {
        val rules =
            listOf("ㄴ" to "는", "ㄹ" to "를").map { (written, whole) ->
                particle(text = written, host = KoreanRule.Host.VOWEL, from = 0L, to = KoreanState.PN).copy(reason = whole)
            }
        return rules
    }

    // 학생이다 → 학생; after a vowel 이 drops (친구다 → 친구).
    private fun copula(): List<KoreanRule> {
        val whole =
            particle(text = "이다", host = KoreanRule.Host.ANY, from = KoreanState.IDA, to = NOUN or KoreanState.OUTER)
        return listOf(whole, whole.copy(suffix = HangulJamo.split("다"), host = KoreanRule.Host.VOWEL))
    }

    private fun nounVerbs(): List<KoreanRule> {
        val rules =
            NOUN_VERBS.map { verb ->
                val from = KoreanState.V or KoreanState.ADJ
                particle(text = verb, host = KoreanRule.Host.ANY, from = from, to = KoreanState.N)
            }
        return rules
    }
}
