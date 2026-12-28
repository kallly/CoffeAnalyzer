package io.github.kallly.coffeeanalyzer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerAddressTest {
    private fun url(t: String, port: String = "8420", https: Boolean = false) = ServerAddress.parse(t, port, https)?.url

    @Test fun `adresses acceptees`() {
        assertEquals("http://192.168.1.20:8420", url(" 192.168.1.20 "))
        assertEquals("https://cafe.example.org:443", url("https://cafe.example.org/", ""))
        assertEquals("https://cafe.example.org:8443", url("cafe.example.org:8443", https = true))
        assertEquals("http://[fd00::1]:9000", url("[fd00::1]:9000"))
        assertEquals("http://nas:8420", url("nas", ""))
    }

    @Test fun `adresses refusees`() {
        listOf("", "ftp://x", "a b", "x@y", "-a", "http://").forEach { assertNull(it, url(it)) }
        assertNull(url("nas", "0")); assertNull(url("nas", "70000")); assertNull(url("nas", "abc"))
    }

    @Test fun `reseau local ou Internet`() {
        listOf("192.168.1.2", "10.0.0.1", "172.20.1.1", "100.100.1.1", "nas", "nas.local", "fd00::1").forEach { assertTrue(it, ServerAddress(it, 1, false).local) }
        listOf("8.8.8.8", "172.40.1.1", "cafe.example.org", "2001:db8::1").forEach { assertFalse(it, ServerAddress(it, 1, false).local) }
    }
}
