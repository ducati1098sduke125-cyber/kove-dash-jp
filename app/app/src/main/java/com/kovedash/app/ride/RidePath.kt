package com.kovedash.app.ride

import com.kovedash.app.nav.haversineMeters
import com.kovedash.app.net.GpsFix
import java.time.Instant

internal data class Sample(val time: Long, val lat: Double, val lon: Double, val alt: Double?, val split: Boolean) {
    fun encode() = "$time,$lat,$lon,${alt ?: ""},${if (split) 1 else 0}\n"
    fun distance(p: Sample) = haversineMeters(lat, lon, p.lat, p.lon)

    companion object {
        fun parse(line: String): Sample? {
            val v = line.split(',')
            if (v.size != 5 || v[4] !in listOf("0", "1")) return null
            val t = v[0].toLongOrNull() ?: return null
            val lat = v[1].toDoubleOrNull() ?: return null
            val lon = v[2].toDoubleOrNull() ?: return null
            if (t <= 0 || lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
            return Sample(t, lat, lon, v[3].toDoubleOrNull()?.takeIf { it.isFinite() }, v[4] == "1")
        }
    }
}

internal class RidePath {
    private var last: Sample? = null
    private val points = ArrayList<Sample>()
    var meters = 0.0
        private set
    var count = 0
        private set

    fun accept(fix: GpsFix): Sample? {
        if (fix.lat !in -90.0..90.0 || fix.lon !in -180.0..180.0 || fix.tsMillis <= 0 ||
            (fix.accuracyMeters ?: return null) !in 0.0..25.0 ||
            (fix.speedMps != null && fix.speedMps !in 0.8..70.0)) return null
        val p = Sample(fix.tsMillis, fix.lat, fix.lon, fix.altitudeMeters?.takeIf { it.isFinite() }, false)
        val prev = last
        if (prev != null) {
            val dt = (p.time - prev.time) / 1000.0
            if (dt <= 0.0) return null
            val d = p.distance(prev)
            if (d < (if (fix.speedMps == null) maxOf(12.0, fix.accuracyMeters) else 6.0)) return null
            if (dt <= 30 && d / dt > 70) return null
        }
        return p.copy(split = prev == null || p.time - prev.time > 30000).also(::add)
    }

    fun add(p: Sample) {
        if (!p.split) last?.let { meters += p.distance(it) }
        last = p
        count++
        points.add(p)
        // Keep full resolution on disk. Thin only the display geometry, preserving breaks.
        if (points.size > 4096) {
            val old = points.toList()
            points.clear()
            points.add(old.first())
            for (i in 2..old.lastIndex step 2) {
                val item = old[i]
                points.add(if (old[i - 1].split) item.copy(split = true) else item)
            }
        }
    }
    fun snapshot() = points.toList()
}

internal fun writeGpx(samples: Sequence<Sample>, out: Appendable) {
    out.appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
    out.appendLine("""<gpx version="1.1" creator="KoveDash JP" xmlns="http://www.topografix.com/GPX/1/1"><trk><name>KoveDash</name>""")
    var started = false
    for (p in samples) {
        if (p.split && started) out.appendLine("</trkseg>")
        if (!started || p.split) out.appendLine("<trkseg>")
        started = true
        out.append("""<trkpt lat="${p.lat}" lon="${p.lon}">""")
        p.alt?.let { out.append("<ele>$it</ele>") }
        out.appendLine("<time>${Instant.ofEpochMilli(p.time)}</time></trkpt>")
    }
    if (started) out.appendLine("</trkseg>")
    out.appendLine("</trk></gpx>")
}
