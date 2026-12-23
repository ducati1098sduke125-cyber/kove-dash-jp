package com.kovedash.app.project

import android.app.KeyguardManager
import android.content.Context
import android.graphics.SurfaceTexture
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.projection.MediaProjection
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.Surface
import android.view.TextureView
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import com.kovedash.app.AppHost
import com.kovedash.app.nav.Navigator
import com.kovedash.app.service.ConnectionPhase
import com.kovedash.app.service.LinkStatus
import com.kovedash.app.ui.IdleVideos
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

/** Main-thread owner of a separate, single-use Android capture. Never replace the
 * dash encoder's input surface or restart its TCP listener to switch modes. */
internal object ParkedMirror {
    private val gate = ParkingGate()
    private val mapGate = ParkingGate()
    val mapReady = MutableStateFlow(false)
    var mapMode by mutableStateOf(false)
        private set
    private var aspect by mutableFloatStateOf(0f)
    val portraitMap get() = mapMode && aspect > 0f && aspect < 1f
    val ready = MutableStateFlow(false)
    val active = MutableStateFlow<MediaProjection?>(null)
    private var display: VirtualDisplay? = null
    private var surface: Surface? = null
    private var callback: MediaProjection.Callback? = null
    private var restore: (() -> Unit)? = null

    fun check(ctx: Context, requestedMap: Boolean = mapMode): Boolean {
        val s = AppHost.state.value
        val fix = AppHost.gps.value
        val blocked = s.phase != ConnectionPhase.PROJECTING || !s.liveMode || s.projectionWaitingForUp ||
            s.showSettings || s.needsPassword || s.errorMessage != null ||
            s.wifiLink == LinkStatus.FAILED || s.bleLink == LinkStatus.FAILED ||
            Navigator.activeRoute.value != null ||
            Navigator.preview.value != null || Navigator.gpxProgress.value?.offCourse == true ||
            ctx.getSystemService(PowerManager::class.java)?.isInteractive != true ||
            ctx.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked != false
        val now = SystemClock.elapsedRealtime()
        ready.value = gate.ready(now, fix?.speedMps, fix?.elapsedMs, blocked || IdleVideos.guidance.value)
        val mapBlocked = blocked || android.os.Build.VERSION.SDK_INT < 34 ||
            AppHost.dashScreen.value != com.kovedash.app.DashScreen.MAP ||
            Navigator.gpxCourse.value != null || com.kovedash.app.ui.GoogleMapDisplay.destination != null
        mapReady.value = mapGate.ready(now, fix?.speedMps, fix?.elapsedMs, mapBlocked)
        if (active.value != null && !(if (mapMode) mapReady.value else ready.value)) stop()
        return if (requestedMap) mapReady.value else ready.value
    }

    suspend fun monitor(ctx: Context) = coroutineScope {
        // React to movement without waiting for the stale-fix watchdog.
        launch { AppHost.gps.collect { check(ctx) } }
        launch { AppHost.state.collect { check(ctx) } }
        launch { IdleVideos.guidance.collect { check(ctx) } }
        launch { Navigator.activeRoute.collect { check(ctx) } }
        while (isActive) {
            if (active.value != null || AppHost.state.value.phase == ConnectionPhase.PROJECTING) check(ctx)
            delay(100)
        }
    }

    fun begin(ctx: Context, token: MediaProjection, mapShare: Boolean, onStop: () -> Unit) {
        val cb = object : MediaProjection.Callback() {
            override fun onCapturedContentResize(width: Int, height: Int) {
                if (active.value === token && mapShare) aspect = captureAspect(width, height)
            }
            override fun onCapturedContentVisibilityChanged(isVisible: Boolean) {
                if (active.value === token && mapShare && !isVisible) stop()
            }
            override fun onStop() { if (active.value === token) stop() }
        }
        try {
            token.registerCallback(cb, Handler(Looper.getMainLooper()))
        } catch (e: Exception) {
            token.stop()
            throw e
        }
        callback = cb
        restore = onStop
        aspect = 0f
        mapMode = mapShare
        active.value = token
        check(ctx)
    }

    fun stop() {
        val token = active.value ?: return
        active.value = null
        mapMode = false
        aspect = 0f
        IdleVideos.interrupt()
        runCatching { display?.release() }
        display = null
        surface?.release()
        surface = null
        callback?.let { runCatching { token.unregisterCallback(it) } }
        callback = null
        runCatching { token.stop() }
        val after = restore
        restore = null
        after?.invoke()
    }

    @Composable
    fun Content(token: MediaProjection) {
        // Keep the same TextureView and projection token across rotations.
        val portrait = portraitMap
        val bounds = if (mapMode) Modifier.fillMaxSize().padding(top = 44.dp, bottom = 60.dp,
            start = 20.dp, end = 20.dp) else Modifier.fillMaxSize()
        Box(bounds, contentAlignment = Alignment.CenterEnd) {
            val viewSize = if (portrait) Modifier.fillMaxHeight().aspectRatio(aspect, matchHeightConstraintsFirst = true)
                else Modifier.fillMaxSize()
            CaptureView(token, viewSize)
        }
    }

    @Composable
    private fun CaptureView(token: MediaProjection, size: Modifier) {
        AndroidView(
            modifier = size.background(Color.Black),
            factory = { context ->
                TextureView(context).apply {
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(t: SurfaceTexture, w: Int, h: Int) {
                            if (active.value !== token || !check(context)) return
                            try {
                                val target = Surface(t)
                                ParkedMirror.surface = target
                                ParkedMirror.display = requireNotNull(token.createVirtualDisplay(
                                    "KoveDash parked", w, h, context.resources.displayMetrics.densityDpi,
                                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, target, null, null
                                ))
                            } catch (e: Exception) {
                                stop()
                                Toast.makeText(context, "画面共有を開始できませんでした", Toast.LENGTH_LONG).show()
                            }
                        }
                        override fun onSurfaceTextureDestroyed(t: SurfaceTexture): Boolean {
                            if (active.value === token) stop()
                            return true
                        }
                        override fun onSurfaceTextureSizeChanged(t: SurfaceTexture, w: Int, h: Int) {
                            if (active.value !== token || !mapMode || w <= 0 || h <= 0) return
                            runCatching {
                                t.setDefaultBufferSize(w, h)
                                ParkedMirror.display?.resize(w, h, context.resources.displayMetrics.densityDpi)
                            }.onFailure { stop() }
                        }
                        override fun onSurfaceTextureUpdated(t: SurfaceTexture) = Unit
                    }
                }
            },
            onRelease = { if (active.value === token) stop() }
        )
    }
}
