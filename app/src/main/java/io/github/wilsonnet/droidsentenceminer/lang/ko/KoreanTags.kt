package io.github.wilsonnet.droidsentenceminer.lang.ko

/** Korean dictionaries' `rules` column (n, pn, v, adj, ida) as [KoreanState] bits. */
internal object KoreanTags {
    private const val NOUN = KoreanState.N or KoreanState.PN

    /** The bits of [rules]; 0 when it names none. */
    fun mask(rules: String): Long {
        var mask = 0L
        for (rule in rules.split(' ', ',')) {
            val bit =
                when (rule) {
                    "v" -> KoreanState.V
                    "adj" -> KoreanState.ADJ
                    "ida" -> KoreanState.IDA
                    "n", "pn" -> NOUN
                    else -> 0L
                }
            mask = mask or bit
        }
        return mask
    }

    /** Whether a row with [mask] can be what a candidate in the states [conditions] came from. */
    fun matches(conditions: Long, mask: Long): Boolean {
        val isNoun = conditions and NOUN != 0L
        val isUntagged = mask == 0L && isNoun
        return conditions == 0L || conditions and mask != 0L || isUntagged
    }
}
