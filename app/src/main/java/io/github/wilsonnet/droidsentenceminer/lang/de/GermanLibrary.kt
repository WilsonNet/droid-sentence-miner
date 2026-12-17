package io.github.wilsonnet.droidsentenceminer.lang.de

import io.github.wilsonnet.droidsentenceminer.library.LibraryProfile
import io.github.wilsonnet.droidsentenceminer.library.sources.ProjectGutenberg
import io.github.wilsonnet.droidsentenceminer.library.sources.Wikisource

/**
 * The German Public Library: Project Gutenberg (EPUBs, fast) and German Wikisource (proofread
 * transcriptions, many not on Gutenberg: Marlitt, Suttner, Schnitzler). Levels map to CEFR bands.
 */
internal val GERMAN_LIBRARY =
    LibraryProfile(
        sources = listOf(ProjectGutenberg, Wikisource),
        bands = LibraryProfile.CEFR,
    )
