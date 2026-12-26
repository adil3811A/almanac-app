package com.adil.almanac

import com.adil.almanac.widget.Today
import kotlin.test.Test
import kotlin.test.assertEquals

class WidgetProgressTest {
    private fun gold(read: Int, total: Int) = Today("2026-12-25", emptyList(), read, total).goldLines

    @Test
    fun linesTurnGoldWithTheStoriesRead() {
        assertEquals(3, gold(15, 50)) // As in the design.
        assertEquals(0, gold(0, 3))
        assertEquals(3, gold(1, 3))
        assertEquals(1, gold(1, 50))
        assertEquals(9, gold(49, 50))
        assertEquals(10, gold(3, 3))
        assertEquals(0, gold(0, 0))
    }
}
