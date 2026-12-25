package com.sosauce.lounge.core.mac

class MacConnection(val host: String, val share: String, val username: String, val password: String) {
    fun isSameShareAs(other: MacConnection): Boolean =
        host.equals(other.host, ignoreCase = true) && share.equals(other.share, ignoreCase = true)
}

fun parseMacHost(input: String): String? =
    input.trim().removePrefix("smb://").trimEnd('/')
        .takeIf { host -> host.isNotEmpty() && host.none { it.isWhitespace() || it in "/\\@" } }

fun parseMacShare(input: String): String? =
    input.trim().trim('/').takeIf { share -> share.isNotEmpty() && share.none { it in "/\\" } }
