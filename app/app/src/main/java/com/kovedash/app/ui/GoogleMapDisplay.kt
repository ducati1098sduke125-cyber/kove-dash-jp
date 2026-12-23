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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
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
    val state by AppHost.state.collectAsState()
    val active = GoogleMapDisplay.destination != null
    AppButton(label = if (active) "通常地図に戻す" else "Google マップ案内",
        modifier = Modifier.fillMaxWidth(), onClick = {
            if (active) GoogleMapDisplay.stop() else dialog = true
        })
    if (!active && Build.VERSION.SDK_INT >= 34) MapShareButton(route == null && course == null)
    val receiving by com.kovedash.app.navshare.NavNotificationListener.receiving.collectAsState()
    val turn by com.kovedash.app.navshare.NavForwarder.latest.collectAsState()
    LaunchedEffect(receiving, active) {
        if (receiving && !active) GoogleMapDisplay.status = ""
    }
    if (!active && turn != null) Text("Google ナビ受信中・通常地図に案内を表示", color = AppColors.Ink2)
    else if (!active && receiving) Text("ナビ通知を受信しました。案内の読み取り待ちです。", color = AppColors.Ink2)
    else if (GoogleMapDisplay.status.isNotBlank()) Text(GoogleMapDisplay.status, color = AppColors.Ink2)
    if (!active && !state.notificationAccessGranted) {
        TextButton(onClick = { AppHost.openNotificationAccessSettings() }) { Text("ナビ連携に必要な通知へのアクセスを許可") }
    }
    if (dialog) AlertDialog(onDismissRequest = { dialog = false },
        title = { Text("Google マップ") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("停車中に設定してください。スマホでナビを開始すると、通知から読み取れた案内を通常地図に表示します。Google の地図やルート線は転送しません。")
                if (!state.notificationAccessGranted) TextButton(onClick = { AppHost.openNotificationAccessSettings() }) { Text("通知へのアクセスを許可する") }
                Text("空欄の場合はスマホで目的地を選択してください。")
                OutlinedTextField(value = input, onValueChange = { input = it.take(200) },
                    singleLine = true, label = { Text("目的地（任意）") })
                MapDisplayCheck(input.trim())
                if (route != null || course != null) Text("先にKoveDashのルート案内・GPXを終了してください。")
            }
        }, confirmButton = {
            TextButton(enabled = route == null && course == null, onClick = {
                dialog = false
                GoogleMapDisplay.stop("Google ナビの通知待ちです。スマホで経路案内を開始してください。")
                runCatching { ctx.startActivity(mapsIntent(ctx, input.trim())) }.onFailure {
                    GoogleMapDisplay.stop("Google マップを開けませんでした。")
                }
            }) { Text("スマホでナビ") }
        }, dismissButton = {
            TextButton(enabled = route == null && course == null, onClick = {
                dialog = false
                AppHost.setDashScreen(DashScreen.MAP)
                GoogleMapDisplay.status = "横画面の起動を確認中…"
                GoogleMapDisplay.destination = input.trim()
            }) { Text("横画面を試す") }
        })
}

internal fun mapsIntent(ctx: Context, destination: String): Intent {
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
        if (frames < 2 && display != null) fail("10秒以内に映像が届きませんでした")
    }
    init { surfaceTextureListener = this }
    fun close() {
        main.removeCallbacks(timeout)
        display?.release()
        display = null
        output?.release()
        output = null
    }
    private fun fail(reason: String = "横画面を起動できません") {
        close()
        GoogleMapDisplay.stop("$reason。通常地図に戻しました。「スマホでナビ」をお試しください。")
    }
    override fun onSurfaceTextureAvailable(t: SurfaceTexture, w: Int, h: Int) {
        frames = 0
        var stage = "画面作成"
        try {
            val surface = Surface(t)
            output = surface
            val flags = DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY or
                DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION
            val vd = requireNotNull(context.getSystemService(DisplayManager::class.java)
                .createVirtualDisplay("KoveDash Maps", w, h, 160, surface, flags))
            display = vd
            val id = vd.display.displayId
            stage = "マップの解決"
            val intent = mapsIntent(context, destination)
            stage = "起動前判定"
            if (Build.VERSION.SDK_INT >= 29) {
                if (!context.getSystemService(android.app.ActivityManager::class.java).isActivityStartAllowedOnDisplay(context, id, intent)) {
                    return fail("起動前判定で拒否。設定の「横画面診断」で比較できます")
                }
            }
            stage = "起動要求"
            val options = ActivityOptions.makeBasic().setLaunchDisplayId(id)
            context.startActivity(intent, options.toBundle())
            main.postDelayed(timeout, 10000)
        } catch (e: Exception) {
            android.util.Log.w("KoveDash", "Secondary Maps display unavailable: ${e.javaClass.simpleName}")
            fail("$stage で失敗（${e.javaClass.simpleName}）")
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

@Composable
internal fun GoogleTurn(label: String, modifier: Modifier) {
    Surface(modifier.widthIn(max = 390.dp), color = Color(0xF2112530),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp)) {
        Text(label, Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            color = Color.White, fontSize = 19.sp, maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}
