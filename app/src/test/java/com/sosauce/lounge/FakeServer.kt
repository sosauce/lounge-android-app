package com.sosauce.lounge

import com.sosauce.lounge.core.network.LoungeApi
import com.sosauce.lounge.core.network.createHttpClient
import com.sosauce.lounge.core.session.Session
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.flowOf

const val SERVER = "https://box.ts.net"

class FakeServer(private val handle: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData) {
    val expiredTokens = mutableListOf<String>()
    private val session = flowOf(Session(SERVER, "token"))
    val client = createHttpClient(MockEngine { handle(it) }, session) { expiredTokens += it }
    val api = LoungeApi(client, session)
}

fun MockRequestHandleScope.json(body: String, status: HttpStatusCode = HttpStatusCode.OK): HttpResponseData =
    respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
