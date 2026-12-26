package com.adil.almanac.data

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode

class FetchedEdition(val edition: EditionDto, val etag: String?)

class AlmanacApi(client: HttpClient, private val baseUrl: String) {
    private val client = client.config {
        expectSuccess = false
        install(HttpTimeout) {
            connectTimeoutMillis = 10_000
            requestTimeoutMillis = 20_000
        }
    }

    /** The backend may give only a path, such as /audio/12.mp3. */
    fun address(url: String) = if (url.startsWith("/")) baseUrl + url else url

    /** Null means nothing changed since [etag]. */
    suspend fun today(etag: String?): FetchedEdition? {
        val response = client.get("$baseUrl/v1/edition/today") {
            if (etag != null) header(HttpHeaders.IfNoneMatch, etag)
        }
        if (response.status == HttpStatusCode.NotModified) return null
        check(response.status == HttpStatusCode.OK) { "Edition: ${response.status}" }
        return FetchedEdition(
            AlmanacJson.decodeFromString(response.bodyAsText()),
            response.headers[HttpHeaders.ETag],
        )
    }

    suspend fun story(id: Long): StoryDto {
        val response = client.get("$baseUrl/v1/stories/$id")
        check(response.status == HttpStatusCode.OK) { "Story $id: ${response.status}" }
        return AlmanacJson.decodeFromString(response.bodyAsText())
    }
}
