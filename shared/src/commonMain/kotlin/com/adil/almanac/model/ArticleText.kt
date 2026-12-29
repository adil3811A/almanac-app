package com.adil.almanac.model

import com.adil.almanac.data.HEADING

/** Less than this isn't an article, but a notice that asks to log in or to accept cookies. */
private const val LEAST = 700

/** What the model reads: whole paragraphs only, as in its test. Null if there is too little to summarise. */
internal fun plainText(paragraphs: List<String>): String? = paragraphs
    // Short ones are captions, dates and buttons. Headings and points in a list say little on their own.
    .filter { it.length > 60 && !it.startsWith(HEADING) && !it.startsWith("• ") }
    .joinToString("\n")
    .takeIf { it.length >= LEAST }

/** At most [length] characters, up to the end of a sentence. */
internal fun shortened(text: String, length: Int): String =
    if (text.length <= length) text else text.take(length).substringBeforeLast(". ") + "."
