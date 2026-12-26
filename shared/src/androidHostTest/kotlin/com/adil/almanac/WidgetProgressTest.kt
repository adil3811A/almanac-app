package com.adil.almanac

import com.adil.almanac.widget.Today
import kotlin.test.Test
import kotlin.test.assertEquals

class WidgetProgressTest {
    private fun lines(read: List<Boolean>) = Today("2026-12-25", emptyList(), read).lines

    private fun gold(read: Int, total: Int) = lines(List(total) { it < read }).also { assertEquals(10, it.size) }.count { it }

    @Test
    fun oneLinePerStory() {
        assertEquals(listOf(false, true, false, false), lines(listOf(false, true, false, false)))
        assertEquals(10, lines(List(10) { false }).size)
        assertEquals(emptyList(), lines(emptyList()))
    }

    @Test
    fun manyStoriesShareTenLines() {
        assertEquals(3, gold(15, 50)) // As in the design.
        assertEquals(0, gold(0, 15))
        assertEquals(1, gold(1, 50))
        assertEquals(9, gold(49, 50))
        assertEquals(10, gold(20, 20))
    }
}
