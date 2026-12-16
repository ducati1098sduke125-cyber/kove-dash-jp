package com.kovedash.app.ui

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class IdlePlacementTest {
    @Test fun slider() {
        assertEquals(50, DEFAULT_SIZE)
        assertEquals((10..100 step 5).toList(), (0..110).map { sizeStep(it.toFloat()) }.distinct())
    }

    @Test fun insideScreen() {
        for ((w,h) in listOf(1280 to 640, 321 to 160, 400 to 800))
            for (aspect in listOf(.3f, 1f, 2f, 4f))
                for (size in 10..100 step 5)
                    for (x in listOf(0f,.33f,1f)) for (y in listOf(0f,.67f,1f)) {
                        val p = placeIdle(w,h,aspect,size,x,y)
                        assertTrue(p.left >= 0 && p.left + p.width <= w)
                        assertTrue(p.top >= 0 && p.top + p.height <= h)
                        assertTrue(abs(p.height * aspect - p.width) <= (1 + aspect) / 2 + .001)
                        if (aspect == 1f && w == 1280) assertEquals(h * size / 100, p.height)
                    }
    }
}
