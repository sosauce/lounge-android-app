package com.sosauce.lounge

import com.sosauce.lounge.core.session.parseServerUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServerUrlTest {

    @Test
    fun `normalizes https addresses`() {
        assertEquals("https://box.tail1.ts.net", parseServerUrl("box.tail1.ts.net"))
        assertEquals("https://box.tail1.ts.net", parseServerUrl("  HTTPS://Box.tail1.ts.net/  "))
        assertEquals("https://box.ts.net:8443/lounge", parseServerUrl("https://box.ts.net:8443/lounge/"))
    }

    @Test
    fun `rejects anything else`() {
        listOf("", "http://box.ts.net", "ftp://box.ts.net", "https://user@box.ts.net", "https://box?x=1", "not a url")
            .forEach { assertNull(it, parseServerUrl(it)) }
    }
}
