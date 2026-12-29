package com.adil.almanac.model

import almanac.shared.generated.resources.Res
import com.adil.almanac.data.AlmanacJson
import kotlinx.serialization.Serializable

/**
 * One model the app offers. The list is `composeResources/files/models.json`: change only that file to add,
 * replace or remove one. `docs/MODELS.md` explains every line.
 */
@Serializable
data class Offer(
    val id: String,
    val name: String,
    val note: String = "",
    val url: String,
    val bytes: Long,
    val sha256: String,
    /** The memory a phone should have. */
    val memoryGb: Int = 0,
)

@Serializable
private class Catalog(val models: List<Offer>)

suspend fun loadOffers(): List<Offer> = offersIn(Res.readBytes("files/models.json").decodeToString())

/** Fails loudly on a mistake in the file, so a test finds it before a reader does. */
internal fun offersIn(json: String): List<Offer> {
    val offers = AlmanacJson.decodeFromString<Catalog>(json).models
    require(offers.distinctBy { it.id }.size == offers.size) { "Two models have the same id" }
    for (offer in offers) with(offer) {
        require(id.matches(Regex("[a-z0-9][a-z0-9._-]*")) && !id.startsWith(IMPORTED)) { "Bad id: $id" }
        require(name.isNotBlank()) { "$id has no name" }
        require(url.startsWith("https://")) { "$id needs an https link" }
        require(bytes > 0) { "$id has no size" }
        require(sha256.matches(Regex("[0-9a-f]{64}"))) { "$id needs its sha256" }
    }
    return offers
}

/** The most demanding model that this phone still has the memory for. */
internal fun bestOf(offers: List<Offer>, memoryGb: Int): Offer? =
    offers.filter { it.memoryGb <= memoryGb }.maxByOrNull { it.memoryGb }

/** Ids of the reader's own models start with this. */
const val IMPORTED = "own-"
