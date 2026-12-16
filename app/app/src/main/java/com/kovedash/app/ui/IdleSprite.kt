package com.kovedash.app.ui

import android.content.res.Resources
import android.graphics.*
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.*

@Composable
internal fun IdleSprite(resource: Int, done: () -> Unit) {
    val scope = rememberCoroutineScope()
    val finish by rememberUpdatedState(done)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AndroidView(
            modifier = Modifier.fillMaxHeight(0.72f).aspectRatio(1f),
            factory = { context ->
                TextureView(context).apply {
                    isOpaque = false
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        private var job: Job? = null
                        override fun onSurfaceTextureAvailable(t: SurfaceTexture, w: Int, h: Int) {
                            job = scope.launch {
                                try {
                                    withTimeout(9000) {
                                        withContext(Dispatchers.Default) {
                                            val output = Surface(t)
                                            try { decodeSprite(resources, resource, output) }
                                            finally { output.release() }
                                        }
                                    }
                                } catch (e: Exception) {
                                    ensureActive()
                                    android.util.Log.w("KoveDash", "Idle decoder", e)
                                }
                                finish()
                            }
                        }
                        override fun onSurfaceTextureDestroyed(t: SurfaceTexture): Boolean {
                            job?.cancel()
                            return true
                        }
                        override fun onSurfaceTextureUpdated(t: SurfaceTexture) = Unit
                        override fun onSurfaceTextureSizeChanged(t: SurfaceTexture, w: Int, h: Int) = Unit
                    }
                }
            },
            onRelease = { it.surfaceTextureListener = null },
        )
    }
}

// Decode on a worker, independent of the projection encoder and BLE session.
private suspend fun decodeSprite(resources: Resources, resource: Int, surface: Surface) {
    val extractor = MediaExtractor()
    try {
        resources.openRawResourceFd(resource).use {
            extractor.setDataSource(it.fileDescriptor, it.startOffset, it.length)
        }
        extractor.selectTrack(0)
        val format = extractor.getTrackFormat(0)
        format.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
        val codec = MediaCodec.createDecoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        try {
            codec.configure(format, null, null, 0)
            codec.start()
            playFrames(extractor, codec, surface)
        } finally { codec.release() }
    } finally { extractor.release() }
}

private suspend fun playFrames(input: MediaExtractor, codec: MediaCodec, output: Surface) {
    val matte = IdleMatte()
    val bitmap = Bitmap.createBitmap(IdleMatte.SIZE, IdleMatte.SIZE, Bitmap.Config.ARGB_8888)
    val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    val dest = Rect()
    val info = MediaCodec.BufferInfo()
    var ended = false
    var start = 0L
    while (currentCoroutineContext().isActive) {
        if (!ended) {
            val index = codec.dequeueInputBuffer(1000)
            if (index >= 0) {
                val size = input.readSampleData(codec.getInputBuffer(index)!!, 0)
                ended = size < 0
                if (ended) codec.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                else {
                    codec.queueInputBuffer(index, 0, size, input.sampleTime, 0)
                    input.advance()
                }
            }
        }
        val index = codec.dequeueOutputBuffer(info, 5000)
        if (index < 0) continue
        try {
            if (info.size > 0) {
                requireNotNull(codec.getOutputImage(index)).use { frame ->
                    val (y,u,v) = frame.planes
                    matte.render(y.buffer,u.buffer,v.buffer,y.rowStride,u.rowStride,v.rowStride,
                        u.pixelStride,v.pixelStride)
                }
                if (start == 0L) start = System.nanoTime()
                delay(info.presentationTimeUs / 1000 - (System.nanoTime() - start) / 1000000)
                bitmap.setPixels(matte.pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                val canvas = output.lockCanvas(null)
                try {
                    canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
                    dest.set(0, 0, canvas.width, canvas.height)
                    canvas.drawBitmap(bitmap, null, dest, paint)
                } finally { output.unlockCanvasAndPost(canvas) }
            }
        } finally { codec.releaseOutputBuffer(index, false) }
        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
    }
}
