package com.kovedash.app.ui

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.graphics.SurfaceTexture
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.kovedash.app.AppHost
import com.kovedash.app.DashScreen
import com.kovedash.app.nav.Navigator
import com.kovedash.app.ui.components.AppButton
import com.kovedash.app.ui.theme.AppColors

private const val MAPS = "com.google.android.apps.maps"

internal object GoogleMapDisplay {
    // Session-only. Never start an external activity automatically on reconnect.
    var destination by mutableStateOf<String?>(null)
    var status by mutableStateOf("")
    fun stop(message: String = "") {
        destination = null
        status = message
    }
}

@Composable
internal fun GoogleMapControl() {
    val ctx = LocalContext.current
    val route by Navigator.activeRoute.collectAsState()
    val course by Navigator.gpxCourse.collectAsState()
    var input by remember { mutableStateOf("") }
    var dialog by remember { mutableStateOf(false) }
    val active = GoogleMapDisplay.destination != null
    AppButton(label = if (active) "通常地図に戻す" else "Google マップ（横画面・試作）",
        modifier = Modifier.fillMaxWidth(), onClick = {
            if (active) GoogleMapDisplay.stop() else dialog = true
        })
    if (GoogleMapDisplay.status.isNotBlank()) Text(GoogleMapDisplay.status, color = AppColors.Ink2)
    if (dialog) AlertDialog(onDismissRequest = { dialog = false },
        title = { Text("Google マップ") },
        text = {
            Column {
                Text("安全に停車して操作してください。目的地を入れるとナビを開始します。空欄で地図のみ開きます。端末により別画面で起動できない場合があります。")
                OutlinedTextField(value = input, onValueChange = { input = it.take(200) },
                    singleLine = true, label = { Text("目的地（任意）") })
                if (route != null || course != null) Text("先にKoveDashのルート案内・GPXを終了してください。")
            }
        }, confirmButton = {
            TextButton(enabled = route == null && course == null, onClick = {
                dialog = false
                AppHost.setDashScreen(DashScreen.MAP)
                GoogleMapDisplay.status = "横画面の起動を確認中…"
                GoogleMapDisplay.destination = input.trim()
            }) { Text("メーターで試す") }
        }, dismissButton = {
            TextButton(onClick = {
                dialog = false
                runCatching { ctx.startActivity(mapsIntent(ctx, input.trim())) }.onFailure {
                    GoogleMapDisplay.stop("Google マップを開けませんでした。")
                }
            }) { Text("スマホで開く") }
        })
}

private fun mapsIntent(ctx: Context, destination: String): Intent {
    val intent = if (destination.isEmpty()) requireNotNull(ctx.packageManager.getLaunchIntentForPackage(MAPS))
        else Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=" + Uri.encode(destination)))
    return intent.setPackage(MAPS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}

// Separate, private display. No screen capture token or mirroring of the phone.
private class MapTexture(ctx: Context, val destination: String) : TextureView(ctx),
    TextureView.SurfaceTextureListener {
    private var display: VirtualDisplay? = null
    private var output: Surface? = null
    private val main = Handler(Looper.getMainLooper())
    private var frames = 0
    private val timeout = Runnable {
        if (frames < 2 && display != null) fail()
    }
    init { surfaceTextureListener = this }
    fun close() {
        main.removeCallbacks(timeout)
        display?.release()
        display = null
        output?.release()
        output = null
    }
    private fun fail() {
        close()
        GoogleMapDisplay.stop("横画面を起動できません。通常地図に戻しました。スマホでのナビも選べます。")
    }
    override fun onSurfaceTextureAvailable(t: SurfaceTexture, w: Int, h: Int) {
        frames = 0
        try {
            val surface = Surface(t)
            output = surface
            val flags = DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY or
                DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION
            val vd = requireNotNull(context.getSystemService(DisplayManager::class.java)
                .createVirtualDisplay("KoveDash Maps", w, h, 160, surface, flags))
            display = vd
            val id = vd.display.displayId
            val intent = mapsIntent(context, destination)
            if (Build.VERSION.SDK_INT >= 29) {
                check(context.getSystemService(android.app.ActivityManager::class.java).isActivityStartAllowedOnDisplay(context, id, intent))
            }
            val options = ActivityOptions.makeBasic().setLaunchDisplayId(id)
            context.startActivity(intent, options.toBundle())
            main.postDelayed(timeout, 10000)
        } catch (e: Exception) {
            android.util.Log.w("KoveDash", "Secondary Maps display unavailable: ${e.javaClass.simpleName}")
            fail()
        }
    }
    override fun onSurfaceTextureUpdated(t: SurfaceTexture) {
        if (++frames == 2 && display != null) {
            main.removeCallbacks(timeout)
            GoogleMapDisplay.status = "横画面を受信中。映らない場合は通常地図に戻してください。"
        }
    }
    override fun onSurfaceTextureSizeChanged(t: SurfaceTexture, w: Int, h: Int) {
        if (w > 0 && h > 0) display?.resize(w, h, 160)
    }
    override fun onSurfaceTextureDestroyed(t: SurfaceTexture): Boolean { close(); return true }
}

@Composable
internal fun GoogleMapLayer(destination: String, modifier: Modifier) {
    AndroidView(modifier = modifier, factory = { MapTexture(it, destination) },
        onRelease = { it.close() })
}
