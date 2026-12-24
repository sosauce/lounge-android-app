package com.sosauce.lounge.core.session

import androidx.compose.runtime.staticCompositionLocalOf
import io.ktor.http.encodeURLPathPart
import java.net.URI
import java.net.URISyntaxException

const val API_PATH = "/api/v1"

class Session(val baseUrl: String, val token: String) {
    fun contentUrl(itemId: String): String = itemUrl(itemId, "content")
    fun thumbnailUrl(itemId: String): String = itemUrl(itemId, "thumbnail")

    private fun itemUrl(itemId: String, resource: String): String =
        "$baseUrl$API_PATH/items/${itemId.encodeURLPathPart()}/$resource"
}

val LocalSession = staticCompositionLocalOf<Session> { error("No session") }

fun parseServerUrl(input: String): String? {
    val trimmed = input.trim().trimEnd('/')
    val withScheme = if ("://" in trimmed) trimmed else "https://$trimmed"
    val uri = try {
        URI(withScheme)
    } catch (_: URISyntaxException) {
        return null
    }
    val isValid = uri.scheme.equals("https", ignoreCase = true) &&
            uri.host != null &&
            uri.userInfo == null &&
            uri.query == null &&
            uri.fragment == null
    if (!isValid) return null
    val port = if (uri.port == -1) "" else ":${uri.port}"
    return "https://${uri.host.lowercase()}$port${uri.path}"
}
