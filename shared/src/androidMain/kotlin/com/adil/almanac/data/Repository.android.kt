package com.adil.almanac.data

import android.content.Context
import androidx.room3.Room
import com.adil.almanac.model.AndroidSummaries
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.Dispatchers

/** What the app keeps on the phone, in one database. Create it once per app. */
class Storage(private val context: Context, baseUrl: String) {
    private val database = Room.databaseBuilder<AlmanacDatabase>(context, DATABASE_NAME).open(Dispatchers.IO)

    private val client = HttpClient(OkHttp)

    val repository = EditionRepository(AlmanacApi(client, baseUrl), database.edition(), ArticleReader(client))

    val summaries by lazy { AndroidSummaries(context, database.summaries(), repository::body) }
}
