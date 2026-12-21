package com.kovedash.app.service

import org.junit.Assert.assertEquals
import org.junit.Test

class ProjectionPhaseTest {
    @Test fun devicePacketsCannotEndVideo() {
        var phase = ConnectionPhase.PROJECTING
        repeat(30) { phase = phase.afterDeviceMessage() }
        assertEquals(ConnectionPhase.PROJECTING, phase)
        assertEquals(ConnectionPhase.READY, ConnectionPhase.READY.afterDeviceMessage())
        assertEquals(ConnectionPhase.DEVICE_DIALED, ConnectionPhase.TCP_LISTENING.afterDeviceMessage())
        assertEquals(ConnectionPhase.ERROR, ConnectionPhase.ERROR.afterDeviceMessage())
    }
}
