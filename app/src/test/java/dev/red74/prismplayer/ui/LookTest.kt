package dev.red74.prismplayer.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LookTest {
    @After
    fun back() = Appearance.setLook(Look.PRISM)

    @Test
    fun prismKeepsTheOriginalDesignUntouched() {
        Appearance.setLook(Look.PRISM)
        assertEquals(0, Appearance.paletteIndex)
        assertEquals(28.dp, 28.dp.forLook())
        assertEquals(1.05f, 1.05f.forLook(), 0.0001f)
        assertEquals(Appearance.palettes[0].bg0, PrismColors.Bg0)
    }

    @Test
    fun everyOtherLookBringsItsOwnOriginalColours() {
        for (look in Look.entries.filter { it != Look.PRISM }) {
            assertNotNull(look.name, look.original)
            Appearance.setLook(look)
            assertEquals(Appearance.ORIGINAL, Appearance.paletteIndex)
            assertEquals(look.original, Appearance.palette)
        }
    }

    @Test
    fun netflixUsesTheOfficialRed() {
        assertEquals(Color(0xFFE50914), Look.NETFLIX.original!!.accent)
        assertEquals(Color(0xFFB20710), Look.NETFLIX.original!!.accentAlt)
    }

    @Test
    fun skyUsesTheOfficialBlue() {
        assertEquals(Color(0xFF000FF5), Look.SKY.original!!.accentAlt)
    }

    @Test
    fun theUsersColoursStillWorkInEveryLook() {
        for (look in Look.entries) {
            Appearance.setLook(look)
            Appearance.setPalette(7)
            assertEquals(Appearance.palettes[7], Appearance.palette)
        }
    }

    @Test
    fun originalIsRefusedWhereALookHasNoColoursOfItsOwn() {
        Appearance.setLook(Look.PRISM)
        Appearance.setPalette(Appearance.ORIGINAL)
        assertEquals(0, Appearance.paletteIndex)
        assertNull(Look.PRISM.original)
    }

    @Test
    fun focusNeverGrowsPastWhatTheScrollMarginKeeps() {
        for (look in Look.entries) {
            Appearance.setLook(look)
            for (base in listOf(1.02f, 1.05f, 1.12f)) {
                assertTrue("${look.name} $base", base.forLook() <= maxOf(base, MAX_FOCUS_SCALE) + 0.0001f)
            }
        }
    }

    @Test
    fun flatLooksAreSharperAndAppleIsRounder() {
        Appearance.setLook(Look.NETFLIX)
        val netflix = 28.dp.forLook()
        Appearance.setLook(Look.APPLE)
        assertTrue(netflix < 28.dp && 28.dp.forLook() > 28.dp)
    }
}
