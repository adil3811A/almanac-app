package com.adil.almanac.model

import java.io.File
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest

private val long = "This sentence is long enough to count as a real paragraph of the story, not as a button. ".repeat(4)

class ModelTest {
    private val article = Article(1, "Courts have 50M cases", "bbc.com", "https://bbc.com/x")

    /** Runs on the real file, so a mistake while editing it is found here. */
    @Test
    fun theModelListIsCorrect() {
        val offers = offersIn(File("src/commonMain/composeResources/files/models.json").readText())
        assertTrue(offers.isNotEmpty())
    }

    @Test
    fun mistakesInTheListAreFound() {
        fun list(id: String = "a", url: String = "https://x.y/z", sum: String = "0".repeat(64)) =
            """{"id":"$id","name":"A","url":"$url","bytes":1,"sha256":"$sum"}"""
        fun offers(vararg one: String) = offersIn("""{"models":[${one.joinToString(",")}]}""")
        assertEquals(1, offers(list()).size)
        assertFailsWith<IllegalArgumentException> { offers(list(), list()) }
        assertFailsWith<IllegalArgumentException> { offers(list(id = "own-1")) }
        assertFailsWith<IllegalArgumentException> { offers(list(id = "../a")) }
        assertFailsWith<IllegalArgumentException> { offers(list(url = "http://x.y/z")) }
        assertFailsWith<IllegalArgumentException> { offers(list(sum = "12")) }
    }

    @Test
    fun theBestModelFitsTheMemory() {
        fun offer(id: String, gb: Int) = Offer(id, id, "", "", 1, "", gb)
        val offers = listOf(offer("small", 4), offer("big", 8))
        assertEquals("big", bestOf(offers, 8)?.id)
        assertEquals("small", bestOf(offers, 6)?.id)
        assertNull(bestOf(offers, 3))
    }

    @Test
    fun theModelReadsWholeParagraphsOnly() {
        assertEquals("$long\n$long$long", plainText(listOf("## A heading that is long enough to be taken for a real paragraph", long, "Share", "• $long", long + long)))
        assertNull(plainText(listOf("Please turn on JavaScript and accept cookies to go on reading this page.")))
        assertNull(plainText(emptyList()))
    }

    @Test
    fun inventedNumbersAreFound() {
        val source = "It cost $1,200 in 2026, or 11.2 months of work."
        assertEquals(emptySet(), inventedNumbers("In 2026 it cost 1200.", source))
        assertEquals(setOf("11"), inventedNumbers("It took 11 months.", source))
    }

    @Test
    fun onlyWholeSentencesCount() {
        assertEquals("", finished("One is"))
        assertEquals("", finished("One is done."))
        assertEquals("One is done.", finished("One is done. Two"))
        assertEquals("It grew 3.5 times to 40%.", finished("It grew 3.5 times to 40%. Then"))
    }

    @Test
    fun showsSentencesAsTheyAreFinished() = runTest {
        val shown = mutableListOf<String>()
        val summary = write(article, "text", { flowOf("There are", "There are 50 of them. And", "There are 50 of them. And more.") }, shown::add)
        assertEquals("There are 50 of them. And more.", summary)
        assertEquals(listOf("There are 50 of them.", "There are 50 of them. And more."), shown.distinct())
    }

    @Test
    fun aWrongNumberIsNeverShown() = runTest {
        val shown = mutableListOf<String>()
        val tries = mutableListOf<Int>()
        assertNull(write(article, "text", { tries += it; flowOf("There are 70 of them. So", "There are 70 of them. So it is.") }, shown::add))
        assertEquals(listOf(0, 1), tries)
        assertEquals(emptyList(), shown)
        // The good first sentence stays, the wrong second one goes.
        assertEquals("There are 50.", write(article, "text", { flowOf("There are 50. Or 71.") }, shown::add))
        // The second try may be right.
        assertEquals("Now 50.", write(article, "text", { flowOf(if (it == 0) "Now 60." else "Now 50.") }, shown::add))
    }

    @Test
    fun aSentenceMayEndInCapitals() = runTest {
        assertEquals("It is by OpenAI.", finished("It is by OpenAI. Then"))
        assertEquals("", finished("The U.S. army"))
        val text = "It was founded by OpenAI. It is used in the U.S."
        assertEquals(text, write(article, "text", { flowOf("It was", text) }, {}))
    }

    @Test
    fun aHalfSentenceIsLeftOut() = runTest {
        assertEquals("One is done.", write(article, "text", { flowOf("One is done. The second was cut") }, {}))
        assertNull(write(article, "text", { flowOf("Cut off in the") }, {}))
        assertFailsWith<IOException> { write(article, "text", { flow { throw IOException() } }, {}) }
    }

    @Test
    fun aListIsNotNamedAsTheMaker() {
        assertTrue("Published by: bbc.com" in question(article, "text"))
        assertFalse("Published by" in question(article.copy(source = "Hugging Face Papers"), "text"))
    }
}
