package com.adil.almanac.model

/** Less than this isn't an article, but a notice that asks to log in or to accept cookies. */
private const val LEAST = 700
private const val ENOUGH = 1500

/** Never read: what they hold isn't the article. */
private val Skipped = setOf("script", "style", "nav", "footer", "header", "noscript", "svg", "aside", "form", "template")

/** The paragraphs of the article in a web page, or null if there is none to read. */
internal fun articleText(page: String): String? {
    val all = StringBuilder()
    val main = StringBuilder()
    val articles = mutableListOf<StringBuilder>()
    var inArticle = 0
    var inMain = 0
    var at = 0
    while (true) {
        val open = page.indexOf('<', at)
        if (open < 0) break
        if (page.startsWith("<!--", open)) {
            at = page.indexOf("-->", open).let { if (it < 0) page.length else it + 3 }
            continue
        }
        val closing = page.startsWith("</", open)
        val from = if (closing) open + 2 else open + 1
        var to = from
        while (to < page.length && page[to].isLetterOrDigit()) to++
        val name = page.substring(from, to).lowercase()
        val end = page.indexOf('>', to).let { if (it < 0) page.length else it + 1 }
        at = end
        when {
            name == "article" -> if (closing) inArticle = maxOf(0, inArticle - 1) else {
                if (inArticle == 0) articles += StringBuilder()
                inArticle++
            }
            name == "main" -> if (closing) inMain = maxOf(0, inMain - 1) else inMain++
            closing -> Unit
            name in Skipped -> page.indexOf("</$name", end, ignoreCase = true).let { if (it >= 0) at = it }
            name == "p" -> {
                val stop = page.indexOf("</p", end, ignoreCase = true)
                if (stop < 0) continue
                at = stop
                val text = plain(page.substring(end, stop))
                // Short ones are captions, dates and buttons.
                if (text.length <= 60) continue
                all.append(text).append('\n')
                if (inMain > 0) main.append(text).append('\n')
                if (inArticle > 0) articles.last().append(text).append('\n')
            }
        }
    }
    // A page can hold several articles: the longest one is the story, the others are only teasers.
    val best = articles.maxByOrNull { it.length }?.takeIf { it.length > ENOUGH } ?: main.takeIf { it.length > ENOUGH } ?: all
    return best.trim().toString().takeIf { it.length >= LEAST }
}

private val Tag = Regex("<[^>]*>")
private val Space = Regex("\\s+")
private val Entity = Regex("&(#[xX]?[0-9a-fA-F]{1,6}|[a-zA-Z]{2,8});")
private val Named = mapOf(
    "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ", "rsquo" to "’", "lsquo" to "‘",
    "rdquo" to "”", "ldquo" to "“", "mdash" to "—", "ndash" to "–", "hellip" to "…", "eacute" to "é", "pound" to "£",
    "euro" to "€", "middot" to "·", "copy" to "©", "reg" to "®", "trade" to "™", "times" to "×",
)

private fun plain(html: String): String = html
    .replace(Tag, "")
    .replace(Entity) { found ->
        val name = found.groupValues[1]
        val code = when {
            name.startsWith("#x", ignoreCase = true) -> name.drop(2).toIntOrNull(16)
            name.startsWith("#") -> name.drop(1).toIntOrNull()
            else -> null
        }
        when {
            code == null -> Named[name] ?: found.value
            code in 32..0xD7FF || code in 0xE000..0xFFFD -> code.toChar().toString()
            else -> ""
        }
    }
    .replace(Space, " ")
    .trim()

/** At most [length] characters, up to the end of a sentence. */
internal fun shortened(text: String, length: Int): String =
    if (text.length <= length) text else text.take(length).substringBeforeLast(". ") + "."
