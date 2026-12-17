package io.github.wilsonnet.droidsentenceminer.library

import io.github.wilsonnet.droidsentenceminer.lang.Languages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class LibraryCatalogTest {
    private val catalogs =
        Languages.ALL.associate { language ->
            language.code to CatalogStore.parse(File("src/main/assets/library/${language.code}.json").readText())
        }

    @Test
    fun `every study language ships a catalog of this schema`() {
        catalogs.forEach { (code, catalog) -> assertNotNull("catalog for $code", catalog) }
    }

    @Test
    fun `every book has an author, a level, a source its language offers and a unique key`() {
        catalogs.forEach { (code, catalog) ->
            val profile = Languages.byCode(code).library
            assertNotNull(profile)
            val books = catalog!!.books
            books.forEach { book ->
                assertNotNull("${book.id}: author ${book.author}", catalog.author(book.author))
                assertTrue("${book.id}: level ${book.level}", book.level in 1..5)
                assertNotNull("${book.id}: source ${book.source}", profile!!.source(book.source))
                assertTrue("${book.id}: no summary", book.summary.isNotBlank())
                assertTrue("${book.id}: no length", book.metrics.length > 0)
            }
            assertEquals("$code keys", books.size, books.map { it.key }.toSet().size)
            assertEquals("$code ids", books.size, books.map { it.id }.toSet().size)
        }
    }

    @Test
    fun `every level has books and every author has works`() {
        catalogs.forEach { (code, catalog) ->
            for (level in 1..5) assertTrue("$code level $level", catalog!!.level(level).isNotEmpty())
            catalog!!.authors.forEach { assertTrue("$code ${it.id}", catalog.worksOf(it.id).isNotEmpty()) }
        }
    }

    @Test
    fun `authors are in the public domain where their source is`() {
        catalogs.forEach { (code, catalog) ->
            val profile = Languages.byCode(code).library!!
            val lastDeath = profile.homeLastDeathYear ?: LocalDate.now().year - LibraryProfile.LIFE_PLUS
            catalog!!.authors.forEach { assertTrue("${it.name} died ${it.died}", it.died <= lastDeath) }
        }
    }

    @Test
    fun `levels list shortest first and works easiest first`() {
        val catalog = catalogs.getValue("en")!!
        val shelf = catalog.level(2).map { it.metrics.length }
        assertEquals(shelf.sorted(), shelf)
        val works = catalog.worksOf("austen").map { it.level }
        assertEquals(works.sorted(), works)
    }

    @Test
    fun `the pick of the day is a pick and stays the same all day`() {
        val catalog = catalogs.getValue("ja")!!
        val day = LocalDate.of(2026, 12, 17)
        val pick = PublicLibrary.pickOfTheDay(catalog = catalog, day = day)
        assertTrue(pick!!.isPick)
        assertEquals(pick, PublicLibrary.pickOfTheDay(catalog = catalog, day = day))
    }

    @Test
    fun `catalog search folds case and accents`() {
        val catalog = catalogs.getValue("fr")!!
        val hits = PublicLibrary.searchCatalog(catalog = catalog, query = "miserables")
        assertTrue(hits.any { it.id == "miserables" })
        assertTrue(PublicLibrary.searchCatalog(catalog = catalog, query = "  ").isEmpty())
    }

    @Test
    fun `a catalog of another schema is ignored`() {
        val text = """{"version": 99, "revision": 1, "language": "en", "authors": [], "books": []}"""
        assertEquals(null, CatalogStore.parse(text))
    }
}
