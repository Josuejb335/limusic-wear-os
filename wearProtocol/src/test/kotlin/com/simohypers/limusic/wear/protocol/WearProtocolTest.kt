package com.simohypers.limusic.wear.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WearProtocolTest {
    @Test
    fun roundTripSerializationPreservesFields() {
        val original =
            WearAuthPayload(
                cookie = "SAPISID=abc123; __Secure-1PAPISID=xyz789",
                pageId = "123456",
                authUser = "0",
                dataSyncId = "sync-1",
                visitorData = "visitor-1",
                email = "user@example.com",
                name = "Test User",
                avatarUrl = "https://example.com/a.jpg",
                updatedAtMs = 1_700_000_000_000L,
            )

        val encoded = WearProtocol.encode(original)
        val decoded = WearProtocol.decode(encoded)

        assertEquals(original, decoded)
        assertTrue(decoded!!.isSignedIn)
    }

    @Test
    fun decodeInvalidJsonReturnsNull() {
        assertNull(WearProtocol.decode("{not-valid-json"))
    }

    @Test
    fun blankOrCookieWithoutSapisidIsNotSignedIn() {
        assertFalse(WearAuthPayload(cookie = "").isSignedIn)
        assertFalse(WearAuthPayload(cookie = "PREF=f1=50000000").isSignedIn)
        assertTrue(WearAuthPayload(cookie = "__Secure-3PAPISID=token").isSignedIn)
    }
}
