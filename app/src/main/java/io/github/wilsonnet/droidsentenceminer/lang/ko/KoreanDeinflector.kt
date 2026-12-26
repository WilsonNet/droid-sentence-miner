package io.github.wilsonnet.droidsentenceminer.lang.ko

import io.github.wilsonnet.droidsentenceminer.lang.Candidate

/**
 * Dictionary forms of a written Korean word: undoes endings, particles and the copula
 * ([KoreanRules]) one after the other on the word's jamo, shortest chains first, so
 * 먹었습니다 gives 먹다 and 학교에서는 gives 학교.
 */
internal object KoreanDeinflector {
    private const val MAX_STEPS = 6
    private const val MAX_CANDIDATES = 200

    private data class Node(val jamo: String, val state: Long, val reasons: List<String>)

    /** [surface] itself, then every dictionary form it can come from. */
    fun deinflect(surface: String): List<Candidate> {
        val found = LinkedHashMap<Pair<String, Long>, Candidate>()
        found[surface to 0L] = Candidate(term = surface, conditions = 0L)
        val irregular = KoreanParticles.irregular(surface)
        if (irregular != null) {
            val (term, particle) = irregular
            val reasons = listOf(particle).filter { it.isNotEmpty() }.map(KoreanGlosses::label)
            // 그것 and its spoken form 그거 are both listed.
            for (spelling in listOf(term, term.replace(oldChar = '것', newChar = '거')).distinct()) {
                add(found = found, term = spelling, state = KoreanState.PN, reasons = reasons)
            }
        }
        // 그건 is 그것 + 은 and nothing else; one syllable (난, 건) can also be a verb form.
        val isSettled = irregular != null && surface.length > 1
        val isKorean = surface.isNotEmpty() && (HangulJamo.isSyllable(surface.last()) || HangulJamo.isConsonant(surface.last()))
        if (isKorean && !isSettled) search(surface = surface, found = found)
        return found.values.toList()
    }

    // Breadth first, so a form's shortest chain is the one kept.
    private fun search(surface: String, found: MutableMap<Pair<String, Long>, Candidate>) {
        val seen = HashSet<Pair<String, Long>>()
        var level = listOf(Node(jamo = HangulJamo.split(surface), state = 0L, reasons = emptyList()))
        var step = 0
        while (level.isNotEmpty() && step < MAX_STEPS && found.size < MAX_CANDIDATES) {
            val next = level.flatMap(::undo).filter { seen.add(it.jamo to it.state) }
            next.forEach { node ->
                val state = node.state and KoreanState.DICTIONARY
                if (state != 0L) add(found = found, term = HangulJamo.join(node.jamo), state = state, reasons = labels(node))
            }
            level = next
            step++
        }
    }

    // A bare copula is no word of its own: 학생이다 only matters as 학생 + 이다.
    private fun add(
        found: MutableMap<Pair<String, Long>, Candidate>,
        term: String,
        state: Long,
        reasons: List<String>,
    ) {
        val isPhantom = state == KoreanState.IDA && term != "이다"
        if (!isPhantom) found.putIfAbsent(term to state, Candidate(term = term, conditions = state, reasons = ArrayDeque(reasons)))
    }

    // Every rule whose suffix ends the node's text.
    private fun undo(node: Node): List<Node> {
        val next = ArrayList<Node>()
        val longest = minOf(a = KoreanRules.MAX_SUFFIX, b = node.jamo.length)
        for (length in 0..longest) {
            val suffix = node.jamo.substring(node.jamo.length - length)
            val rules = KoreanRules.BY_SUFFIX[suffix].orEmpty()
            rules.filter { applies(rule = it, node = node) }.mapTo(next) { rule ->
                val stem = node.jamo.dropLast(length) + rule.replacement
                Node(jamo = stem, state = rule.to, reasons = listOf(rule.reason) + node.reasons)
            }
        }
        return next
    }

    private fun applies(rule: KoreanRule, node: Node): Boolean {
        val isInState = node.state == 0L || node.state and rule.from != 0L
        val rest = node.jamo.length - rule.suffix.length
        val hasStem = rest + rule.replacement.length > 1
        return isInState && hasStem && isHost(host = rule.host, last = node.jamo.getOrNull(rest - 1))
    }

    private fun isHost(host: KoreanRule.Host, last: Char?): Boolean {
        val isVowel = last != null && HangulJamo.isVowel(last)
        val isAllowed =
            when (host) {
                KoreanRule.Host.ANY -> true
                KoreanRule.Host.VOWEL -> isVowel
                KoreanRule.Host.CONSONANT -> last != null && !isVowel
                KoreanRule.Host.VOWEL_OR_RIEUL -> isVowel || last == 'ㄹ'
            }
        // Digits and Latin letters (3은, TV는) are read aloud: either form can be right.
        val isJamo = last == null || isVowel || HangulJamo.isConsonant(last)
        return isAllowed || !isJamo
    }

    private fun labels(node: Node): List<String> = node.reasons.map(KoreanGlosses::label)
}
