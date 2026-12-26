package io.github.wilsonnet.droidsentenceminer.lang.ko

import io.github.wilsonnet.droidsentenceminer.library.LibraryProfile
import io.github.wilsonnet.droidsentenceminer.library.sources.Wikisource

// Korea extended its term to life + 70 in 2013 without reviving what had expired under life + 50.
private const val LAST_FREE_DEATH_YEAR = 1962

/** The Korean Public Library: Korean Wikisource. Levels map to TOPIK, which starts reading at level 2. */
internal val KOREAN_LIBRARY =
    LibraryProfile(
        sources = listOf(Wikisource),
        bands = listOf("TOPIK 2", "TOPIK 3", "TOPIK 4", "TOPIK 5", "TOPIK 6"),
        homeLastDeathYear = LAST_FREE_DEATH_YEAR,
    )
