package com.kovedash.app.ui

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
        AppButton(label = "ミラーリングを終了", tone = ButtonTone.Danger,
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
