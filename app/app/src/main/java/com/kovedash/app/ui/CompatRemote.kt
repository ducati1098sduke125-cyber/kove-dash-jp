package com.kovedash.app.ui

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.VolumeProvider
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.kovedash.app.AppHost
import com.kovedash.app.DashScreen
import com.kovedash.app.project.ParkedMirror
import com.kovedash.app.rally.RallyHost
import com.kovedash.app.rally.RallyTripMeter
import com.kovedash.app.service.ConnectionPhase

/** User-enabled, display-scoped rally controls for headsets without HID device IDs. */
internal object CompatRemote {
    var enabled by mutableStateOf(false)
    var mapBackground by mutableStateOf(false)
    private var mapSession by mutableStateOf(false)
    val backgroundAllowed get() = if (mapSession) mapBackground else background
    var background by mutableStateOf(false)
    var vehicle by mutableStateOf(false)
        private set
    var deadline by mutableLongStateOf(0L)
    var resumed by mutableStateOf(false)
    var prompt by mutableStateOf("")
    private val sequence = CompatSequence()
    private val handler = Handler(Looper.getMainLooper())
    private val expire = Runnable { clear() }
    private var session: MediaSession? = null
    private var lastSlot = -1
    private var lastAt = 0L
    fun clear() {
        handler.removeCallbacks(expire)
        sequence.clear()
        prompt = ""
    }

    fun pausePhone() {
        resumed = false
        if (!vehicle || !backgroundAllowed) stop()
    }

    private fun stop() {
        vehicle = false
        mapSession = false
        val old = session
        session = null
        old?.release()
        clear()
        lastSlot = -1
    }

    private fun allowed(ctx: Context): Boolean {
        if (!enabled || (!resumed && !(vehicle && backgroundAllowed)) || ParkedMirror.active.value != null ||
            !RemoteKeys.prefs(ctx).getBoolean("rallyOdo", true)) return false
        if (mapSession) return vehicle && DashSwitches.mapInputAllowed()
        if (vehicle && (AppHost.state.value.phase != ConnectionPhase.PROJECTING ||
            AppHost.dashScreen.value != DashScreen.RALLY || AppHost.state.value.showSettings)) return false
        return if (AppHost.state.value.showSettings) resumed && RemoteKeys.testing && RemoteKeys.waiting < 0
            else DashSwitches.rallyInputAllowed() && DashSwitches.menu.value.selected == null
    }

    private fun input(ctx: Context, slot: Int, source: String, identified: Boolean = false) {
        if (!allowed(ctx) || !allowMediaInput(identified, slot, RemoteKeys.prefs(ctx).getBoolean("allowAnonymous", false))) { clear(); return }
        val now = SystemClock.elapsedRealtime()
        if (lastSlot == slot && now - lastAt < 150) return
        lastSlot = slot
        lastAt = now
        if (AppHost.state.value.showSettings && !RemoteKeys.rallyTest) {
            clear()
            RemoteKeys.received = "$source · ${RemoteKeys.buttons[slot]}"
            val action = mapMediaAction(slot, identified, RemoteKeys.demo.selected != null)
            if (action == null) {
                RemoteKeys.status = "送信元不明の再生操作は地図に反映しません"
                return
            }
            val (menu, result) = testMenu(RemoteKeys.demo, action)
            RemoteKeys.demo = menu
            RemoteKeys.status = "テスト　${result?.label ?: RemoteKeys.choices[action]}"
            return
        }
        if (mapSession) {
            val action = mapMediaAction(slot, identified, DashSwitches.menu.value.selected != null) ?: return
            RemoteKeys.dispatchMap(action)
            return
        }
        val result = sequence.press(slot, now)
        if (result == CompatResult.IGNORE) return
        val target = RemoteKeys.target(ctx)
        val message = when (result) {
            CompatResult.ASK -> "${target.label} をリセットしますか？"
            CompatResult.RESET -> "${target.label} リセット"
            CompatResult.CANCEL -> "取消"
            CompatResult.PLUS -> "ODO ＋0.01 km"
            CompatResult.MINUS -> "ODO −0.01 km"
            else -> return
        }
        if (result == CompatResult.ASK) {
            deadline = now + 3000L
            prompt = message
            handler.postDelayed(expire, 3001)
        } else clear()
        if (AppHost.state.value.showSettings) {
            RemoteKeys.received = "$source · ${RemoteKeys.buttons[slot]}"
            RemoteKeys.status = if (result == CompatResult.ASK) "" else "テスト　$message"
            return
        }
        IdleVideos.interrupt()
        when (result) {
            CompatResult.PLUS -> RallyHost.adjustOdo(RallyTripMeter.ADJUST_STEP_M)
            CompatResult.MINUS -> RallyHost.adjustOdo(-RallyTripMeter.ADJUST_STEP_M)
            CompatResult.RESET -> RallyHost.resetDistance(target)
            else -> Unit
        }
    }

