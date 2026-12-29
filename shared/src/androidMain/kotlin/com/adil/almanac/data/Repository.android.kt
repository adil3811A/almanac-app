package com.adil.almanac.data

import android.content.Context
import androidx.room3.Room
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.Dispatchers

fun createRepository(context: Context, baseUrl: String): EditionRepository {
    val database = Room.databaseBuilder<AlmanacDatabase>(context, DATABASE_NAME).open(Dispatchers.IO)
    val client = HttpClient(OkHttp)
    return EditionRepository(AlmanacApi(client, baseUrl), database.edition(), ArticleReader(client))
}
