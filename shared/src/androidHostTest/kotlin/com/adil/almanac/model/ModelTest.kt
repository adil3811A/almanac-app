package com.adil.almanac.model

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.io.File
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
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
    fun findsTheArticleInAPage() {
        val text = articleText(
            """<html><script>if (a < b) { "<p>$long</p>" }</script><!-- <p>$long</p> -->
            <header><p>$long</p></header><article><p>Teaser</p></article>
            <main><ARTICLE class="x"><p>First &amp; <b>bold</b>&#8217;s. $long</p><p>Share</p><pre>no</pre>
            <aside><p>Advert. $long</p></aside><p class='y'>Second. $long $long $long $long</p></ARTICLE></main>
            <p>Below. $long</p></html>""",
        )!!
        assertTrue(text.startsWith("First & bold’s."))
        assertTrue("Second." in text)
        for (word in listOf("Advert", "Below", "Share", "Teaser", "if (a")) assertFalse(word in text, word)
    }

    @Test
    fun aNoticeIsNoArticle() {
        assertNull(articleText("<p>Please turn on JavaScript and accept cookies to go on reading this page.</p>"))
        assertNull(articleText(""))
        assertNull(articleText("<p>never closed"))
        assertNull(articleText("a < b <"))
    }

    @Test
    fun tellsAClosedSiteFromNoConnection() = runTest {
        suspend fun read(url: String = "https://a.com/x", answer: suspend () -> Pair<String, HttpStatusCode>) =
            ArticleReader(HttpClient(MockEngine {
                val (body, status) = answer()
                respond(body, status, headersOf(HttpHeaders.ContentType, "text/html; charset=utf-8"))
            })).read(url)
        assertIs<Page.Read>(read { "<p>$long $long $long</p>" to HttpStatusCode.OK })
        assertEquals(Page.Closed, read { "" to HttpStatusCode.Forbidden })
        assertEquals(Page.Closed, read { "<p>Hi</p>" to HttpStatusCode.OK })
        assertEquals(Page.Offline, read { throw IOException() })
        assertEquals(Page.Closed, read("https://about.facebook.com/x") { error("must not be opened") })
        assertEquals(Page.Closed, read("https://ai.meta.com/x") { error("must not be opened") })
        assertTrue(allowed("https://notmeta.com/x"))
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
