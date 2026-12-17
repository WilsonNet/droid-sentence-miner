package io.github.wilsonnet.droidsentenceminer.library

/**
 * What the Public Library offers for one study language: its sources and how its levels map to
 * the exam scale learners know. Each language module declares its own (`LanguageModule.library`).
 *
 * @property sources where its books come from, best first; search queries them in this order.
 * @property bands the nearest exam band for levels 1 to 5 (JLPT for Japanese, CEFR otherwise).
 * @property isVerticalTitle whether jackets set the title top to bottom (Japanese).
 * @property pacePerMinute a learner's reading pace in words (characters for Japanese) a minute, for the time estimate.
 * @property homeLastDeathYear the latest death year whose works are free in the sources' own country, when its term
 *   is not life + 70 (Japan: authors who died by 1967 stayed free when the term was extended in 2018); null = life + 70.
 */
class LibraryProfile(
    val sources: List<LibrarySource>,
    val bands: List<String>,
    val isVerticalTitle: Boolean = false,
    val pacePerMinute: Int = DEFAULT_PACE,
    val homeLastDeathYear: Int? = null,
) {
    /**
     * Whether an author who died in [died] may still be under copyright in life + 70 countries in [year]:
     * the book is free in the sources' country, so the sheet says where it is not yet.
     */
    fun isFreeAtHomeOnly(died: Int, year: Int): Boolean = died > year - LIFE_PLUS

    /** The source [id], null when this language doesn't use it. */
    fun source(id: String): LibrarySource? = sources.firstOrNull { it.id == id }

    /** The exam band of [level] (1-based), empty when out of range. */
    fun band(level: Int): String = bands.getOrElse(level - 1) { "" }

    /** CEFR bands, shared by the languages measured on that scale. */
    companion object {
        /** A learner's pace in a spaced language: about 150 words a minute. */
        const val DEFAULT_PACE = 150

        /** Copyright lasts this many years after the author's death in most of the world (the year of death included). */
        const val LIFE_PLUS = 71

        /** Levels 1 to 5 on the CEFR scale. */
        val CEFR = listOf("A2", "B1", "B2", "C1", "C2")
    }
}

/** The five difficulty levels, the same in every language; [LibraryProfile.bands] names the exam band. */
enum class LibraryLevel(
    /** 1 to 5. */
    val number: Int,
    /** Its name in the ladder. */
    val title: String,
    /** What a reader meets at this level. */
    val description: String,
) {
    /** Level 1. */
    STARTER(
        number = 1,
        title = "Starter",
        description = "Children's stories, fables and picture books: short, simple sentences. Your first native book.",
    ),

    /** Level 2. */
    EASY(
        number = 2,
        title = "Easy",
        description = "Short stories and children's classics: everyday words and a clear plot.",
    ),

    /** Level 3. */
    INTERMEDIATE(
        number = 3,
        title = "Intermediate",
        description = "Popular novels and short stories for adults, with some literary words.",
    ),

    /** Level 4. */
    ADVANCED(
        number = 4,
        title = "Advanced",
        description = "The great novels: long sentences, period vocabulary and a rich style.",
    ),

    /** Level 5. */
    EXPERT(
        number = 5,
        title = "Expert",
        description = "Classical style, dialect, verse or very long sentences: a challenge for native readers too.",
    ),
    ;

    /** Looks levels up by number. */
    companion object {
        /** The level numbered [number], clamped to 1..5. */
        fun from(number: Int): LibraryLevel =
            entries[(number - 1).coerceIn(minimumValue = 0, maximumValue = entries.size - 1)]
    }
}

/** Book genres used by the catalogs, with their English labels. */
enum class BookGenre(
    /** The catalog's id. */
    val id: String,
    /** Shown on chips and in the book sheet. */
    val label: String,
) {
    /** Children's books. */
    CHILDREN(id = "children", label = "Children's"),

    /** Folk tales. */
    FOLK_TALE(id = "folk-tale", label = "Folk tale"),

    /** Fairy tales. */
    FAIRY_TALE(id = "fairy-tale", label = "Fairy tales"),

    /** Short stories. */
    SHORT_STORY(id = "short-story", label = "Short stories"),

    /** Novellas. */
    NOVELLA(id = "novella", label = "Novella"),

    /** Novels. */
    NOVEL(id = "novel", label = "Novel"),

    /** Mysteries. */
    MYSTERY(id = "mystery", label = "Mystery"),

    /** Adventure. */
    ADVENTURE(id = "adventure", label = "Adventure"),

    /** Science fiction. */
    SCIENCE_FICTION(id = "science-fiction", label = "Science fiction"),

    /** Horror and the uncanny. */
    HORROR(id = "horror", label = "Horror"),

    /** Plays. */
    DRAMA(id = "drama", label = "Play"),

    /** Poetry. */
    POETRY(id = "poetry", label = "Poetry"),

    /** Essays. */
    ESSAY(id = "essay", label = "Essays"),
    ;

    /** Looks genres up by catalog id. */
    companion object {
        /** The label of [id], the id itself when unknown. */
        fun labelOf(id: String): String = entries.firstOrNull { it.id == id }?.label ?: id
    }
}
