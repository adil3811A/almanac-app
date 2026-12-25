package com.adil.almanac

import com.adil.almanac.ui.lineAt
import com.adil.almanac.ui.positionAt
import kotlin.test.Test
import kotlin.test.assertEquals

class ScrubberTest {
    /** A topic showing the 1st, 5th, 8th and 10th of ten stories. */
    private val lines = listOf(0, 4, 7, 9)

    @Test
    fun aFingerBetweenLinesIsBetweenStories() {
        assertEquals(0f, positionAt(0f, lines))
        assertEquals(0.5f, positionAt(2f, lines))
        assertEquals(2f, positionAt(7f, lines))
        assertEquals(3f, positionAt(9f, lines))
    }

    @Test
    fun aFingerOutsideTheLinesStaysAtTheEnds() {
        assertEquals(0f, positionAt(-3f, lines))
        assertEquals(3f, positionAt(40f, lines))
        assertEquals(0f, positionAt(5f, emptyList()))
        assertEquals(0f, positionAt(5f, listOf(2)))
    }

    @Test
    fun theMarkIsUnderTheFinger() {
        for (line in listOf(0f, 1f, 4f, 5.5f, 8f, 9f)) assertEquals(line, lineAt(positionAt(line, lines), lines), 0.001f)
        assertEquals(9f, lineAt(99f, lines))
        assertEquals(0f, lineAt(3f, emptyList()))
    }
}
