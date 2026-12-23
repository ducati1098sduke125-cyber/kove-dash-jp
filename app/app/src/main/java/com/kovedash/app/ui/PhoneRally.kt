package com.kovedash.app.ui

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.kovedash.app.rally.RallyHost
import com.kovedash.app.rally.RallyTripMeter
import com.kovedash.app.ui.dash.RallyScreen

internal object PhoneRally {
    var active by mutableStateOf(false)
        private set
    var confirming by mutableStateOf(false)

    fun toggle(open: Boolean) {
        RemoteKeys.cancel()
        CompatRemote.clear()
        DashSwitches.close()
        confirming = false
        active = open
    }
}

@Composable
internal fun PhoneRallyScreen(activity: Activity) {
    val window = activity.window
    DisposableEffect(activity) {
        val original = activity.requestedOrientation
        val keep = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        val wasOn = window.attributes.flags and keep != 0
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        val behavior = controller.systemBarsBehavior
        val bars = WindowInsetsCompat.Type.systemBars()
        val insets = androidx.core.view.ViewCompat.getRootWindowInsets(window.decorView)
        window.addFlags(keep)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(bars)
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            if (!wasOn) window.clearFlags(keep)
            controller.systemBarsBehavior = behavior
            if (insets?.isVisible(WindowInsetsCompat.Type.statusBars()) != false)
                controller.show(WindowInsetsCompat.Type.statusBars())
            if (insets?.isVisible(WindowInsetsCompat.Type.navigationBars()) != false)
                controller.show(WindowInsetsCompat.Type.navigationBars())
            activity.requestedOrientation = original
            PhoneRally.toggle(false)
        }
    }
    BackHandler { PhoneRally.toggle(false) }
    var timeOnly by remember { mutableStateOf(false) }
    val target = RemoteKeys.target(activity)
    val meter by RallyHost.readout.collectAsState()
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black).displayCutoutPadding(),
        contentAlignment = Alignment.Center) {
        // Use the dash's 640 x 320 dp design space on phones of any density.
        val scale = minOf(constraints.maxWidth / 640f, constraints.maxHeight / 320f)
        if (scale > 0f) CompositionLocalProvider(LocalDensity provides Density(scale, 1f)) {
            Box(Modifier.size(640.dp, 320.dp)) {
                RallyScreen()
                Row(Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { PhoneRally.toggle(false) }) { Text("← 戻る", color = Color.White) }
                    Text("単独表示  ·  車両と距離を共有", color = Color.LightGray, fontSize = 13.sp,
                        modifier = Modifier.weight(1f))
                    Text(if (meter.gpsOk) "GPS OK" else "GPS待機中", color = if (meter.gpsOk)
                        Color(0xFF56EECE) else Color.Yellow, fontSize = 14.sp)
                }
                Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(60.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly) {
                    for (sign in listOf(-1, 1)) {
                        OutlinedButton(onClick = { RallyHost.adjustOdo(sign * RallyTripMeter.ADJUST_STEP_M) }) {
                            Text(if (sign < 0) "ODO −10 m" else "ODO ＋10 m", color = Color.White)
                        }
                    }
                    TextButton(onClick = {
                        timeOnly = true
                        CompatRemote.clear()
                        PhoneRally.confirming = true
                    }) { Text("TIME リセット", color = Color(0xFF56EECE)) }
                    TextButton(onClick = {
                        timeOnly = false
                        CompatRemote.clear()
                        PhoneRally.confirming = true
                    }) { Text("${target.label} リセット", color = Color(0xFFFFB78D)) }
                }
                ResetBanner(Modifier.align(Alignment.Center))
            }
        }
    }
    if (PhoneRally.confirming && timeOnly) {
        TripResetDialog(true) { PhoneRally.confirming = false }
    } else if (PhoneRally.confirming) {
        AlertDialog(onDismissRequest = { PhoneRally.confirming = false },
            title = { Text("${target.label} をリセットしますか？") },
            text = { Text("車両表示にも反映されます。経過時間は残ります。") },
            confirmButton = { TextButton(onClick = {
                RallyHost.resetDistance(target)
                PhoneRally.confirming = false
            }) { Text("リセット") } },
            dismissButton = { TextButton(onClick = { PhoneRally.confirming = false }) { Text("取消") } })
    }
}

@Composable
internal fun TripResetDialog(timeOnly: Boolean, close: () -> Unit) {
    val ink = Color(0xFF202124)
    AlertDialog(onDismissRequest = close, containerColor = Color.White, tonalElevation = 0.dp,
        title = { Text(if (timeOnly) "TIMEだけリセットしますか？" else "ODO・PART・時間をすべてリセットしますか？", color = ink) },
        text = { Text(if (timeOnly) "ODO・PART・AVGはそのままです。次にGPSで移動を検出すると、ゼロから計測します。車両表示にも反映されます。"
            else "走行距離と経過時間が消えます。この操作は取り消せません。", color = ink) },
        confirmButton = { TextButton(onClick = {
            if (timeOnly) RallyHost.resetTime() else RallyHost.resetAll()
            close()
        }) { Text(if (timeOnly) "TIMEをリセット" else "すべてリセット", color = Color(0xFFAB251A)) } },
        dismissButton = { TextButton(onClick = close) { Text("取消", color = ink) } })
}
