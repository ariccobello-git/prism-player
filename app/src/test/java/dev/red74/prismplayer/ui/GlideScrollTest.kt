package dev.red74.prismplayer.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lists scroll like the stock ones, but for the card plus the room of its lift and ring, and quickly. */
@OptIn(ExperimentalFoundationApi::class)
class GlideScrollTest {
    /** Brings the item just into view, like a plain list would. */
    private val justInView = object : BringIntoViewSpec {
        override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = when {
            offset < 0f -> offset
            offset + size > containerSize -> offset + size - containerSize
            else -> 0f
        }
    }

    @Test
    fun aCardTouchingTheEdgeIsBroughtInWithRoomAroundIt() {
        val glide = GlideScroll(justInView, marginPx = 20f)
        // a card 100 px high that ends exactly at the bottom: the stock list would not move, this one moves 20 px
        assertEquals(20f, glide.calculateScrollDistance(offset = 400f, size = 100f, containerSize = 500f), 0.001f)
        // one that starts exactly at the top moves 20 px back
        assertEquals(-20f, glide.calculateScrollDistance(offset = 0f, size = 100f, containerSize = 500f), 0.001f)
        // one well inside does not move
        assertEquals(0f, glide.calculateScrollDistance(offset = 200f, size = 100f, containerSize = 500f), 0.001f)
    }

    @Test
    fun theListScrollIsQuickerThanTheShowcaseRows() {
        val list = PrismSprings.ListScroll as androidx.compose.animation.core.TweenSpec<Float>
        val rows = PrismSprings.Scroll as androidx.compose.animation.core.TweenSpec<Float>
        assertTrue(list.durationMillis < rows.durationMillis)
        assertTrue(list.durationMillis in 120..220)
    }
}
