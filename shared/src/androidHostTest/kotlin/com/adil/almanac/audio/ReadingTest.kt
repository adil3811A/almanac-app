package com.adil.almanac.audio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReadingTest {
    @Test
    fun aShortStoryIsItsHeadlineAndText() {
        assertEquals(listOf("A title", "The text."), inShort("A title", "The text."))
        assertEquals(listOf("A title"), inShort("A title", ""))
    }

    @Test
    fun aWholeStoryIsReadInOrder() {
        assertEquals(
            listOf("A title", "Chapter one", "First words here.", "A point"),
            inFull("A title", "First words", listOf("## Chapter one", "First words here.", "• A point")),
        )
        assertEquals(listOf("A title", "First words"), inFull("A title", "First words", emptyList()))
    }

    @Test
    fun longParagraphsAreCutAfterASentence() {
        val sentence = "This sentence has exactly fifty letters, or nearly so. "
        val parts = cut(sentence.repeat(20).trim())
        assertTrue(parts.all { it.length <= 300 && it.endsWith(".") })
        assertEquals(sentence.repeat(20).trim(), parts.joinToString(" "))
        // Without any end or space it still comes to an end.
        assertEquals(700, cut("a".repeat(700)).sumOf { it.length })
        assertEquals("word ".repeat(200).trim(), cut("word ".repeat(200).trim()).joinToString(" "))
    }

    @Test
    fun codeLinksAndOtherAlphabetsAreLeftOut() {
        assertFalse(sayable("整理日期 范围 桌面端 静态分析"))
        assertFalse(sayable("if (a[i] != 0) { b += &c[3]; } // 12 == 13"))
        assertTrue(sayable("Prices rose 40% in 2026, to $1,200 a month."))
        assertEquals(listOf("A title", "See  for more."), inShort("A title", "See https://a.com/b?c=1 for more."))
    }

    @Test
    fun picksTheBestAmericanVoiceThenABritishOne() {
        val india = Spoke("en-IN-language", "IN", 500)
        val britain = Spoke("en-gb-x-gba-local", "GB", 400)
        val small = Spoke("en-us-x-a-local", "US", 300)
        assertEquals("en-us-x-b-local", bestVoice(listOf(india, britain, small, Spoke("en-us-x-b-local", "US", 400), Spoke("en-US-language", "US", 400))))
        assertEquals("en-gb-x-gba-local", bestVoice(listOf(india, britain)))
        assertNull(bestVoice(listOf(india)))
    }
}