    fun handle(ctx: Context, event: KeyEvent): Boolean {
        if (!allowed(ctx) || isIntercom(event.device?.name)) return false
        val slot = when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_MEDIA_NEXT -> 0
            KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_MEDIA_PREVIOUS -> 2
            KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_HEADSETHOOK -> 1
            else -> return false
        }
        val device = event.device
        val known = device != null && !device.isVirtual &&
            RemoteKeys.buttons.indices.any { RemoteKeys.prefs(ctx).getString("key$it", null) == device.descriptor + "/" + event.keyCode }
        // Identified events are routed through the usual independent button mapping.
        if (known) return RemoteKeys.handle(ctx, event)
        if (!allowMediaInput(false, slot, RemoteKeys.prefs(ctx).getBoolean("allowAnonymous", false))) return false
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) input(ctx, slot, "キー", false)
        return true
    }

    private fun start(ctx: Context) {
        val owner = MediaSession(ctx, "KoveDash Rally")
        session = owner
        fun dispatch(slot: Int) {
            handler.post { if (session === owner && !(mapSession && slot == 1)) input(ctx, slot, "メディア") }
        }
        owner.setCallback(object : MediaSession.Callback() {
            @Suppress("DEPRECATION")
            override fun onMediaButtonEvent(mediaButtonIntent: Intent): Boolean {
                val event = mediaButtonIntent.getParcelableExtra<KeyEvent>(Intent.EXTRA_KEY_EVENT)
                return session === owner && event != null && handle(ctx, event)
            }
            override fun onPlay() = dispatch(1)
            override fun onPause() = dispatch(1)
            override fun onSkipToNext() = dispatch(0)
            override fun onSkipToPrevious() = dispatch(2)
        }, handler)
        owner.setPlaybackToRemote(object : VolumeProvider(VolumeProvider.VOLUME_CONTROL_RELATIVE, 100, 50) {
            override fun onAdjustVolume(direction: Int) {
                when (direction) {
                    AudioManager.ADJUST_RAISE -> dispatch(0)
                    AudioManager.ADJUST_LOWER -> dispatch(2)
                }
            }
        })
        val skips = PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS
        owner.setPlaybackState(PlaybackState.Builder()
            .setActions(if (mapSession) skips else skips or PlaybackState.ACTION_PLAY or
                PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE)
            .setState(PlaybackState.STATE_PAUSED, 0, 0f).build())
        owner.isActive = true
    }

    @Composable
    fun Attach(onMeter: Boolean = false) {
        val ctx = LocalContext.current.applicationContext
        val state by AppHost.state.collectAsState()
        val screen by AppHost.dashScreen.collectAsState()
        val mirror by ParkedMirror.active.collectAsState()
        val guidance by IdleVideos.guidance.collectAsState()
        val route by com.kovedash.app.nav.Navigator.activeRoute.collectAsState()
        val progress by com.kovedash.app.nav.Navigator.gpxProgress.collectAsState()
        val test = state.showSettings && RemoteKeys.testing && RemoteKeys.waiting < 0
        val live = !state.showSettings && rallySourceAllowed(PhoneRally.active, PhoneRally.confirming,
            state.phase == ConnectionPhase.PROJECTING, screen == DashScreen.RALLY, state.errorMessage != null) &&
            !guidance && route == null && progress?.offCourse != true && !state.needsPassword
        val car = vehicleRemoteActive(enabled, state.phase == ConnectionPhase.PROJECTING,
            screen == DashScreen.RALLY, !live || mirror != null, resumed, background)
        val map = enabled && screen != DashScreen.RALLY && state.phase == ConnectionPhase.PROJECTING &&
            (resumed || mapBackground) && !state.showSettings && !state.needsPassword &&
            !PhoneRally.active && mirror == null && GoogleMapDisplay.destination == null &&
            state.errorMessage == null && progress?.offCourse != true
        val phone = enabled && resumed && mirror == null && (test || (PhoneRally.active && live))
        if (if (onMeter) car || map else phone) {
            DisposableEffect(test, onMeter, PhoneRally.active, map, RemoteKeys.rallyTest) {
                stop()
                vehicle = onMeter
                mapSession = onMeter && map
                runCatching { start(ctx) }.onFailure {
                    session?.release()
                    session = null
                    android.util.Log.w("KoveDash", "Media session unavailable", it)
                }
                val owner = session
                onDispose { if (session === owner && vehicle == onMeter) stop() }
            }
        }
    }
}
