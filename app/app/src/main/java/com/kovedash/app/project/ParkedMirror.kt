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
import androidx.compose.foundation.layout.fillMaxSize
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
    val ready = MutableStateFlow(false)
    val active = MutableStateFlow<MediaProjection?>(null)
    private var display: VirtualDisplay? = null
    private var surface: Surface? = null
    private var callback: MediaProjection.Callback? = null
    private var restore: (() -> Unit)? = null

    fun check(ctx: Context): Boolean {
        val s = AppHost.state.value
        val fix = AppHost.gps.value
        val blocked = s.phase != ConnectionPhase.PROJECTING || !s.liveMode || s.projectionWaitingForUp ||
            s.showSettings || s.needsPassword || s.errorMessage != null ||
            s.wifiLink == LinkStatus.FAILED || s.bleLink == LinkStatus.FAILED ||
            IdleVideos.guidance.value || Navigator.activeRoute.value != null ||
            Navigator.preview.value != null || Navigator.gpxProgress.value?.offCourse == true ||
            ctx.getSystemService(PowerManager::class.java)?.isInteractive != true ||
            ctx.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked != false
        ready.value = gate.ready(SystemClock.elapsedRealtime(), fix?.speedMps, fix?.elapsedMs, blocked)
        if (!ready.value) stop()
        return ready.value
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

    fun begin(ctx: Context, token: MediaProjection, onStop: () -> Unit) {
        val cb = object : MediaProjection.Callback() {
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
        active.value = token
        check(ctx)
    }

    fun stop() {
        val token = active.value ?: return
        active.value = null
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
        AndroidView(
            modifier = Modifier.fillMaxSize().background(Color.Black),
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
                        override fun onSurfaceTextureSizeChanged(t: SurfaceTexture, w: Int, h: Int) = Unit
                        override fun onSurfaceTextureUpdated(t: SurfaceTexture) = Unit
                    }
                }
            },
            onRelease = { if (active.value === token) stop() }
        )
    }
}
