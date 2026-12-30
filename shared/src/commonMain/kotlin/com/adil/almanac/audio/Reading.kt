package com.adil.almanac.audio

import com.adil.almanac.data.HEADING

/** The voice makes one piece at a time. Short ones, so the first sound comes quickly. */
private const val LONGEST = 300

private val Link = Regex("(https?://|www\\.)\\S+")

/** A story in short: its headline, then a few sentences. */
fun inShort(title: String, text: String): List<String> = pieces(listOf(title, text))

/** A story in full. Without the article, its [opening] has to do. */
fun inFull(title: String, opening: String, article: List<String>): List<String> =
    pieces(listOf(title) + article.map { it.removePrefix(HEADING).removePrefix("• ") }.ifEmpty { listOf(opening) })

private fun pieces(paragraphs: List<String>): List<String> =
    paragraphs.map { it.replace(Link, "").trim() }.filter(::sayable).flatMap(::cut)

/** An English voice can't read other alphabets, and nobody wants to hear code. */
internal fun sayable(text: String): Boolean {
    // Numbers are fine: a sentence about prices is full of them.
    val signs = text.count { !it.isWhitespace() && !it.isDigit() }
    val letters = text.count { it in 'a'..'z' || it in 'A'..'Z' || it in '\u00C0'..'\u024F' }
    return letters > 0 && letters >= signs * 0.6
}

/** Cuts after a sentence if possible, or else between two words. */
internal fun cut(text: String): List<String> {
    val parts = mutableListOf<String>()
    var rest = text
    while (rest.length > LONGEST) {
        val start = rest.take(LONGEST)
        val sentence = maxOf(start.lastIndexOf(". "), start.lastIndexOf("? "), start.lastIndexOf("! "))
        val end = if (sentence > 0) sentence + 1 else start.lastIndexOf(' ').takeIf { it > 0 } ?: LONGEST
        parts += rest.take(end).trim()
        rest = rest.drop(end).trim()
    }
    if (rest.isNotEmpty()) parts += rest
    return parts
}
