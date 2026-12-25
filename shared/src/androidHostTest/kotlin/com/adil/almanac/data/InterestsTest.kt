package com.adil.almanac.data

import com.adil.almanac.ui.nearestStep
import kotlin.test.Test
import kotlin.test.assertEquals

class InterestsTest {
    private fun find(typed: String) =
        InterestGroups.flatMap { it.interests }.filter { it.matches(typed) }.map { it.name }

    @Test
    fun findsOtherNames() {
        assertEquals(listOf("OpenAI"), find("chatgpt"))
        assertEquals(listOf("Anthropic"), find("Claude"))
        assertEquals(listOf("Hugging Face"), find("hugging f"))
    }

    @Test
    fun forgivesOneWrongLetter() {
        assertEquals(listOf("Anthropic"), find("cluade".replace("ua", "a")))
        assertEquals(listOf("Google"), find("gogle"))
        assertEquals(listOf("Google"), find("gemimi"))
        assertEquals(emptyList(), find("zzzz"))
    }

    @Test
    fun emptySearchShowsEverything() = assertEquals(23, find("  ").size)

    @Test
    fun stepsStayInRange() {
        assertEquals(5, nearestStep(-3f))
        assertEquals(20, nearestStep(21.4f))
        assertEquals(50, nearestStep(70f))
    }
}
