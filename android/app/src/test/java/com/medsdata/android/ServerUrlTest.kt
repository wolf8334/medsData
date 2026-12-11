package com.medsdata.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ServerUrlTest {
    @Test fun acceptsLocalHttpForProductionConfiguration() {
        assertEquals("http", serverUrl("http://192.168.4.201:8088/").protocol)
    }

    @Test fun keepsHttpsAvailable() {
        assertEquals("https", serverUrl("https://example.com/").protocol)
    }

    @Test fun rejectsUnrelatedSchemes() {
        assertThrows(IllegalArgumentException::class.java) { serverUrl("file:///data/local/meds") }
    }
}
