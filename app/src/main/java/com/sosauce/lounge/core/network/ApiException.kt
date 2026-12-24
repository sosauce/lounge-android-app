package com.sosauce.lounge.core.network

class ApiException(
    val status: Int,
    val serverMessage: String? = null
) : Exception(serverMessage ?: "HTTP $status") {

    val isTransient: Boolean
        get() = status == UNAUTHORIZED ||
                status == REQUEST_TIMEOUT ||
                status == TOO_MANY_REQUESTS ||
                (status >= SERVER_ERROR && status != INSUFFICIENT_STORAGE)

    companion object {
        const val UNAUTHORIZED = 401
        const val NOT_FOUND = 404
        const val REQUEST_TIMEOUT = 408
        const val CONFLICT = 409
        const val TOO_MANY_REQUESTS = 429
        const val SERVER_ERROR = 500
        const val INSUFFICIENT_STORAGE = 507
    }
}
