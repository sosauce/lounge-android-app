package com.sosauce.lounge

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sosauce.lounge.core.session.TokenCipher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TokenCipherTest {
    private val cipher = TokenCipher()

    @Test
    fun decryptsWhatItEncrypted() {
        val encrypted = cipher.encrypt("secret-token")
        assertFalse("secret-token" in encrypted)
        assertEquals("secret-token", cipher.decrypt(encrypted))
    }

    @Test
    fun neverReusesAnIv() {
        assertNotEquals(cipher.encrypt("secret-token"), cipher.encrypt("secret-token"))
    }

    @Test
    fun rejectsUnreadableValues() {
        assertNull(cipher.decrypt("not base64!"))
        assertNull(cipher.decrypt("AAAA"))
    }
}
