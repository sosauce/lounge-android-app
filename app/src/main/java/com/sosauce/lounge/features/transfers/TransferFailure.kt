package com.sosauce.lounge.features.transfers

import androidx.annotation.StringRes
import java.io.IOException

class TransferFailure(@param:StringRes val messageId: Int, cause: Throwable? = null) : Exception(cause)

inline fun <T> failingWith(@StringRes messageId: Int, block: () -> T): T = try {
    block()
} catch (exception: IOException) {
    throw TransferFailure(messageId, exception)
} catch (exception: SecurityException) {
    throw TransferFailure(messageId, exception)
}
