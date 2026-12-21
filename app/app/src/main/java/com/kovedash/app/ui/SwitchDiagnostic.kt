package com.kovedash.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import com.kovedash.app.AppHost
import com.kovedash.app.ui.theme.AppColors
import kotlinx.coroutines.*

@Composable
internal fun SwitchDiagnostic() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(switchTrace.elapsed() != null) }
    // BACK can end projection before the 30-second trace finishes.
    if (running) {
        val view = androidx.compose.ui.platform.LocalView.current
        DisposableEffect(view) {
            val previous = view.keepScreenOn
            view.keepScreenOn = true
            onDispose { view.keepScreenOn = previous }
        }
    }
    var prompt by remember { mutableStateOf("") }
    var summary by remember { mutableStateOf(switchTrace.summary()) }
    var result by remember { mutableStateOf("") }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) scope.launch {
            result = withContext(Dispatchers.IO) {
                runCatching {
                    requireNotNull(ctx.contentResolver.openOutputStream(uri)).bufferedWriter().use {
                        it.write(switchTrace.report())
                    }
                    "ログを保存しました"
                }.getOrElse { "保存できませんでした" }
            }
        }
    }
    LaunchedEffect(running) {
        while (running) {
            val ms = switchTrace.elapsed()
            if (ms == null) { running = false; break }
            val s = AppHost.state.value
            switchTrace.phase("${s.phase} BLE=${s.bleLink} WIFI=${s.wifiLink}")
            prompt = switchTrace.prompts[(ms / 5000).toInt()] + "　残り${5 - ms % 5000 / 1000}秒"
            summary = switchTrace.summary()
            delay(100)
        }
        summary = switchTrace.summary()
    }
    Text("スイッチ診断（30秒）", color = AppColors.Ink)
    Text(if (running) prompt else "駐車中にメーター投影を開始し、診断中は表示に合わせて操作してください。通常画面に戻っても最後まで待ちます。", color = AppColors.Ink2, fontSize = 14.sp)
    Text(summary, color = AppColors.Ink2, fontSize = 12.sp)
    Row(Modifier.fillMaxWidth()) {
        TextButton(onClick = {
            if (running) switchTrace.finish() else {
                DashSwitches.learn(null)
                switchTrace.begin()
                result = ""
            }
            running = !running
        }) { Text(if (running) "記録停止" else "診断開始") }
        TextButton(enabled = !running && !summary.startsWith("0件"), onClick = {
            save.launch("KoveDash-switch.txt")
        }) { Text("ログ保存") }
    }
    if (result.isNotEmpty()) Text(result, color = AppColors.Ink2)
}
