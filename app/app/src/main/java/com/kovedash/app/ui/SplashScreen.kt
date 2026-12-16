package com.kovedash.app.ui

import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import com.kovedash.app.R
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    OpeningVideo(R.raw.opening_phone, 720f / 960f, skippable = true, onFinished = onFinished)
}

@Composable
internal fun OpeningVideo(resource: Int, ratio: Float, skippable: Boolean, file: java.io.File? = null, onFinished: () -> Unit) {
    val finish by rememberUpdatedState(onFinished)
    // Includes a short preparation allowance. Never block navigation on a stalled decoder.
    val opening = resource == R.raw.opening_phone || resource == R.raw.opening_meter
    var timeout by remember(resource, file) { mutableLongStateOf(if (opening) 6000L else 10000L) }
    LaunchedEffect(resource, file, timeout) {
        delay(timeout)
        finish()
    }
    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        AndroidView(
            modifier = Modifier.aspectRatio(ratio),
            factory = { context ->
                TextureView(context).apply {
                    surfaceTextureListener = OpeningPlayer(this, resource, file, { duration ->
                        if (!opening) timeout = duration.toLong() + 5000L
                    }) { finish() }
                }
            },
            onRelease = { view ->
                (view.surfaceTextureListener as? OpeningPlayer)?.release()
                view.surfaceTextureListener = null
            },
        )
        if (skippable) Box(Modifier.fillMaxSize().clickable(onClickLabel = "スキップ") { finish() })
    }
}

private class OpeningPlayer(
    private val view: TextureView,
    private val resource: Int,
    private val file: java.io.File?,
    private val prepared: (Int) -> Unit,
    private val finish: () -> Unit,
) : TextureView.SurfaceTextureListener {
    private var player: MediaPlayer? = null
    private var closed = false

    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
        if (closed) return
        try {
            val media = MediaPlayer()
            player = media
            val surface = Surface(texture)
            try {
                media.setSurface(surface)
            } finally {
                surface.release()
            }
            if (file != null) media.setDataSource(file.absolutePath)
            else view.resources.openRawResourceFd(resource).use { fd ->
                media.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
            }
            media.setVolume(0f, 0f)
            media.setOnCompletionListener { complete() }
            media.setOnErrorListener { _, _, _ -> complete(); true }
            media.setOnPreparedListener {
                if (!closed) runCatching { prepared(it.duration); it.start() }.onFailure { complete() }
            }
            media.prepareAsync()
        } catch (_: Exception) {
            complete()
        }
    }

    private fun complete() {
        if (closed) return
        release()
        finish()
    }

    fun release() {
        closed = true
        player?.release()
        player = null
    }

    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
        complete()
        return true
    }

    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) = Unit
    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit
}
