package com.kovedash.app.ui

import org.junit.Assert.*
import org.junit.Test

class MapTrackTest {
    @Test fun preferPlayingThenPaused() {
        val playing = MapTrack("曲", "歌手", true)
        val paused = MapTrack("前の曲", "", false)
        assertEquals(playing, chooseTrack(listOf(paused, playing)))
        assertEquals(paused, chooseTrack(listOf(paused)))
        assertNull(chooseTrack(listOf(MapTrack(" ", "", true))))
        assertNull(chooseTrack(emptyList()))
    }

    @Test fun onlyMapWithoutWarningsOrMenus() {
        for (mask in 0..63) {
            fun flag(i: Int) = mask and (1 shl i) != 0
            assertEquals(mask == 7, showMapTrack(flag(0), flag(1), flag(2), flag(3), flag(4), flag(5)))
        }
    }
}
