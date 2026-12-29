package com.adil.almanac.data

import com.fleeksoft.ksoup.Ksoup
import com.fleeksoft.ksoup.nodes.Document
import com.fleeksoft.ksoup.nodes.Element
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.accept
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.charset
import io.ktor.http.contentType
import io.ktor.http.userAgent
import io.ktor.utils.io.readRemaining
import io.ktor.utils.io.core.readText
import io.ktor.utils.io.charsets.Charsets

/** Starts a paragraph that is a heading inside the article. */
const val HEADING = "## "

private const val MAX_BYTES = 5_000_000L
private const val MAX_PARAGRAPHS = 400

/** Shorter lines are menus, dates and buttons. The backend counts the same way (article_text in text.py). */
private const val SHORTEST = 40

private const val NOISE = "script, style, noscript, svg, nav, header, footer, aside, form, button, figure, template, iframe, " +
    "[hidden], [aria-hidden=true], [role=navigation], [role=dialog]"

private val Extras = Regex(
    "(^|[\\s_-])(related|recirc|newsletter|subscribe|signup|comments?|share|sharing|social|promo|cookies?|consent|sponsor(ed)?|" +
        "advert(isement)?|breadcrumbs?|read-?more|most-?read)($|[\\s_-])",
    RegexOption.IGNORE_CASE,
)

/** What follows one of these headings is no longer the article. */
private val TheEnd = Regex(
    "(community|comments?( \\(\\d+\\))?|author|about the authors?|feedback|citation|related( .*)?|read (next|more)|more (from|on) .*|" +
        "you (may|might) also like.*|recommended.*|most (read|popular).*)",
    RegexOption.IGNORE_CASE,
)

/**
 * Reads one article straight from its publisher, for the reader and for the AI on the phone. Only the text is kept.
 *
 * It says who it is, and takes no for an answer: a page that is blocked or behind a paywall is not read.
 */
class ArticleReader(client: HttpClient) {
    private val client = client.config {
        expectSuccess = false
        install(HttpTimeout) {
            connectTimeoutMillis = 10_000
            requestTimeoutMillis = 20_000
        }
    }

    /** The paragraphs, or an empty list if the site doesn't let apps read it. Throws if it can't be reached now. */
    suspend fun read(url: String): List<String> {
        if (!allowed(url)) return emptyList()
        return client.prepareGet(url) {
            userAgent("Mozilla/5.0 (Linux; Android; Mobile) Almanac/1.0")
            accept(ContentType.Text.Html)
        }.execute { response ->
            check(response.status.value < 500 && response.status != HttpStatusCode.TooManyRequests) { "Article: ${response.status}" }
            if (response.status != HttpStatusCode.OK) return@execute emptyList()
            if (response.contentType()?.match(ContentType.Text.Html) != true) return@execute emptyList()
            val charset = response.contentType()?.charset() ?: Charsets.UTF_8
            articleText(response.bodyAsChannel().readRemaining(MAX_BYTES).readText(charset))
        }
    }
}

/** Meta doesn't allow its sites to be read by programs. The backend leaves them out too. */
internal fun allowed(url: String): Boolean {
    val site = url.substringAfter("://", "").substringBefore('/').substringBefore(':').lowercase()
    return url.startsWith("https://") && listOf("meta.com", "facebook.com").none { site == it || site.endsWith(".$it") }
}

internal fun articleText(html: String): List<String> {
    val page: Document = Ksoup.parse(html)
    page.select(NOISE).forEach { it.remove() }
    var best = emptyList<String>()
    for (selector in listOf("article", "main", "body")) {
        for (root in page.select(selector)) {
            val found = paragraphs(root)
            if (found.size() > best.size()) best = found
        }
        if (best.size() > 500) break
    }
    return best.take(MAX_PARAGRAPHS)
}

private fun List<String>.size(): Int = sumOf { if (it.startsWith(HEADING)) 0 else it.length }

private fun paragraphs(root: Element): List<String> {
    val whole = root.text().length
    // "Related stories" and the like. A name such as "share" on the article itself must not empty the page.
    root.select("[class], [id]")
        .filter { it !== root && (Extras.containsMatchIn(it.className()) || Extras.containsMatchIn(it.id())) }
        .forEach { if (it.text().length * 4 < whole) it.remove() }

    val lines = LinkedHashSet<String>()
    for (node in root.select("p, h2, h3, li, blockquote, pre")) {
        // The paragraphs inside are found on their own.
        if (node.tagName() in listOf("li", "blockquote") && node.select("p, li").any { it !== node }) continue
        if (node.tagName() == "p" && node.parents().any { it.tagName() == "pre" }) continue
        val text = node.text().trim()
        when {
            node.tagName().startsWith("h") -> if (text.isNotEmpty()) lines += HEADING + text
            text.length > SHORTEST -> lines += if (node.tagName() == "li") "• $text" else text
        }
    }
    // A heading with nothing under it belonged to something that was left out.
    val end = lines.indexOfFirst { it.startsWith(HEADING) && TheEnd.matches(it.removePrefix(HEADING)) }
    // Near the top it is a chapter of the article, not its end.
    val all = if (end > 2) lines.take(end) else lines.toList()
    return all.filterIndexed { i, line -> !line.startsWith(HEADING) || all.getOrNull(i + 1)?.startsWith(HEADING) == false }
}

/** The article without the opening words that are already shown above it. */
fun List<String>.without(opening: String): List<String> {
    val first = firstOrNull() ?: return this
    val shown = opening.trim().removeSuffix("…").trim()
    if (shown.isEmpty() || !first.startsWith(shown)) return this
    // Cut in the middle of a sentence: the paragraph is better whole.
    val rest = first.removePrefix(shown).trim()
    return if (rest.isEmpty()) drop(1) else if (opening.trim().endsWith("…")) this else listOf(rest) + drop(1)
}
