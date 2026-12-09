package com.zhuang.ngapro.core.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PassportCookieParserTest {

    @Test
    fun parsesNumericUidAndIgnoresGuestMarker() {
        val parsed = PassportCookieParser.parse(
            "ngaPassportUid=guest0abc; guestJs=123456",
            "ngaPassportUid=65743915; ngaPassportCid=X9aB8cD7eF6gH5"
        )
        assertTrue(parsed.isValid)
        assertEquals("65743915", parsed.uid)
        assertEquals("X9aB8cD7eF6gH5", parsed.cid)
    }

    @Test
    fun rejectsGuestOnlyOrDeletedCookies() {
        val guestOnly = PassportCookieParser.parse("ngaPassportUid=guest0123; ngaPassportCid=deleted")
        assertFalse(guestOnly.isValid)

        val zeroUid = PassportCookieParser.parse("ngaPassportUid=0; ngaPassportCid=abc12345")
        assertFalse(zeroUid.isValid)
    }
}
