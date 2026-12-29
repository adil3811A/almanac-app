package com.adil.almanac.data

import androidx.room3.Room
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask

val documents: String
    get() = NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true).first() as String

fun createRepository(baseUrl: String): EditionRepository {
    val database = Room.databaseBuilder<AlmanacDatabase>("$documents/$DATABASE_NAME").open(Dispatchers.IO)
    val client = HttpClient(Darwin)
    return EditionRepository(AlmanacApi(client, baseUrl), database.edition(), ArticleReader(client))
}
