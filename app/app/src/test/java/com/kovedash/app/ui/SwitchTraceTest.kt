package com.kovedash.app.ui

import org.junit.Assert.*
import org.junit.Test

class SwitchTraceTest {
    @Test fun timingAndPrivacy() {
        var ms = 0L
        val trace = SwitchTrace { ms }
        trace.log("inactive")
        trace.begin()
        ms = 20100
        trace.packet("BLE", """{"msg_id":25,"control_info":4,"password":"private","lat":36.21}""".toByteArray())
        ms = 26000
        trace.log("PROJECTION ended")
        ms = 30000
        trace.log("late")
        val result = trace.report()
        assertTrue("20100\t4\tBLE" in result && "control_info=4" in result)
        assertTrue("26000\t5\tPROJECTION ended" in result)
        assertFalse(listOf("inactive","late","private","password","36.21").any { it in result })
    }
    @Test fun bounded() {
        val trace = SwitchTrace { 10L }
        trace.begin()
        repeat(1600) { trace.log("probe") }
        assertTrue("dropped=101" in trace.report())
        trace.finish()
        assertNull(trace.elapsed())
    }
}
