package com.kovedash.app.ui

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import com.kovedash.app.AppHost
import com.kovedash.app.DashScreen
import com.kovedash.app.nav.Navigator
import com.kovedash.app.project.ParkedMirror
import com.kovedash.app.proto.MiniJson
import com.kovedash.app.service.ConnectionPhase
import kotlinx.coroutines.flow.MutableStateFlow

internal object DashSwitches {
    val menu = MutableStateFlow(SwitchMenu())
    val learning = MutableStateFlow<SwitchKey?>(null)
    val bindings = MutableStateFlow<Map<SwitchKey,String>>(emptyMap())
    val last = MutableStateFlow("未受信")
    val feedback = MutableStateFlow("")
    private val main = Handler(Looper.getMainLooper())
    val diagnostic = MutableStateFlow("")
    private val expire = Runnable { close() }
    private val timeout = Runnable {
        learning.value = null
        feedback.value = "信号なし。実車から通知されない場合は外付けリモコンをお試しください。"
    }
    private var previous = ""
    private var at = 0L
    private var count = 0

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("switches", Context.MODE_PRIVATE)
    fun load(ctx: Context) {
        bindings.value = SwitchKey.entries.mapNotNull { key ->
            prefs(ctx).getString(key.name, null)?.let { key to it }
        }.toMap()
    }

    fun learn(key: SwitchKey?) {
        if (key != null) RemoteKeys.waiting = -1
        main.removeCallbacks(timeout)
        learning.value = key
        feedback.value = ""
        if (key != null) main.postDelayed(timeout, 15000)
    }

    fun clear(ctx: Context) {
        learn(null)
        prefs(ctx).edit().clear().apply()
        bindings.value = emptyMap()
    }

    fun close() {
        main.removeCallbacks(expire)
        menu.value = SwitchMenu()
    }

    // Called by the existing BLE and TCP collectors. Never interpret telemetry as a press.
    fun wire(ctx: Context, source: String, json: String): Boolean {
        if (learning.value != null) {
            val fields = listOf("msg_id", "msg_type", "msg_source", "control_info").map {
                MiniJson.any(json, it)?.toIntOrNull()?.toString() ?: "-"
            }
            diagnostic.value = "$source ID／種類／送信元／操作　" + fields.joinToString(" / ")
        }
        if (MiniJson.any(json, "msg_id") != "25" || MiniJson.any(json, "msg_type") != "1" ||
            MiniJson.any(json, "msg_source") != "1") return false
        val code = MiniJson.any(json, "control_info")?.toIntOrNull() ?: return false
        main.post { receive(ctx, "車両 $code", source) }
        return true
    }

    fun key(ctx: Context, event: KeyEvent): Boolean {
        val device = event.device ?: return false
        if (isIntercom(device.name)) return false
        if (switchTrace.elapsed() != null && !device.isVirtual && event.action == KeyEvent.ACTION_DOWN && !event.isPrintingKey) {
            switchTrace.log("ANDROID key=${event.keyCode} repeat=${event.repeatCount}")
        }
        if (device.isVirtual || (Build.VERSION.SDK_INT >= 29 && !device.isExternal)) return false
        val code = event.keyCode
        if (code == KeyEvent.KEYCODE_BACK && Build.VERSION.SDK_INT < 29) return false
        if (code !in listOf(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_ESCAPE,
                KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B,
                KeyEvent.KEYCODE_MEDIA_NEXT, KeyEvent.KEYCODE_MEDIA_PREVIOUS,
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT)
        ) return false
        val signal = "キー $code"
        val capture = learning.value != null || (signal in bindings.value.values &&
            AppHost.state.value.phase == ConnectionPhase.PROJECTING && !AppHost.state.value.showSettings)
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) receive(ctx, signal, "Android")
        return capture
    }

    private fun receive(ctx: Context, signal: String, source: String) {
        val now = SystemClock.elapsedRealtime()
        if (signal == previous && now - at < 220) return
        previous = signal
        at = now
        last.value = "#${++count}  $source  $signal"
        IdleVideos.interrupt()
        val target = learning.value
        if (target != null) {
            val updated = bindSwitch(bindings.value, target, signal)
            val edit = prefs(ctx).edit().clear()
            updated.forEach { (key, value) -> edit.putString(key.name, value) }
            edit.apply()
            bindings.value = updated
            learn(null)
            feedback.value = "${target.label} を登録しました"
        } else if (!AppHost.state.value.showSettings) {
            bindings.value.entries.firstOrNull { it.value == signal }?.let { press(it.key) }
        }
    }

    fun rallyInputAllowed(): Boolean {
        val state = AppHost.state.value
        return rallySourceAllowed(PhoneRally.active, PhoneRally.confirming,
            state.phase == ConnectionPhase.PROJECTING, AppHost.dashScreen.value == DashScreen.RALLY,
            state.errorMessage != null) && ParkedMirror.active.value == null &&
            !state.showSettings && !state.needsPassword && Navigator.activeRoute.value == null &&
            Navigator.gpxProgress.value?.offCourse != true && !IdleVideos.guidance.value &&
            learning.value == null
    }

    fun mapInputAllowed(): Boolean {
        val state = AppHost.state.value
        return state.phase == ConnectionPhase.PROJECTING && AppHost.dashScreen.value != DashScreen.RALLY &&
            !state.showSettings && !state.needsPassword && state.errorMessage == null &&
            !PhoneRally.active && ParkedMirror.active.value == null && GoogleMapDisplay.destination == null &&
            Navigator.gpxProgress.value?.offCourse != true && learning.value == null
    }

    fun press(key: SwitchKey, direct: MenuAction? = null) {
        IdleVideos.interrupt()
        if (direct != null && (direct == MenuAction.IN || direct == MenuAction.OUT) &&
            AppHost.dashScreen.value != DashScreen.RALLY) {
            if (!mapInputAllowed()) return
            close()
            AppHost.remoteZoom(zoomStep(AppHost.mapZoom.value, direct))
            return
        }
        if (ParkedMirror.active.value != null) {
            if (key == SwitchKey.BACK) ParkedMirror.stop()
            return
        }
        val state = AppHost.state.value
        if (state.phase != ConnectionPhase.PROJECTING || state.errorMessage != null ||
            Navigator.activeRoute.value != null || Navigator.gpxProgress.value?.offCourse == true || IdleVideos.guidance.value) {
            close()
            return
        }
        val (next, action) = if (direct != null) SwitchMenu() to direct else menu.value.press(key, AppHost.dashScreen.value == DashScreen.RALLY,
            AppHost.dashScreen.value == DashScreen.HYBRID)
        menu.value = next
        main.removeCallbacks(expire)
        if (next.selected != null) main.postDelayed(expire, 7000)
        when (action) {
            MenuAction.HYBRID -> AppHost.setDashScreen(DashScreen.HYBRID)
            MenuAction.RALLY -> AppHost.setDashScreen(DashScreen.RALLY)
            MenuAction.MAP -> AppHost.setDashScreen(DashScreen.MAP)
            MenuAction.STYLE -> {
                AppHost.cycleDashView()
                if (AppHost.dashScreen.value == DashScreen.RALLY) AppHost.setDashScreen(DashScreen.MAP)
            }
            MenuAction.IN, MenuAction.OUT -> {
                AppHost.remoteZoom(zoomStep(AppHost.mapZoom.value, action))
                if (AppHost.dashScreen.value == DashScreen.RALLY) AppHost.setDashScreen(DashScreen.MAP)
            }
            null -> Unit
        }
    }
}
