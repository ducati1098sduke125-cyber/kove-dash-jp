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

// The vehicle overlays its clock and instrument bars after video encoding.
// Match NavMap and RallyScreen in 640 x 320 design units, including in preview.
internal fun visibleIdle(w: Int, h: Int, aspect: Float, percent: Int, x: Float, y: Float,
                         compact: Boolean): IdlePlacement {
    val side = (w * 20f / 640).roundToInt()
    val top = (h * 44f / 320).roundToInt()
    val bottom = (h * 60f / 320).roundToInt()
    val width = w - 2 * side
    val height = h - top - bottom
    val p = if (compact) {
        // Lower right, away from SPEED and CAP. Fit wide custom WebPs as well.
        placeIdle(width / 6, height, aspect, minOf(percent, 20), 1f, 1f)
    } else {
        placeIdle(width, height, aspect, percent, x, y)
    }
    return p.copy(left = if (compact) w - side - p.width else side + p.left, top = top + p.top)
}
