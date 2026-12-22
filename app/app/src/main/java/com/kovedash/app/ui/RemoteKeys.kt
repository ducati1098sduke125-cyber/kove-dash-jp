package com.kovedash.app.ui

import android.content.Context
import android.os.Build
import android.view.KeyEvent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kovedash.app.AppHost
import com.kovedash.app.service.ConnectionPhase

internal object RemoteKeys {
    val buttons = listOf("＋", "中央", "－")
    val choices = listOf("メニュー ▲", "メニュー・決定", "メニュー ▼", "戻る") +
        MenuAction.entries.map { it.label }
    private val keys = listOf(SwitchKey.UP, SwitchKey.SET, SwitchKey.DOWN, SwitchKey.BACK)
    private val accepted = setOf(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN,
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE,
        KeyEvent.KEYCODE_MEDIA_NEXT, KeyEvent.KEYCODE_MEDIA_PREVIOUS, KeyEvent.KEYCODE_HEADSETHOOK,
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_CENTER,
        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT)
    var waiting by mutableStateOf(-1)
    var status by mutableStateOf("")
    var revision by mutableStateOf(0)
    private val held = mutableSetOf<Pair<Int, Int>>()
    fun prefs(ctx: Context) = ctx.getSharedPreferences("bt13", Context.MODE_PRIVATE)

    fun handle(ctx: Context, e: KeyEvent): Boolean {
        val id = e.deviceId to e.keyCode
        if (e.action == KeyEvent.ACTION_UP) return held.remove(id)
        if (e.action != KeyEvent.ACTION_DOWN || e.keyCode !in accepted) return false
        if (e.repeatCount > 0) return id in held
        held.remove(id)
        val device = e.device ?: return false
        if (device.isVirtual || (if (Build.VERSION.SDK_INT >= 29) !device.isExternal
            else !device.name.contains("BT13", ignoreCase = true))) return false
        val state = AppHost.state.value
        val p = prefs(ctx)
        val signal = device.descriptor + "/" + e.keyCode
        val slot = buttons.indices.firstOrNull { p.getString("key$it", null) == signal }
        val label = device.name + " · " + KeyEvent.keyCodeToString(e.keyCode).removePrefix("KEYCODE_")
        if (state.showSettings && waiting >= 0) {
            val target = waiting
            waiting = -1
            if (slot != null && slot != target) {
                status = "「${buttons[slot]}」に登録済みです。先に解除してください。"
            } else {
                p.edit().putString("key$target", signal).putString("label$target", label).apply()
                revision++
                status = "「${buttons[target]}」に登録しました"
            }
        } else {
            if (slot == null || DashSwitches.learning.value != null) return false
            val action = p.getInt("action$slot", slot)
            if (state.showSettings) {
                status = "受信　${buttons[slot]} → ${choices[action]}"
            } else {
                if (state.phase != ConnectionPhase.PROJECTING || state.needsPassword) return false
                DashSwitches.press(keys.getOrElse(action) { SwitchKey.SET },
                    MenuAction.entries.getOrNull(action - keys.size))
            }
        }
        held.add(id)
        return true
    }
}

@Composable
internal fun RemoteSettings() {
    val ctx = LocalContext.current
    val r = RemoteKeys
    val p = r.prefs(ctx)
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        OutlinedButton(onClick = { open = !open }) {
            Text(if (open) "割り当てを閉じる" else "ボタン割り当て")
        }
        if (!open) return@Column
        DisposableEffect(Unit) { onDispose { r.waiting = -1; r.status = "" } }
        LaunchedEffect(r.waiting) {
            if (r.waiting >= 0) {
                kotlinx.coroutines.delay(12000)
                r.waiting = -1
                r.status = "未受信。Bluetooth接続を確認してください。Androidが処理するキーは登録できません。"
            }
        }
        Text("スマホとペアリング後、登録をタップして実物のボタンを押します。設定中は受信テスト、メーター転送中は操作になります。変更は自動保存されます。")
        if (r.waiting >= 0) Text("「${r.buttons[r.waiting.coerceIn(0,2)]}」を押してください")
        else Text(r.status)
        key(r.revision) {
            r.buttons.forEachIndexed { i, name ->
                var menu by remember { mutableStateOf(false) }
                val label = p.getString("label$i", null)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(name, Modifier.weight(1f))
                    TextButton(onClick = {
                        DashSwitches.learn(null)
                        r.waiting = if (r.waiting == i) -1 else i
                        r.status = ""
                    }) { Text(if (r.waiting == i) "取消" else "登録") }
                    TextButton(enabled = label != null, onClick = {
                        p.edit().remove("key$i").remove("label$i").apply()
                        r.waiting = -1
                        r.status = ""
                        r.revision++
                    }) { Text("解除") }
                }
                Text(label ?: "未登録")
                Box {
                    OutlinedButton(onClick = { menu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(r.choices[p.getInt("action$i", i)] + " ▾")
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        r.choices.forEachIndexed { j, title ->
                            DropdownMenuItem(text = { Text(title) }, onClick = {
                                menu = false
                                p.edit().putInt("action$i", j).apply()
                                r.revision++
                            })
                        }
                    }
                }
            }
        }
    }
}
