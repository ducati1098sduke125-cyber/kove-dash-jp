package com.kovedash.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class CompatSequenceTest {
    private val seq = CompatSequence()

    @Test fun singleAndConfirm() {
        assertEquals(CompatResult.PLUS, seq.press(0, 0))
        assertEquals(CompatResult.MINUS, seq.press(2, 200))
        assertEquals(CompatResult.ASK, seq.press(1, 500))
        assertEquals(CompatResult.IGNORE, seq.press(1, 900))
        assertEquals(CompatResult.RESET, seq.press(0, 1100))
        assertEquals(CompatResult.PLUS, seq.press(0, 1500))
    }

    @Test fun cancellationAndTimeout() {
        seq.press(1, 0)
        assertEquals(CompatResult.CANCEL, seq.press(2, 800))
        seq.press(1, 1500)
        assertEquals(CompatResult.CANCEL, seq.press(0, 1600))
        seq.press(1, 2000)
        assertEquals(CompatResult.PLUS, seq.press(0, 5001))
        seq.press(1, 6000)
        seq.clear()
        assertEquals(CompatResult.PLUS, seq.press(0, 7000))
    }
}
