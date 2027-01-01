package com.adil.almanac.audio

import com.adil.almanac.ui.OPENING
import com.adil.almanac.ui.TITLE
import com.adil.almanac.ui.spotOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReadingTest {
    @Test
    fun aShortStoryIsItsHeadlineAndText() {
        assertEquals(listOf("A title", "The text."), inShort("A title", "The text.").map { it.words })
        assertEquals(listOf("A title"), inShort("A title", "").map { it.words })
    }

    @Test
    fun aWholeStoryIsReadInOrder() {
        assertEquals(
            listOf("A title", "Chapter one", "First words here.", "A point"),
            inFull("A title", "First words", listOf("## Chapter one", "First words here.", "• A point")).map { it.words },
        )
        assertEquals(listOf("A title", "First words"), inFull("A title", "First words", emptyList()).map { it.words })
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
    fun aLongSentenceStaysWholeAndThenBreaksAtAComma() {
        val whole = "word ".repeat(40).trim() + "."
        assertEquals(listOf(whole, "The end."), cut("$whole The end."))
        assertEquals(listOf(whole), cut(whole))
        val half = "word ".repeat(40).trim()
        assertEquals(listOf("$half,", half), cut("$half, $half"))
    }

    @Test
    fun theSilenceAroundThePieceGoes() {
        val rate = 1000
        val sound = FloatArray(2000).apply { fill(0.2f, 500, 1200) }
        assertEquals(450..1499, spokenPart(sound, rate))
        assertEquals(0..99, spokenPart(FloatArray(100), rate))
        val file = java.io.File.createTempFile("voice", ".wav")
        assertEquals(1050, writeSound(sound, rate, file))
        assertEquals(44 + 1050 * 2L, file.length())
        file.delete()
    }

    @Test
    fun codeLinksAndOtherAlphabetsAreLeftOut() {
        assertFalse(sayable("整理日期 范围 桌面端 静态分析"))
        assertFalse(sayable("if (a[i] != 0) { b += &c[3]; } // 12 == 13"))
        assertTrue(sayable("Prices rose 40% in 2026, to $1,200 a month."))
        assertEquals(listOf("A title", "See  for more."), inShort("A title", "See https://a.com/b?c=1 for more.").map { it.words })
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

    @Test
    fun eachPieceKnowsItsParagraph() {
        val long = "This sentence has exactly fifty letters, or nearly so. ".repeat(10).trim()
        // The paragraph of code is skipped, and the ones after it keep their place.
        val pieces = inFull("A title", "", listOf("First words.", "{ [ 1 ] } = ;", long))
        assertEquals(listOf(0, 1, 3, 3, 3, 3, 3), pieces.map { it.place })
        assertEquals(listOf(0f, 0f, 0f), pieces.take(3).map { it.share })
        assertTrue(pieces.last().share in 0.7f..0.9f)
    }

    @Test
    fun theLineFindsTheWordsOnThePage() {
        assertEquals(TITLE, spotOf(0, body = 5, shown = 5))
        // The opening stands apart from the article.
        assertEquals(listOf(0, 1, 4), listOf(1, 2, 5).map { spotOf(it, body = 5, shown = 5) })
        // The opening is the article's first paragraph, so the page leaves that one out.
        assertEquals(listOf(OPENING, 0, 3), listOf(1, 2, 5).map { spotOf(it, body = 5, shown = 4) })
        // There is no article: only the opening is read.
        assertEquals(OPENING, spotOf(1, body = 0, shown = 0))
    }
}
