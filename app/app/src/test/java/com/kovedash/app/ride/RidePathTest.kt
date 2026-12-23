package com.kovedash.app.ride

import com.kovedash.app.net.GpsFix
import org.junit.Assert.*
import org.junit.Test
import javax.xml.parsers.DocumentBuilderFactory

class RidePathTest {
    private fun fix(s: Int, m: Int) = GpsFix(35.0 + m / 111195.0, 139.0, null, 10.0, 4.0, 123.0, s * 1000L)

    @Test fun gpsFilters() {
        val path = RidePath()
        assertNull(path.accept(fix(1,0).copy(speedMps = 0.0)))
        assertNull(path.accept(fix(1,0).copy(accuracyMeters = 100.0)))
        assertTrue(path.accept(fix(1,0))!!.split)
        assertNull(path.accept(fix(2,3)))
        assertNull(path.accept(fix(2,800)))
        assertFalse(path.accept(fix(3,20))!!.split)
        assertNull(path.accept(fix(1,10)))
        assertTrue(path.accept(fix(40,500))!!.split)
        assertEquals(20.0, path.meters, 0.1)
    }
    @Test fun fileAndGpx() {
        val path = RidePath()
        for (i in listOf(1,2,45,46)) path.accept(fix(i, i*10))
        val raw = path.snapshot().joinToString("") { it.encode() } + "123,broken"
        val samples = raw.lineSequence().mapNotNull(Sample::parse).toList()
        assertEquals(path.snapshot(), samples)
        val xml = buildString { writeGpx(samples.asSequence(), this) }
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml.byteInputStream())
        assertEquals(2, doc.getElementsByTagName("trkseg").length)
        assertEquals(4, doc.getElementsByTagName("trkpt").length)
        assertEquals("123.0", doc.getElementsByTagName("ele").item(0).textContent)
        assertEquals("1970-01-01T00:00:01Z", doc.getElementsByTagName("time").item(0).textContent)
    }
    @Test fun boundedDisplay() {
        val path = RidePath()
        repeat(12000) { path.accept(fix(it+1,it*10)) }
        assertTrue(path.snapshot().size <= 4096)
        assertEquals(12000, path.count)
        assertEquals(12000000L,path.snapshot().last().time)
    }
}
