package io.github.wilsonnet.droidsentenceminer.dict

import kotlin.math.log10

/**
 * Yomitan-aligned ranking for lookup and scan results.
 *
 * Groups term hits by headword (`expression`, normalized `reading`, `deinflectionReasons`) so a
 * higher-priority dictionary with obscure readings or score 0 cannot drag a rare headword ahead
 * of the common word, then ranks headwords by:
 * 1. Shortest deinflection chain (exact matches before inflected forms),
 * 2. Primary (highest-priority) frequency dictionary rank / occurrence count,
 * 3. Dictionary popularity/archaism tag tiers (e.g. Jitendex `popular` / `frequent` / `archaism`),
 * 4. Secondary frequency dictionaries in priority order,
 * 5. Exact expression / case-insensitive expression / reading match,
 * 6. Highest-priority dictionary containing the headword, then per-dictionary term scores.
 *
 * With `isFrequencyFirst` ([io.github.wilsonnet.droidsentenceminer.lang.LookupFeature.FREQUENCY_FIRST]) a word's
 * commonness and its deinflection are weighed together ([likelihood]) before all of these.
 */
internal object TermRanker {
    private const val FREQ_MODE = "freq"
    private const val TAG_POPULAR = "popular"
    private const val TAG_FREQUENT = "frequent"
    private const val TAG_ARCHAISM = "archaism"
    private const val TIER_POPULAR_AND_FREQUENT = 3
    private const val TIER_POPULAR = 2
    private const val TIER_FREQUENT = 1
    private const val TIER_NEUTRAL = 0
    private const val TIER_ARCHAISM = -1

    private const val UNLISTED_LOG_RANK = 6.0
    private const val DEINFLECTED_COST = 1.0
    private const val STEP_COST = 0.2

    private data class GroupKey(val expression: String, val readingKey: String, val reasons: List<String>)

    private data class RankContext(
        val surface: String,
        val frequencies: List<TermMetaResult>,
        val primaryFreqDict: String?,
        val secondaryFreqDicts: List<String>,
        val allDictPriorities: List<Int>,
        val tagCategories: Map<Long, Map<String, String>>,
        val isFrequencyFirst: Boolean,
    )

    private data class RankedGroup(
        val likelihood: Double,
        val deinflectionDepth: Int,
        val primaryFreq: Long,
        val tagTier: Int,
        val secondaryFreqs: List<Long>,
        val isExactExpression: Boolean,
        val isIgnoreCaseExpression: Boolean,
        val isExactReading: Boolean,
        val minDictPriority: Int,
        val scoresByDict: List<Int>,
        val termCount: Int,
        val terms: List<TermResult>,
    )

    /** Ranks [terms] for [surface] using [frequencies] (in dictionary priority order) and [tagCategories]. */
    fun rank(
        surface: String,
        terms: List<TermResult>,
        frequencies: List<TermMetaResult>,
        tagCategories: Map<Long, Map<String, String>>,
        isSeparateHomographs: Boolean,
        isFrequencyFirst: Boolean = false,
    ): List<TermResult> {
        if (terms.size <= 1) return terms
        val deduped =
            terms.distinctBy { term ->
                val glossary = if (isSeparateHomographs) term.glossaryJson else ""
                "${term.dictId}:${term.expression}:${term.reading}:${term.sequence}:${term.definitionTags}:$glossary"
            }
        val freqDicts =
            frequencies
                .asSequence()
                .filter { it.mode == FREQ_MODE }
                .map { it.dictionaryTitle }
                .distinct()
                .toList()
        val allDictPriorities =
            deduped
                .asSequence()
                .map { it.dictionaryPriority }
                .distinct()
                .sorted()
                .toList()
        val context =
            RankContext(
                surface = surface,
                frequencies = frequencies,
                primaryFreqDict = freqDicts.firstOrNull(),
                secondaryFreqDicts = freqDicts.drop(1),
                allDictPriorities = allDictPriorities,
                tagCategories = tagCategories,
                isFrequencyFirst = isFrequencyFirst,
            )
        val grouped =
            deduped.groupBy { term ->
                val keyReading = kanaKey(term.reading.ifBlank { term.expression })
                GroupKey(expression = term.expression, readingKey = keyReading, reasons = term.deinflectionReasons)
            }
        val groupComparator = Comparator<RankedGroup> { first, second -> compareGroups(first = first, second = second) }
        val rankedGroups =
            grouped.values.map { groupTerms ->
                toRankedGroup(groupTerms = groupTerms, context = context)
            }
        return rankedGroups.sortedWith(groupComparator).flatMap { it.terms }
    }

