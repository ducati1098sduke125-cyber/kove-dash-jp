package com.kovedash.app.ui

import java.nio.ByteBuffer

/** Standard clips contain a white 640px square between black pillars.
 * Sample its interior at the YUV420 chroma resolution. */
internal class IdleMatte {
    companion object { const val SIZE = 316 }
    val pixels = IntArray(SIZE * SIZE)
    private val queue = IntArray(pixels.size)
    private var end = 0

    fun render(y: ByteBuffer, u: ByteBuffer, v: ByteBuffer,
               ys: Int, us: Int, vs: Int, up: Int, vp: Int) {
        var i = 0
        for (row in 2 until 318) {
            val yi = y.position() + row * 2 * ys
            val ui = u.position() + row * us
            val vi = v.position() + row * vs
            for (x in 162 until 478) {
                val offset = yi + 2 * x
                val luma = ((y.get(offset).toInt() and 255) + (y.get(offset+1).toInt() and 255) +
                    (y.get(offset+ys).toInt() and 255) + (y.get(offset+ys+1).toInt() and 255)) / 4
                val a = (u.get(ui+x*up).toInt() and 255) - 128
                val b = (v.get(vi+x*vp).toInt() and 255) - 128
                val c = 298 * (luma - 16) + 128
                val r = ((c + 409*b) shr 8).coerceIn(0,255)
                val g = ((c - 100*a - 208*b) shr 8).coerceIn(0,255)
                val blue = ((c + 516*a) shr 8).coerceIn(0,255)
                pixels[i++] = -0x1000000 or (r shl 16) or (g shl 8) or blue
            }
        }
        clearExterior()
    }

    private fun visit(i: Int) {
        val p = pixels[i]
        val min = minOf((p shr 16) and 255, (p shr 8) and 255, p and 255)
        if (min < 225) return
        pixels[i] = 0
        queue[end++] = i
    }

    fun clearExterior() {
        end = 0
        for (i in 0 until SIZE) {
            visit(i)
            visit(pixels.size - 1 - i)
            visit(i * SIZE)
            visit(i * SIZE + SIZE - 1)
        }
        var start = 0
        while (start < end) {
            val i = queue[start++]
            if (i >= SIZE) visit(i - SIZE)
            if (i < pixels.size - SIZE) visit(i + SIZE)
            if (i % SIZE != 0) visit(i - 1)
            if (i % SIZE != SIZE - 1) visit(i + 1)
        }
    }
}
