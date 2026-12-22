package com.kovedash.app.net

import org.junit.Assert.*
import org.junit.Test

class DashRouteTest {
    @Test fun onlyUnvalidatedVehicleWifi() {
        for (mask in 0..15) {
            assertEquals(mask == 7, needsMobileFallback(mask and 1 != 0, mask and 2 != 0,
                mask and 4 != 0, mask and 8 != 0))
        }
    }

    @Test fun ignoreOtherWifi() {
        assertNull(vehicleSsid("home", "CQKY_"))
        assertNull(vehicleSsid(null, "CQKY_"))
        assertNull(vehicleSsid("home", ""))
        assertEquals("CQKY_test", vehicleSsid("CQKY_test", "CQKY_"))
    }

    @Test fun differentWifiCannotMatchByGateway() {
        assertFalse(onVehicleWifi("Home", "CQKY_", null, false, true))
        assertFalse(onVehicleWifi("CQKY_other", "CQKY_", "CQKY_bike", false, true))
        assertTrue(onVehicleWifi("CQKY_bike", "CQKY_", "CQKY_bike", false, false))
    }

    @Test fun concurrentWifiAndHiddenNames() {
        assertTrue(onVehicleWifi("Home", "CQKY_", "CQKY_bike", true, false))
        assertFalse(onVehicleWifi(null, "CQKY_", null, false, false))
        assertTrue(onVehicleWifi(null, "CQKY_", null, false, true))
    }
}
