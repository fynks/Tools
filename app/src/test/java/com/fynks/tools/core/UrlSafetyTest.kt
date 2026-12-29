package com.fynks.tools.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlSafetyTest {

    @Test
    fun `private and loopback literals are unsafe`() {
        assertFalse(UrlSafety.isSafeHttpUrl("http://127.0.0.1/admin"))
        assertFalse(UrlSafety.isSafeHttpUrl("http://10.0.0.5/"))
        assertFalse(UrlSafety.isSafeHttpUrl("https://192.168.1.1/router"))
        assertFalse(UrlSafety.isSafeHttpUrl("http://172.16.0.9/"))
        assertFalse(UrlSafety.isSafeHttpUrl("http://169.254.169.254/latest/meta-data/"))
        assertFalse(UrlSafety.isSafeHttpUrl("http://[::1]/"))
        assertFalse(UrlSafety.isSafeHttpUrl("http://[fe80::1]/"))
        assertFalse(UrlSafety.isSafeHttpUrl("http://[fd00::1]/"))
    }

    @Test
    fun `localhost and mdns names are unsafe`() {
        assertTrue(UrlSafety.isPrivateHost("localhost"))
        assertTrue(UrlSafety.isPrivateHost("printer.local"))
        assertFalse(UrlSafety.isSafeHttpUrl("http://localhost:8080/"))
    }

    @Test
    fun `public literals are safe`() {
        assertTrue(UrlSafety.isSafeHttpUrl("https://93.184.216.34/"))
        assertTrue(UrlSafety.isSafeHttpUrl("https://8.8.8.8/path"))
        assertTrue(UrlSafety.isSafeHttpUrl("https://[2606:4700:4700::1111]/"))
    }

    @Test
    fun `non-http and malformed urls are unsafe`() {
        assertFalse(UrlSafety.isSafeHttpUrl("file:///etc/passwd"))
        assertFalse(UrlSafety.isSafeHttpUrl("ftp://93.184.216.34/"))
        assertFalse(UrlSafety.isSafeHttpUrl("not a url"))
        assertFalse(UrlSafety.isSafeHttpUrl("https://"))
    }
}
