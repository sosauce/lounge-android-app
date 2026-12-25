package com.sosauce.lounge.core.mac

import com.hierynomus.mserref.NtStatus
import com.hierynomus.mssmb2.SMB2MessageCommandCode
import com.hierynomus.mssmb2.SMBApiException
import com.hierynomus.smbj.common.SMBRuntimeException
import com.sosauce.lounge.R
import com.sosauce.lounge.core.utils.UiText
import java.io.IOException
import java.util.concurrent.TimeoutException

class MacException(val text: UiText) : Exception()

class MacUnreachableException : IOException()

inline fun <T> translatingMacErrors(block: () -> T): T = try {
    block()
} catch (exception: SMBRuntimeException) {
    throw exception.toMacError()
} catch (exception: IOException) {
    throw exception.toMacError()
}

fun Exception.toMacError(): Exception {
    val causes = generateSequence<Throwable>(this) { it.cause }
    val rejection = causes.firstNotNullOfOrNull { it as? SMBApiException }
    return when {
        causes.any { it is InterruptedException } -> InterruptedException()
        rejection != null -> rejection.toMacError()
        causes.any { it is IOException || it is TimeoutException } -> MacUnreachableException()
        else -> macException(R.string.mac_sign_in_failed)
    }
}

private fun SMBApiException.toMacError(): Exception = when (status) {
    NtStatus.STATUS_USER_SESSION_DELETED,
    NtStatus.STATUS_NETWORK_NAME_DELETED,
    NtStatus.STATUS_NETWORK_SESSION_EXPIRED -> MacUnreachableException()

    NtStatus.STATUS_BAD_NETWORK_NAME -> macException(R.string.mac_share_not_found)
    NtStatus.STATUS_OBJECT_NAME_COLLISION -> macException(R.string.mac_name_taken)
    NtStatus.STATUS_OBJECT_NAME_INVALID -> macException(R.string.mac_invalid_name)
    NtStatus.STATUS_SHARING_VIOLATION -> macException(R.string.mac_file_in_use)
    NtStatus.STATUS_DIRECTORY_NOT_EMPTY -> macException(R.string.mac_folder_not_empty)
    NtStatus.STATUS_DISK_FULL -> macException(R.string.mac_disk_full)

    else -> when (failedCommand) {
        SMB2MessageCommandCode.SMB2_SESSION_SETUP -> macException(R.string.mac_sign_in_failed)
        else -> when (status) {
            NtStatus.STATUS_ACCESS_DENIED -> macException(R.string.mac_access_denied)
            NtStatus.STATUS_OBJECT_NAME_NOT_FOUND,
            NtStatus.STATUS_OBJECT_PATH_NOT_FOUND -> macException(R.string.mac_item_not_found)

            else -> MacException(UiText.Resource(R.string.mac_error, status.name))
        }
    }
}

private fun macException(messageId: Int) = MacException(UiText.Resource(messageId))
