package dev.red74.prismplayer.data

import org.junit.Assert.assertEquals
import org.junit.Test

class RecentSearchesTest {
    @Test
    fun newestFirstWithoutRepeatsAndCapped() {
        var list = emptyList<String>()
        for (w in listOf("rai", "dazn", "Rai", "sky", "heat", "dune", "alien", "gomorra")) list = RecentSearches.push(list, w)
        assertEquals(RecentSearches.MAX, list.size)
        assertEquals("gomorra", list.first())
        assertEquals(1, list.count { it.equals("rai", ignoreCase = true) })
    }

    @Test
    fun tooShortWordsAreIgnored() {
        assertEquals(emptyList<String>(), RecentSearches.push(emptyList(), " a "))
    }

    @Test
    fun surviveEncodeDecode() {
        val list = listOf("film uno", "dazn")
        assertEquals(list, RecentSearches.decode(RecentSearches.encode(list)))
    }
}
