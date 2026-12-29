package com.adil.almanac.model

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.takeWhile

/** What the model is asked. Tested on 24 real articles, see PLAN.md. A change here needs that test again. */
internal const val SYSTEM = "You summarise one news article for a busy reader who is not an engineer."

/** How much of the article the model reads. */
private const val READ = 3000

/** They only list the work of others. With their name the model takes them for the maker. */
private val Lists = setOf("Hugging Face Papers", "arxiv.org")

internal fun question(article: Article, text: String): String {
    val publisher = if (article.source.isBlank() || article.source in Lists) "" else "Published by: ${article.source}\n\n"
    return publisher + "Article:\n" + shortened(text, READ) + "\n\nTitle: " + article.title + "\n\n" +
        "Write the main news of this article in exactly 2 short sentences, for someone who has not read it. " +
        "The first says what happened and who did it. The second gives the most important detail. " +
        "Use only facts stated in the article. If you are not sure of a detail, leave it out. " +
        "If the publisher writes \"we\", that means the publisher: use its name. " +
        "Do not present an example, or the writer speaking to the reader, as news. " +
        "If a claim is the company's or the author's own, say so. No lists."
}

private val Number = Regex("\\d+(?:[.,]\\d+)*")

private fun numbersIn(text: String) = Number.findAll(text).map { it.value.replace(",", "") }.toSet()

/** The numbers in [summary] that [source] doesn't have. The model has made them up. */
internal fun inventedNumbers(summary: String, source: String): Set<String> = numbersIn(summary) - numbersIn(source)

private val SentenceEnd = Regex("(?:[\\p{Ll}\\d%)”\"’]|\\p{Lu}{2})[.!?][\"”’)]*(?=\\s)")
private val LastEnd = Regex("[.!?][\"”’)]*$")

/** The finished sentences at the start of [text], which may still grow. "AI." ends one, the dots in "U.S." don't. */
internal fun finished(text: String): String =
    SentenceEnd.findAll(text).lastOrNull()?.let { text.substring(0, it.range.last + 1) }.orEmpty().trim()

/**
 * Asks the model, and gives out only whole sentences without invented numbers. If the first sentence is
 * already wrong it asks once more. Returns the summary, or null if there is none to trust.
 *
 * @param ask everything written so far, again and again as it grows. Gets the number of the try, from 0.
 */
internal suspend fun write(
    article: Article, text: String, ask: (Int) -> Flow<String>, show: (String) -> Unit,
): String? {
    val known = article.title + "\n" + text
    fun honest(summary: String) = inventedNumbers(summary, known).isEmpty()
    repeat(2) { attempt ->
        var shown = ""
        var whole = ""
        var wrong = false
        ask(attempt).takeWhile { so ->
            whole = so
            val done = finished(so)
            if (done.length > shown.length) {
                wrong = !honest(done)
                if (!wrong) {
                    shown = done
                    show(done)
                }
            }
            !wrong
        }.collect()
        // The model may have been cut off in the middle of its last sentence.
        if (!wrong) {
            val end = whole.trim()
            val all = if (LastEnd.containsMatchIn(end)) end else finished(end)
            if (all.length > shown.length && honest(all)) shown = all
        }
        if (shown.isNotEmpty()) {
            show(shown)
            return shown
        }
    }
    return null
}
