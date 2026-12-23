package com.kovedash.app.ui

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.kovedash.app.AppHost
import com.kovedash.app.project.ParkedMirror
import com.kovedash.app.ui.components.AppButton
import com.kovedash.app.ui.components.ButtonTone

@Composable
internal fun MirrorControl() {
    val active by ParkedMirror.active.collectAsState()
    val ready by ParkedMirror.ready.collectAsState()
    var dialog by remember { mutableStateOf(false) }
    if (active != null) {
        AppButton(label = if (ParkedMirror.mapMode) "マップ共有を終了" else "ミラーリングを終了", tone = ButtonTone.Danger,
            modifier = Modifier.fillMaxWidth(), onClick = ParkedMirror::stop)
    } else {
        AppButton(label = if (ready) "停車時ミラーリング" else "ミラーリング（停車5秒・案内停止時）",
            enabled = ready, modifier = Modifier.fillMaxWidth(), onClick = { dialog = true })
    }
    if (dialog) {
        var agreed by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { dialog = false },
            title = { Text("共有するアプリを選ぶ") },
            text = {
                Column {
                    Text("次の画面で「1つのアプリ」を選び、共有するアプリを指定してください。全画面共有しか選べない端末では、通知や他のアプリも映ります。共有後に使いたいアプリを開いてください。")
                    Text("発進、速度不明、ナビ案内、警告で共有を終了します。走行中は視聴できません。")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = agreed, onCheckedChange = { agreed = it })
                        Text("安全に駐車し、共有範囲と停止条件を確認しました")
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = agreed && ready, onClick = {
                    dialog = false
                    AppHost.requestMirror()
                }) { Text("共有画面へ") }
            },
            dismissButton = { TextButton(onClick = { dialog = false }) { Text("キャンセル") } }
        )
    }
}

@Composable
internal fun MapShareButton(free: Boolean) {
    val ready by ParkedMirror.mapReady.collectAsState()
    var dialog by remember { mutableStateOf(false) }
    TextButton(onClick = { dialog = true }, modifier = Modifier.fillMaxWidth()) {
        Text("Google マップを共有（停車中）", color = com.kovedash.app.ui.theme.AppColors.BluePressed)
    }
    if (!dialog) return
    val ink = androidx.compose.ui.graphics.Color(0xFF202124)
    val blue = androidx.compose.ui.graphics.Color(0xFF1765CC)
    AlertDialog(onDismissRequest = { dialog = false },
        containerColor = androidx.compose.ui.graphics.Color.White,
        title = { Text("マップを1つだけ共有", color = ink) },
        text = {
            val hint = when {
                !free -> "KoveDashのルート案内・GPXを終了してください。"
                !ready -> "投影中にGPSで停車を5秒確認すると開始できます。"
                else -> "安全に駐車して操作してください。"
            }
            Text("$hint\n\nAndroidで「1つのアプリ」→「マップ」を選択してください。画面全体しか選べない場合はキャンセルしてください。共有対象は自動判別できません。\n\n縦画面は通常地図の右側、横画面は中央に表示します。発進・速度不明で共有を終了します。走行中の案内には通知へのアクセスが必要です。",
                color = ink, modifier = Modifier.verticalScroll(rememberScrollState()))
        },
        confirmButton = {
            TextButton(enabled = ready && free, onClick = {
                dialog = false
                AppHost.requestMirror(mapShare = true)
            }) { Text("共有画面へ", color = if (ready && free) blue else androidx.compose.ui.graphics.Color.DarkGray) }
        },
        dismissButton = { TextButton(onClick = { dialog = false }) { Text("取消", color = ink) } })
}
