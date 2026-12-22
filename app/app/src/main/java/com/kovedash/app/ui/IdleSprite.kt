package com.kovedash.app.ui

import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.util.Log
import com.kovedash.app.AppHost
import android.widget.ImageView
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.viewinterop.AndroidView
import androidx.vectordrawable.graphics.drawable.Animatable2Compat
import com.github.penfeizhou.animation.webp.WebPDrawable
import kotlinx.coroutines.*
import java.io.File
import kotlin.random.Random

/** Ordinary view in the Presentation. Drawable invalidations repaint the same
 * window as the instruments, without a video surface or another AVC decoder. */
@Composable
internal fun IdleSprite(name: String, percent: Int, preview: Boolean, compact: Boolean = false, done: () -> Unit) {
    val ctx = LocalContext.current
    val finish by rememberUpdatedState(done)
    val x = remember { if (preview) .5f else Random.nextFloat() }
    val y = remember { if (preview) .5f else Random.nextFloat() }
    var sprite by remember { mutableStateOf<WebPDrawable?>(null) }
    LaunchedEffect(name) {
        val drawable = IdleVideos.defaults[name]?.let { WebPDrawable.fromResource(ctx, it) }
            ?: WebPDrawable.fromFile(File(IdleVideos.dir(ctx), name).path)
        try {
            val valid = withContext(Dispatchers.IO) {
                drawable.intrinsicWidth > 0 && drawable.intrinsicHeight > 0
            }
            if (!valid) { finish(); return@LaunchedEffect }
            sprite = drawable
            awaitCancellation()
        } finally {
            drawable.clearAnimationCallbacks()
            drawable.stop()
        }
    }
    val webp = sprite ?: return
    val aspect = webp.intrinsicWidth.toFloat() / webp.intrinsicHeight
    AndroidView(
        modifier = Modifier.layout { measurable, constraints ->
            val w = constraints.maxWidth
            val h = constraints.maxHeight
            val p = if (compact) compactIdle(w, h, aspect, percent) else placeIdle(w, h, aspect, percent, x, y)
            val child = measurable.measure(Constraints.fixed(p.width, p.height))
            layout(w, h) { child.place(p.left, p.top) }
        },
        factory = { context ->
            object : ImageView(context) {
                private var draws = 0
                override fun onDraw(canvas: Canvas) {
                    super.onDraw(canvas)
                    // Correlate actual view paints with the existing projection fps/stall logs.
                    if (!preview && ++draws % 24 == 1) {
                        Log.i("KoveDash", "idle ${AppHost.dashScreen.value} draw=$draws " +
                            "frame=${webp.frameSeqDecoder.frameIndex} size=${width}x$height")
                    }
                }
            }.apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                webp.setAutoPlay(false)
                webp.setLoopLimit(if (preview) 0 else 1)
                webp.registerAnimationCallback(object : Animatable2Compat.AnimationCallback() {
                    override fun onAnimationEnd(ended: Drawable) { finish() }
                })
                setImageDrawable(webp)
                webp.start()
            }
        },
        onRelease = { it.setImageDrawable(null) },
    )
}
