package com.adil.almanac.model

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.utils.io.readRemaining
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.io.readString

sealed interface Page {
    data class Read(val text: String) : Page

    /** The site doesn't let apps read it, or there is no article in it. */
    data object Closed : Page
    data object Offline : Page
}

/** Opens an article for its summary. The text is never shown or kept. */
class ArticleReader(client: HttpClient) {
    private val client = client.config {
        expectSuccess = false
        install(HttpTimeout) {
            connectTimeoutMillis = 10_000
            requestTimeoutMillis = 20_000
        }
    }

    // Away from the screens: a page can be several megabytes.
    suspend fun read(url: String): Page = withContext(Dispatchers.Default) {
        if (!allowed(url)) return@withContext Page.Closed
        try {
            client.prepareGet(url) {
                // It says who it is. Some sites that turn browsers away then even answer.
                header(HttpHeaders.UserAgent, "Mozilla/5.0 (Linux; Android; Mobile) Almanac/1.0")
                header(HttpHeaders.Accept, "text/html")
            }.execute { response ->
                val html = response.contentType()?.match(ContentType.Text.Html) ?: true
                if (!response.status.isSuccess() || !html) return@execute Page.Closed
                val text = articleText(response.bodyAsChannel().readRemaining(LARGEST).readString())
                if (text == null) Page.Closed else Page.Read(text)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Page.Offline
        }
    }

    private companion object {
        const val LARGEST = 4_000_000L
    }
}

/** Meta doesn't allow its sites to be read by programs. The backend leaves them out too. */
internal fun allowed(url: String): Boolean {
    val site = url.substringAfter("://", "").substringBefore('/').substringBefore(':').lowercase()
    return url.startsWith("https://") && listOf("meta.com", "facebook.com").none { site == it || site.endsWith(".$it") }
}
