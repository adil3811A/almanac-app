package com.adil.almanac

import com.adil.almanac.ui.pieces
import kotlin.test.Test
import kotlin.test.assertEquals

class PiecesTest {
    @Test
    fun splitsAtSpacesAndHyphens() = assertEquals(
        listOf(0 to "Self-", 5 to "Evolving", 14 to "AI:", 19 to "a/", 21 to "b"),
        pieces("Self-Evolving AI:  a/b"),
    )

    @Test
    fun losesNoLetters() {
        val title = "Why \u201cR1\u201d \u2014 v2.0-beta -- isn\u2019t open"
        assertEquals(title.filterNot { it.isWhitespace() }, pieces(title).joinToString("") { it.second })
    }
}
