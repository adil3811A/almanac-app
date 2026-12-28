package com.adil.almanac.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What the backend sends. Only the fields the app can't work without are required. */
@Serializable
data class EditionDto(val date: String, val stories: List<StoryDto> = emptyList())

@Serializable
data class StoryDto(
    val id: Long,
    val title: String,
    val rank: Int = 0,
    /** The publisher's own words. Empty if the page couldn't be read. */
    val text: String = "",
    /** What the backend called it before 29 December 2026. */
    val summary: String = "",
    val source: String = "",
    val url: String = "",
    @SerialName("published_at") val publishedAt: String = "",
    val topic: String = "",
    @SerialName("audio_url") val audioUrl: String? = null,
    /** An https address on the publisher's site. Many stories have none. */
    @SerialName("image_url") val imageUrl: String? = null,
    /** Companies and topics, spelled as in [InterestGroups]. */
    val tags: List<String> = emptyList(),
)

/** Unknown fields are ignored and nulls fall back to defaults, so a backend change can't crash the app. */
val AlmanacJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
}

/** What the screens use. */
data class Edition(val date: String, val stories: List<Story>)

data class Story(
    val id: Long,
    val rank: Int,
    val title: String,
    /** The publisher's own short text, or empty. */
    val text: String,
    val source: String,
    val url: String,
    val publishedAt: String,
    val topic: String,
    val audioUrl: String?,
    val read: Boolean,
    val tags: List<String> = emptyList(),
    val imageUrl: String? = null,
)
