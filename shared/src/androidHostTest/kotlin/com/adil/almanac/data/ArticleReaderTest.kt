package com.adil.almanac.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

private const val A = "This is the first real paragraph of the article, with a link in it."
private const val B = "This is the second real paragraph, which says a little more than that."
private const val C = "This is the last real paragraph, and it ends the whole story nicely."

class ArticleReaderTest {
    @Test
    fun keepsTheArticleAndNothingElse() {
        val html = """<html><head><script>var a = "$B";</script></head><body>
            <nav><li>A menu line that is certainly longer than forty letters</li></nav>
            <article class="share-page"><header><p>A header line that is certainly longer than forty letters</p></header>
              <p>This is the first real paragraph of the <a href="/x">article</a>, with a link in it.</p><p>3 min read</p>
              <h2>More detail</h2><p>$B</p><ul><li>A point in a list that is certainly longer than forty letters</li></ul>
              <blockquote><p>$C</p></blockquote>
              <div class="related-stories"><h3>Read next</h3><p>Another story that has nothing to do with this one at all</p></div>
              <h2>Comments (2)</h2><p>Somebody has an opinion about this that is longer than forty letters</p></article>
            <footer><p>A footer line that is certainly longer than forty letters</p></footer></body></html>"""
        assertEquals(
            listOf(A, "\u0023# More detail", B, "• A point in a list that is certainly longer than forty letters", C),
            articleText(html),
        )
    }

    @Test
    fun aPageWithoutAnArticleGivesNothing() {
        assertEquals(emptyList(), articleText("<html><body><p>Please log in</p></body></html>"))
        assertEquals(emptyList(), articleText(""))
    }

    @Test
    fun readsOnlySecureWebPages() = runTest {
        val asked = mutableListOf<String>()
        val reader = ArticleReader(HttpClient(MockEngine { request ->
            asked += request.url.toString()
            respond("%PDF $A", headers = headersOf(HttpHeaders.ContentType, "application/pdf"))
        }))
        assertEquals(emptyList(), reader.read("http://news.test/1"))
        assertEquals(emptyList(), reader.read("https://news.test/a.pdf"))
        assertEquals(listOf("https://news.test/a.pdf"), asked)
    }

    @Test
    fun sitesThatDoNotWantAppsAreNotOpened() {
        assertFalse(allowed("https://about.facebook.com/x"))
        assertFalse(allowed("https://ai.meta.com/x"))
        assertTrue(allowed("https://notmeta.com/x"))
    }

    @Test
    fun theOpeningIsNotShownTwice() {
        assertEquals(listOf(B), listOf(A, B).without(A))
        assertEquals(listOf("And more.", B), listOf("$A And more.", B).without(A))
        assertEquals(listOf(A, B), listOf(A, B).without("This is the first real…"))
        assertEquals(listOf(A, B), listOf(A, B).without("Something else"))
        assertEquals(listOf(A), listOf(A).without(""))
    }
}
