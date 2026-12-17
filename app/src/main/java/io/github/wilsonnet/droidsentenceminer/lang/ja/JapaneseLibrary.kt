package io.github.wilsonnet.droidsentenceminer.lang.ja

import io.github.wilsonnet.droidsentenceminer.library.LibraryProfile

/**
 * The Japanese Public Library: Aozora Bunko only (it has nearly every Japanese public-domain
 * classic, typed in and proofread, with ruby). Levels map to JLPT bands; jackets set titles
 * vertically. 250 characters a minute is a comfortable learner's pace (natives read ~500). Japan's
 * term was life + 50 until 2018, so authors who died by 1967 (Ogawa Mimei, Edogawa Ranpo, Tanizaki)
 * are free there and on Aozora, though not yet in life + 70 countries.
 */
internal val JAPANESE_LIBRARY =
    LibraryProfile(
        sources = listOf(AozoraBunko),
        bands = listOf("N4", "N3", "N3–N2", "N2–N1", "N1+"),
        isVerticalTitle = true,
        pacePerMinute = 250,
        homeLastDeathYear = 1967,
    )
