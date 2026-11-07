package dev.shareflow.app

import org.junit.Assert.assertEquals
import org.junit.Test

class LibrarySearchTest {
    private val links = listOf(
        SavedLink(1, "https://android.example/", "Room guide", "Compare migrations", LinkCategory.READ, 1),
        SavedLink(2, "https://video.example/", "Tour", "Watch after lunch", LinkCategory.WATCH, 2),
    )

    @Test
    fun searchesAllFieldsWithoutTreatingSymbolsAsWildcards() {
        listOf("room", "ANDROID.EXAMPLE", " migrations ", "Read").forEach { query ->
            assertEquals(listOf(1L), links.matching(query, null).map { it.id })
        }
        assertEquals(emptyList<SavedLink>(), links.matching("%", null))
    }

    @Test
    fun combinesSearchAndCategoryFilter() {
        assertEquals(links, links.matching("  ", null))
        assertEquals(listOf(links[1]), links.matching("example", LinkCategory.WATCH))
        assertEquals(emptyList<SavedLink>(), links.matching("Room", LinkCategory.WATCH))
    }
}
