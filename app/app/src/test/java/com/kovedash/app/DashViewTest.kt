package com.kovedash.app

import org.junit.Assert.*
import org.junit.Test

class DashViewTest {
    @Test fun defaultsAndRoundTrip() {
        assertEquals(DashView.TRAIL_3D, DashView.saved(null))
        assertEquals(DashView.TRAIL_3D, DashView.saved("unknown"))
        DashView.entries.forEach { assertEquals(it, DashView.saved(it.name)) }
        val cycle = generateSequence(DashView.TRAIL_3D) { it.next() }.take(6).toSet()
        assertEquals(DashView.entries.toSet(), cycle)
        assertEquals(DashView.NAV_3D, DashView.PHOTO.next())
    }

    @Test fun xyzAndZoom() {
        val root = "https://cyberjapandata.gsi.go.jp/xyz/"
        assertEquals(root + "std/{z}/{x}/{y}.png", GsiTiles.STANDARD.url)
        assertEquals(root + "pale/{z}/{x}/{y}.png", GsiTiles.PALE.url)
        assertEquals(root + "seamlessphoto/{z}/{x}/{y}.jpg", GsiTiles.PHOTO.url)
        assertEquals(13.0, GsiTiles.PHOTO.minCameraZoom, 0.0)
        assertEquals(8.0, GsiTiles.STANDARD.minCameraZoom, 0.0)
    }
}
