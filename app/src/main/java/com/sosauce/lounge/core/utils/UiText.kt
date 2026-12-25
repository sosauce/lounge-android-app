package com.sosauce.lounge.core.utils

import android.content.res.Resources
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import com.sosauce.lounge.R
import com.sosauce.lounge.core.mac.MacException
import com.sosauce.lounge.core.mac.MacUnreachableException
import com.sosauce.lounge.core.network.ApiException
import java.io.IOException
import javax.net.ssl.SSLException
import kotlinx.coroutines.CancellationException

sealed interface UiText {
    data class Plain(val value: String) : UiText
    data class Resource(@param:StringRes val id: Int, val argument: Any? = null) : UiText
    data class Plural(@param:PluralsRes val id: Int, val count: Int) : UiText

    fun resolve(resources: Resources): String = when (this) {
        is Plain -> value
        is Resource -> if (argument == null) resources.getString(id) else resources.getString(id, argument)
        is Plural -> resources.getQuantityString(id, count, count)
    }
}

fun Throwable.toUiText(): UiText = when (this) {
    is ApiException -> when {
        serverMessage != null -> UiText.Plain(serverMessage)
        status == ApiException.UNAUTHORIZED -> UiText.Resource(R.string.error_not_signed_in)
        else -> UiText.Resource(R.string.error_http, status)
    }

    is MacException -> text
    is MacUnreachableException -> UiText.Resource(R.string.mac_unreachable)
    is SSLException -> UiText.Resource(R.string.error_certificate)
    is IOException -> UiText.Resource(R.string.error_network)
    else -> UiText.Resource(R.string.error_unexpected)
}

suspend fun <T> suspendRunCatching(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (exception: CancellationException) {
    throw exception
} catch (exception: Exception) {
    Result.failure(exception)
}
