package com.adil.almanac.data

import kotlin.math.abs

/** [name] is also the tag the backend puts on a story. [words] are other things people may type. */
class Interest(val name: String, val words: String)

class InterestGroup(val name: String, val interests: List<Interest>)

val InterestGroups = listOf(
    InterestGroup("Companies", listOf(
        Interest("OpenAI", "chatgpt gpt sora codex dall-e"),
        Interest("Anthropic", "claude"),
        Interest("Google", "gemini deepmind gemma veo"),
        Interest("Meta", "llama facebook"),
        Interest("Microsoft", "copilot azure windows"),
        Interest("Hugging Face", "huggingface transformers"),
        Interest("NVIDIA", "gpu chips cuda"),
        Interest("Mistral", "le chat"),
        Interest("DeepSeek", "deep seek"),
        Interest("xAI", "grok"),
        Interest("Apple", "siri iphone"),
        Interest("Amazon", "alexa aws nova"),
    )),
    InterestGroup("Models", listOf(
        Interest("New models", "launch release"),
        Interest("Open models", "open source weights free"),
        Interest("On your phone", "mobile offline android device"),
        Interest("Voice", "speech audio talk"),
    )),
    InterestGroup("Using AI", listOf(
        Interest("Coding", "code programming developer"),
        Interest("Assistants", "agents chatbot chat"),
        Interest("Office work", "job email documents productivity"),
        Interest("Prices", "cost cheap api"),
    )),
    InterestGroup("Science", listOf(
        Interest("Research", "papers science study"),
        Interest("Benchmarks", "tests scores compare"),
        Interest("Robots", "robotics machine"),
    )),
)

/** The order of the picker, so a list of choices always reads the same way. */
fun inPickerOrder(names: Set<String>): List<String> =
    InterestGroups.flatMap { it.interests }.map { it.name }.filter { it in names }

/** Finds other names ("chatgpt" finds OpenAI) and forgives one wrong letter. */
fun Interest.matches(typed: String): Boolean {
    val query = plain(typed)
    if (query.isEmpty() || plain(name).startsWith(query)) return true
    return plain("$name $words").split(' ').any { word ->
        word.startsWith(query) || (query.length > 3 && nearlyEqual(word, query))
    }
}

private fun plain(text: String) = text.lowercase().filter { it in 'a'..'z' || it in '0'..'9' || it == ' ' }.trim()

/** True when the two differ by at most one letter. */
private fun nearlyEqual(a: String, b: String): Boolean {
    if (abs(a.length - b.length) > 1) return false
    val same = a.commonPrefixWith(b).length
    val x = a.drop(same)
    val y = b.drop(same)
    return x.drop(1) == y.drop(1) || x.drop(1) == y || x == y.drop(1)
}
