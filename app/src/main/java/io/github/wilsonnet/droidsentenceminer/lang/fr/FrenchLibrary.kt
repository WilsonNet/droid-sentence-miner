package io.github.wilsonnet.droidsentenceminer.lang.fr

import io.github.wilsonnet.droidsentenceminer.library.LibraryProfile
import io.github.wilsonnet.droidsentenceminer.library.sources.ProjectGutenberg
import io.github.wilsonnet.droidsentenceminer.library.sources.Wikisource

/** The French Public Library: Project Gutenberg and French Wikisource, the largest Wikisource of all. Levels map to CEFR bands. */
internal val FRENCH_LIBRARY =
    LibraryProfile(
        sources = listOf(ProjectGutenberg, Wikisource),
        bands = LibraryProfile.CEFR,
    )
