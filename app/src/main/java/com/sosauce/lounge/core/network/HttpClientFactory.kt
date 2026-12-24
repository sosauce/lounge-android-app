package com.sosauce.lounge.core.network

import com.sosauce.lounge.core.session.Session
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpResponseValidator
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.bearerAuth
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.request
import io.ktor.http.HttpHeaders
import io.ktor.http.Url
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

private const val BEARER_PREFIX = "Bearer "

private val apiJson = Json { ignoreUnknownKeys = true }

fun createHttpClient(
    engine: HttpClientEngine,
    session: Flow<Session?>,
    onUnauthorized: suspend (token: String) -> Unit
): HttpClient = HttpClient(engine) {
    install(ContentNegotiation) { json(apiJson) }
    install(HttpTimeout) {
        connectTimeoutMillis = 10_000
        socketTimeoutMillis = 60_000
    }
    installAuthentication(session)
    HttpResponseValidator {
        validateResponse { response ->
            val status = response.status.value
            if (status < 400) return@validateResponse
            if (status == ApiException.UNAUTHORIZED) {
                response.request.headers[HttpHeaders.Authorization]
                    ?.let { onUnauthorized(it.removePrefix(BEARER_PREFIX)) }
            }
            throw ApiException(status, parseErrorMessage(response.bodyAsText()))
        }
    }
}

private fun HttpClientConfig<*>.installAuthentication(session: Flow<Session?>) {
    install(
        createClientPlugin("LoungeAuthentication") {
            onRequest { request, _ ->
                val current = session.first() ?: return@onRequest
                val server = Url(current.baseUrl)
                val isOwnServer = request.url.protocol == server.protocol &&
                        request.url.host == server.host &&
                        request.url.build().port == server.port
                if (isOwnServer) request.bearerAuth(current.token)
            }
        }
    )
}

private fun parseErrorMessage(body: String): String? = try {
    apiJson.decodeFromString<ErrorResponse>(body).error.message
} catch (_: SerializationException) {
    null
}
