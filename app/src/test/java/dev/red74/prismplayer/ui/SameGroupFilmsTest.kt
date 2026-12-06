package dev.red74.prismplayer.ui

import dev.red74.prismplayer.data.Catalog
import dev.red74.prismplayer.data.Category
import dev.red74.prismplayer.data.Channel
import dev.red74.prismplayer.data.ContentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** "More like this" on a film page: films of the same group, never the film itself or a copy of it, at most eight. */
class SameGroupFilmsTest {
    private fun film(name: String, group: String = "Azione") =
        Channel(name, "http://x/movie/u/p/${name.hashCode()}.mkv", group, type = ContentType.MOVIE)

    private fun catalog(vararg groups: Pair<String, List<Channel>>) =
        Catalog(emptyList(), groups.map { Category(it.first, it.second) }, emptyList(), null, false, groups.sumOf { it.second.size })

    @Test
    fun leavesOutTheFilmItselfAndStopsAtEight() {
        val films = (1..20).map { film("Film numero $it") }
        val out = sameGroupFilms(catalog("Azione" to films), films[3])
        assertEquals(8, out.size)
        assertTrue(films[3] !in out)
    }

    @Test
    fun aCopyOfTheSameFilmIsNotShownAsSimilar() {
        val a = film("Dune (2021)")
        val copy = Channel("Dune (2021) 4K", "http://x/movie/u/p/other.mkv", "Azione", type = ContentType.MOVIE)
        val b = film("Heat (1995)")
        val out = sameGroupFilms(catalog("Azione" to listOf(a, copy, b)), a)
        assertEquals(listOf(b), out)
    }

    @Test
    fun otherGroupsAreNotMixedInAndAnUnknownGroupGivesNothing() {
        val a = film("Uno", "Azione")
        val other = film("Due", "Dramma")
        val c = catalog("Azione" to listOf(a), "Dramma" to listOf(other))
        assertTrue(sameGroupFilms(c, a).isEmpty())
        assertTrue(sameGroupFilms(c, film("Tre", "Inesistente")).isEmpty())
    }
}
