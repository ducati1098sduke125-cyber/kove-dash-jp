package com.kovedash.app.ui

import kotlin.math.roundToInt

internal const val DEFAULT_SIZE = 50

internal fun sizeStep(percent: Float) = (percent / 5).roundToInt().coerceIn(2, 20) * 5

internal data class IdlePlacement(val width: Int, val height: Int, val left: Int, val top: Int)

internal fun placeIdle(w: Int, h: Int, aspect: Float, percent: Int, x: Float, y: Float): IdlePlacement {
    val target = minOf(h * percent / 100f, w / aspect)
    val width = (target * aspect).roundToInt().coerceIn(0, w)
    val height = target.roundToInt().coerceIn(0, h)
    return IdlePlacement(width, height, ((w - width) * x).roundToInt(), ((h - height) * y).roundToInt())
}

internal fun compactIdle(w: Int, h: Int, aspect: Float, percent: Int): IdlePlacement {
    val box = w / 6
    val p = placeIdle(box, h, aspect, minOf(percent, 15), 1f, 1f)
    return p.copy(left = w - p.width - w / 40, top = h - p.height - h / 10)
}