    // Builds one RankedGroup with its dictionary entries kept in dictionary priority order.
    private fun toRankedGroup(groupTerms: List<TermResult>, context: RankContext): RankedGroup {
        val termOrder = compareBy<TermResult> { it.dictionaryPriority }.thenByDescending { it.score }
        val sortedTerms = groupTerms.sortedWith(termOrder)
        val sample = sortedTerms.first()
        val displayReading = sortedTerms.firstOrNull { it.reading.isNotBlank() }?.reading.orEmpty()
        val headwordReading = displayReading.ifBlank { sample.expression }
        val headwordFreqs = Frequencies.forHeadword(metas = context.frequencies, expression = sample.expression, reading = headwordReading)
        val surfaceKey = kanaKey(context.surface)
        val secondaryFreqs =
            context.secondaryFreqDicts.map { dict ->
                dictSortValue(headwordFreqs = headwordFreqs, dictionary = dict)
            }
        val primaryFreq = dictSortValue(headwordFreqs = headwordFreqs, dictionary = context.primaryFreqDict)
        val depth = sample.deinflectionReasons.size
        return RankedGroup(
            likelihood = if (context.isFrequencyFirst) likelihood(ranks = listOf(primaryFreq) + secondaryFreqs, depth = depth) else 0.0,
            deinflectionDepth = depth,
            primaryFreq = primaryFreq,
            tagTier = computeTagTier(groupTerms = sortedTerms, tagCategories = context.tagCategories),
            secondaryFreqs = secondaryFreqs,
            isExactExpression = sample.expression == context.surface,
            isIgnoreCaseExpression = sample.expression.equals(context.surface, ignoreCase = true),
            isExactReading = displayReading.isNotEmpty() && kanaKey(displayReading) == surfaceKey,
            minDictPriority = sortedTerms.minOf { it.dictionaryPriority },
            scoresByDict = scoresByPriority(groupTerms = sortedTerms, allDictPriorities = context.allDictPriorities),
            termCount = sortedTerms.size,
            terms = sortedTerms,
        )
    }

    // Smaller is likelier: the order of magnitude of the first known rank, plus what undoing endings costs.
    private fun likelihood(ranks: List<Long>, depth: Int): Double {
        val rank = ranks.firstOrNull { it in 1 until Long.MAX_VALUE }
        val logRank = rank?.let { log10(it.toDouble()) } ?: UNLISTED_LOG_RANK
        val cost = if (depth == 0) 0.0 else DEINFLECTED_COST + depth * STEP_COST
        return logRank + cost
    }

    // Popular/frequent tags outrank neutral forms, which outrank archaic/rare forms.
    private fun computeTagTier(groupTerms: List<TermResult>, tagCategories: Map<Long, Map<String, String>>): Int {
        val seen = HashSet<String>()
        for (term in groupTerms) {
            val categories = tagCategories[term.dictId] ?: continue
            collectCategories(rawTags = term.definitionTags, categories = categories, out = seen)
            collectCategories(rawTags = term.termTags, categories = categories, out = seen)
        }
        val tier =
            when {
                TAG_POPULAR in seen && TAG_FREQUENT in seen -> TIER_POPULAR_AND_FREQUENT
                TAG_POPULAR in seen -> TIER_POPULAR
                TAG_FREQUENT in seen -> TIER_FREQUENT
                TAG_ARCHAISM in seen -> TIER_ARCHAISM
                else -> TIER_NEUTRAL
            }
        return tier
    }

    private fun collectCategories(rawTags: String, categories: Map<String, String>, out: MutableSet<String>) {
        if (rawTags.isBlank()) return
        for (tag in rawTags.split(' ')) {
            if (tag.isNotBlank()) {
                categories[tag]?.let { out += it }
            }
        }
    }

    // Smaller is better: positive rank for rank-based dicts, negative count for occurrence-based dicts.
    private fun dictSortValue(headwordFreqs: List<Frequency>, dictionary: String?): Long {
        val rows =
            if (dictionary == null) {
                emptyList()
            } else {
                headwordFreqs.filter { it.dictionary == dictionary && it.value > 0L }
            }
        val value =
            when {
                rows.isEmpty() -> Long.MAX_VALUE
                rows.first().isOccurrenceBased -> -rows.maxOf { it.value }
                else -> rows.minOf { it.value }
            }
        return value
    }

    // Fixed-length vector across all present dict priorities so TimSort sees a strict weak ordering.
    private fun scoresByPriority(groupTerms: List<TermResult>, allDictPriorities: List<Int>): List<Int> {
        val maxByPriority = HashMap<Int, Int>(groupTerms.size)
        for (term in groupTerms) {
            val current = maxByPriority[term.dictionaryPriority]
            if (current == null || term.score > current) {
                maxByPriority[term.dictionaryPriority] = term.score
            }
        }
        return allDictPriorities.map { priority -> maxByPriority[priority] ?: 0 }
    }

    // Total-order tie-breaker chain across RankedGroups.
    private fun compareGroups(first: RankedGroup, second: RankedGroup): Int {
        val primary =
            listOf(
                first.likelihood.compareTo(second.likelihood),
                first.deinflectionDepth.compareTo(second.deinflectionDepth),
                first.primaryFreq.compareTo(second.primaryFreq),
                second.tagTier.compareTo(first.tagTier),
                compareLongLists(first = first.secondaryFreqs, second = second.secondaryFreqs),
                second.isExactExpression.compareTo(first.isExactExpression),
                second.isIgnoreCaseExpression.compareTo(first.isIgnoreCaseExpression),
                second.isExactReading.compareTo(first.isExactReading),
                first.minDictPriority.compareTo(second.minDictPriority),
                compareIntListsDesc(first = first.scoresByDict, second = second.scoresByDict),
                second.termCount.compareTo(first.termCount),
            )
        return primary.firstOrNull { it != 0 } ?: 0
    }

    private fun compareLongLists(first: List<Long>, second: List<Long>): Int {
        for (index in first.indices) {
            val diff = first[index].compareTo(second[index])
            if (diff != 0) return diff
        }
        return 0
    }

    private fun compareIntListsDesc(first: List<Int>, second: List<Int>): Int {
        for (index in first.indices) {
            val diff = second[index].compareTo(first[index])
            if (diff != 0) return diff
        }
        return 0
    }
}
