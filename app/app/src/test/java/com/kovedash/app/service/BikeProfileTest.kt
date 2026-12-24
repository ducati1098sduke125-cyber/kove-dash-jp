package com.kovedash.app.service
import org.junit.Assert.*
import org.junit.Test
class BikeProfileTest {
    @Test fun defaultsKeep450() {
        assertEquals(BikeProfile.RALLY_450, BikeProfile.saved(null))
        assertEquals(BikeProfile.RALLY_450, BikeProfile.saved("unknown"))
        assertEquals("dash_mac", BikeProfile.RALLY_450.credentialKey("dash_mac"))
        assertEquals(1280, BikeProfile.RALLY_450.width)
        assertEquals(640, BikeProfile.RALLY_450.height)
    }
    @Test fun isolate800() {
        val p = BikeProfile.RALLY_800
        assertEquals("800x_dash_mac", p.credentialKey("dash_mac"))
        assertFalse(p.permitsAutoConnect())
        assertEquals("CQKY_ABC", p.scanName("CQKY_", "CQKY_ABC"))
        assertEquals("", p.scanName("CQKY_", null))
        assertEquals(1024, p.width)
        assertEquals(600, p.height)
    }
    @Test fun echoOnlyExactHeartbeatFor800() {
        assertFalse(BikeProfile.RALLY_450.echoControlHeartbeat(2, 1, 0))
        assertTrue(BikeProfile.RALLY_800.echoControlHeartbeat(2, 1, 0))
        assertFalse(BikeProfile.RALLY_800.echoControlHeartbeat(2, 1, 1))
        assertFalse(BikeProfile.RALLY_800.echoControlHeartbeat(2, 2, 0))
    }
}
