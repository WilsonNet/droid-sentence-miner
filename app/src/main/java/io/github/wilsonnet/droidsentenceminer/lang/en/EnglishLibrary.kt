package io.github.wilsonnet.droidsentenceminer.lang.en

import io.github.wilsonnet.droidsentenceminer.library.LibraryProfile
import io.github.wilsonnet.droidsentenceminer.library.sources.ProjectGutenberg

/**
 * The English Public Library: Project Gutenberg, whose English shelf is the largest
 * public-domain collection there is. Levels map to CEFR bands.
 */
internal val ENGLISH_LIBRARY =
    LibraryProfile(
        sources = listOf(ProjectGutenberg),
        bands = LibraryProfile.CEFR,
    )
