package com.adil.almanac

import com.adil.almanac.audio.Heard
import com.adil.almanac.ui.clock
import kotlin.test.Test
import kotlin.test.assertEquals

class HeardTest {
    private val story = Heard(at = 30_000, length = 94_000)

    @Test
    fun jumpsStayInsideTheStory() {
        assertEquals(20_000, story.jumpedTo(20_000).at)
        assertEquals(0, story.jumpedTo(-5_000).at)
        assertEquals(93_500, story.jumpedTo(120_000).at)
    }

    @Test
    fun nothingMovesBeforeTheLengthIsKnown() {
        assertEquals(Heard(), Heard().jumpedTo(10_000))
        assertEquals(0f, Heard().share)
    }

    @Test
    fun timesReadLikeAClock() {
        assertEquals(listOf("0:00", "0:09", "1:07", "12:00"), listOf(0L, 9_999L, 67_000L, 720_000L).map(::clock))
    }
}
