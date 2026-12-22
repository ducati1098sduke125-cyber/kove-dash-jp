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
}
