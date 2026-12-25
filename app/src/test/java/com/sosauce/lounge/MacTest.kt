package com.sosauce.lounge

import com.hierynomus.mserref.NtStatus
import com.hierynomus.mssmb2.SMB2MessageCommandCode
import com.hierynomus.mssmb2.SMBApiException
import com.hierynomus.smbj.common.SMBRuntimeException
import com.sosauce.lounge.core.datastore.Sorting
import com.sosauce.lounge.core.mac.MacClient
import com.sosauce.lounge.core.mac.MacException
import com.sosauce.lounge.core.mac.MacUnreachableException
import com.sosauce.lounge.core.mac.macFileName
import com.sosauce.lounge.core.mac.parseMacHost
import com.sosauce.lounge.core.mac.parseMacShare
import com.sosauce.lounge.core.mac.toMacError
import com.sosauce.lounge.core.network.Item
import com.sosauce.lounge.core.network.ItemType
import com.sosauce.lounge.core.network.SortField
import com.sosauce.lounge.core.utils.UiText
import com.sosauce.lounge.features.mac.comparator
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ConnectException
import java.util.concurrent.TimeoutException
import kotlin.time.Instant

class MacTest {

    private fun rejection(status: NtStatus, command: SMB2MessageCommandCode): Exception =
        SMBApiException(status.value, command, "Authentication failed for 'sosauce'", null).toMacError()

    private fun messageOf(error: Exception) = ((error as MacException).text as UiText.Resource).id

    private fun item(name: String, size: Long, type: ItemType = ItemType.File) = Item(
        id = name,
        name = name,
        type = type,
        size = size,
        createdAt = Instant.fromEpochMilliseconds(0),
        updatedAt = Instant.fromEpochMilliseconds(size)
    )

    @Test
    fun `accepts tailscale names and addresses only`() {
        assertEquals("100.101.102.103", parseMacHost(" 100.101.102.103 "))
        assertEquals("mac.tail1.ts.net", parseMacHost("smb://mac.tail1.ts.net/"))
        listOf("", "smb://", "mac/Documents", "me@mac", "my mac").forEach { assertNull(it, parseMacHost(it)) }
        assertEquals("sosauce’s Public Folder", parseMacShare("/sosauce’s Public Folder "))
        listOf("", "Docs/Work", "Docs\\Work").forEach { assertNull(it, parseMacShare(it)) }
    }

    @Test
    fun `explains an unreachable mac`() {
        assertTrue(ConnectException().toMacError() is MacUnreachableException)
        assertTrue(SMBRuntimeException(TimeoutException()).toMacError() is MacUnreachableException)
        val expired = rejection(NtStatus.STATUS_USER_SESSION_DELETED, SMB2MessageCommandCode.SMB2_READ)
        assertTrue(expired is MacUnreachableException)
        assertTrue(SMBRuntimeException(InterruptedException()).toMacError() is InterruptedException)
    }

    @Test
    fun `explains rejections without repeating the username`() {
        val signIn = rejection(NtStatus.STATUS_ACCESS_DENIED, SMB2MessageCommandCode.SMB2_SESSION_SETUP)
        assertEquals(R.string.mac_sign_in_failed, messageOf(signIn))
        assertNull(signIn.message)
        assertNull(signIn.cause)
        val access = rejection(NtStatus.STATUS_ACCESS_DENIED, SMB2MessageCommandCode.SMB2_CREATE)
        assertEquals(R.string.mac_access_denied, messageOf(access))
    }

    @Test
    fun `refuses names that would escape the folder`() {
        listOf("..", "a\\b", "../a", "a:b").forEach { name ->
            val error = assertThrows(name, MacException::class.java) {
                runTest { MacClient(flowOf(null)).rename("Docs\\a", name) }
            }
            assertEquals(R.string.mac_invalid_name, messageOf(error))
        }
        assertEquals("12_30_.txt", macFileName("12:30?.txt"))
    }

    @Test
    fun `keeps folders first in both directions`() {
        val items = listOf(item("b", 1), item("A", 2), item("z", 0, ItemType.Folder))
        fun names(sorting: Sorting) = items.sortedWith(sorting.comparator()).map { it.name }
        assertEquals(listOf("z", "A", "b"), names(Sorting(SortField.Name)))
        assertEquals(listOf("z", "b", "A"), names(Sorting(SortField.Name, isDescending = true)))
        assertEquals(listOf("z", "A", "b"), names(Sorting(SortField.Size, isDescending = true)))
    }
}
