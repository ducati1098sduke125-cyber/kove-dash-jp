package com.kovedash.app.ui

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.media.AudioManager
import android.provider.Settings
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*

private var connected by mutableStateOf(false)
private fun requested() = CompatRemote.vehicle && CompatRemote.enabled &&
    CompatRemote.backgroundAllowed && !CompatRemote.resumed

class RallyKeyService : AccessibilityService() {
    private var watcher: Job? = null
    override fun onServiceConnected() {
        connected = true
        watcher?.cancel()
        watcher = CoroutineScope(Dispatchers.Main.immediate).launch {
            snapshotFlow { requested() }.collect { active ->
                val info = serviceInfo ?: return@collect
                val mask = AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
                info.flags = if (active) info.flags or mask else info.flags and mask.inv()
                serviceInfo = info
            }
        }
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (!requested() || event.keyCode !in controls ||
            getSystemService(AudioManager::class.java).mode != AudioManager.MODE_NORMAL) return false
        return CompatRemote.handle(this, event)
    }

    private val controls = setOf(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN,
        KeyEvent.KEYCODE_MEDIA_NEXT, KeyEvent.KEYCODE_MEDIA_PREVIOUS,
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE,
        KeyEvent.KEYCODE_HEADSETHOOK)

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit
    override fun onDestroy() {
        watcher?.cancel()
        connected = false
        super.onDestroy()
    }
}

@Composable
internal fun PrioritySettings() {
    val context = LocalContext.current
    Text("音楽アプリが反応する場合は、ユーザー補助で「KoveDash ラリーキー優先」を有効にしてください。Androidのキー入力を受け取る権限です。他アプリ使用時の受信をONにした地図・ラリー画面でのみ音量・再生・曲送りキーを優先します。入力の保存・送信はしません。")
    TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) {
        Text(if (connected) "優先サービス接続済み・設定を開く" else "ユーザー補助を開く")
    }
}
