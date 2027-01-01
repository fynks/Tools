package com.fynks.tools.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlSafetyTest {

    @Test
    fun `blocks private addresses and allows public ones`() {
        for (url in listOf(
            "http://127.0.0.1/admin",
            "http://169.254.169.254/latest/meta-data/",
            "http://100.64.0.1/",
            "http://[::ffff:10.0.0.1]/",
            "http://localhost:8080/",
            "file:///etc/passwd",
            "not a url"
        )) {
            assertFalse(url, UrlSafety.isSafeHttpUrl(url))
        }
        assertTrue(UrlSafety.isSafeHttpUrl("https://93.184.216.34/"))
        assertTrue(UrlSafety.isSafeHttpUrl("http://[::ffff:8.8.8.8]/"))
    }
}
