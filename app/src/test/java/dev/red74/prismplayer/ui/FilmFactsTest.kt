package dev.red74.prismplayer.ui

import dev.red74.prismplayer.data.FilmMeta
import dev.red74.prismplayer.ui.FilmFacts.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The film facts split into big numbers (rating, length, year) and the genre word, from what FilmMeta formats. */
class FilmFactsTest {
    @Test
    fun allFourFactsAreSplitInOrder() {
        val split = FilmFacts.of(FilmMeta.of("7,4", "2019", "6720", null, "Drama, Crime"))
        assertEquals(listOf(Kind.RATING to "7.4", Kind.DURATION to "1h 52m", Kind.YEAR to "2019"), split.numbers)
        assertEquals("Drama", split.genre)
    }

    @Test
    fun shortFilmsAndMissingFactsStillWork() {
        val split = FilmFacts.of(FilmMeta.of(null, null, "2700", null, null))
        assertEquals(listOf(Kind.DURATION to "45m"), split.numbers)
        assertNull(split.genre)
    }

    @Test
    fun nothingGivesNothing() {
        val split = FilmFacts.of(emptyList())
        assertEquals(emptyList<Pair<Kind, String>>(), split.numbers)
        assertNull(split.genre)
    }

    @Test
    fun aNumericGenreIsNotTakenForAYearOrALength() {
        val split = FilmFacts.of(listOf("2019", "Noir 50s"))
        assertEquals(listOf(Kind.YEAR to "2019"), split.numbers)
        assertEquals("Noir 50s", split.genre)
    }
}
