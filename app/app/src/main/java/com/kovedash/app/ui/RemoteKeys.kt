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
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.kovedash.app.ui.theme.AppColors
import com.kovedash.app.AppHost
import com.kovedash.app.rally.DistanceTarget
import com.kovedash.app.rally.RallyHost
import com.kovedash.app.rally.RallyTripMeter
import com.kovedash.app.service.ConnectionPhase

internal object RemoteKeys {
    val buttons = listOf("＋ / 拡大", "中央 / 決定", "－ / 縮小", "追加1", "追加2", "追加3")
    val choices = listOf("メニュー ▲", "メニュー・決定", "メニュー ▼", "戻る") +
        MenuAction.entries.map { it.label } + "何もしない"
    private val keys = remoteSwitches
    private val accepted = setOf(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN,
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE,
        KeyEvent.KEYCODE_MEDIA_NEXT, KeyEvent.KEYCODE_MEDIA_PREVIOUS, KeyEvent.KEYCODE_HEADSETHOOK,
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_CENTER,
        KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B,
        KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_ENTER,
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_ESCAPE,
        KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_CAMERA, KeyEvent.KEYCODE_MEDIA_STOP,
        KeyEvent.KEYCODE_PAGE_UP, KeyEvent.KEYCODE_PAGE_DOWN) +
        (KeyEvent.KEYCODE_BUTTON_1..KeyEvent.KEYCODE_BUTTON_16) +
        (KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F12)
    private val playback = setOf(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY,
        KeyEvent.KEYCODE_MEDIA_PAUSE)
    var waiting by mutableStateOf(-1)
    var status by mutableStateOf("")
    var revision by mutableStateOf(0)
    var rallyTest by mutableStateOf(false)
    var testing by mutableStateOf(false)
    var demo by mutableStateOf(SwitchMenu())
    var received by mutableStateOf("")
    private var count = 0
    private val held = mutableMapOf<Pair<Int, Int>, RemotePress?>()
    fun cancel() {
        held.clear()
        waiting = -1
        demo = SwitchMenu()
    }

    fun prefs(ctx: Context) = ctx.getSharedPreferences("bt13", Context.MODE_PRIVATE)

    fun shortAction(ctx: Context, slot: Int, test: Boolean): Int {
        val map = if (test) !rallyTest else AppHost.dashScreen.value != com.kovedash.app.DashScreen.RALLY
        val open = (if (test) demo else DashSwitches.menu.value).selected != null
        return prefs(ctx).getInt("action$slot", defaultRemoteAction(slot, map, open))
    }

    fun dispatchMap(action: Int) {
        if (action !in 0 until noRemoteAction()) return
        DashSwitches.press(keys.getOrElse(action) { SwitchKey.SET },
            MenuAction.entries.getOrNull(action - keys.size))
    }

    private fun execute(press: RemotePress, action: Int, long: Boolean) {
        val state = AppHost.state.value
        if (action !in 0 until noRemoteAction()) {
            if (state.showSettings && testing) status = "テスト　何もしない"
            return
        }
        if (state.showSettings && testing) {
            val (next, result) = testMenu(demo, action)
            demo = next
            val kind = if (long) "長押し" else "短押し"
            status = "${buttons[press.slot]} $kind → ${result?.label ?: choices[action]}"
        } else if (!press.testing && !state.showSettings && state.phase == ConnectionPhase.PROJECTING &&
            !state.needsPassword && DashSwitches.learning.value == null) {
            DashSwitches.press(keys.getOrElse(action) { SwitchKey.SET },
                MenuAction.entries.getOrNull(action - keys.size))
        }
    }

    fun target(ctx: Context) = DistanceTarget.entries.firstOrNull {
        it.name == prefs(ctx).getString("resetTarget", null)
    } ?: DistanceTarget.ODO

    private fun finishRally(ctx: Context, press: RemotePress, event: KeyEvent) {
        val test = testing && AppHost.state.value.showSettings
        val allowed = if (test) rallyTest else DashSwitches.rallyInputAllowed()
        val menuOpen = (if (test) demo else DashSwitches.menu.value).selected != null
        val cmd = press.rallyCommand(event.eventTime, event.isCanceled, test, allowed, menuOpen) ?: return
        val key = when (cmd) {
            RallyCommand.UP -> SwitchKey.UP
            RallyCommand.DOWN -> SwitchKey.DOWN
            RallyCommand.SET -> SwitchKey.SET
            RallyCommand.BACK -> SwitchKey.BACK
            else -> null
        }
        if (test) {
            status = when (cmd) {
                RallyCommand.PLUS -> "テスト　ODO ＋0.01 km"
                RallyCommand.MINUS -> "テスト　ODO −0.01 km"
                RallyCommand.RESET -> "テスト　${target(ctx).label} リセット（実距離は変更なし）"
                else -> {
                    val (next, result) = demo.press(checkNotNull(key), true)
                    demo = next
                    "テスト　${result?.label ?: key.label}"
                }
            }
            return
        }
        when (cmd) {
            RallyCommand.PLUS -> RallyHost.adjustOdo(RallyTripMeter.ADJUST_STEP_M)
            RallyCommand.MINUS -> RallyHost.adjustOdo(-RallyTripMeter.ADJUST_STEP_M)
            RallyCommand.RESET -> RallyHost.resetDistance(target(ctx))
            else -> if (!PhoneRally.active) DashSwitches.press(checkNotNull(key))
        }
    }

    fun handle(ctx: Context, e: KeyEvent): Boolean {
        val id = e.deviceId to e.keyCode
        if (e.action == KeyEvent.ACTION_UP) {
            if (!held.containsKey(id)) return false
            val press = held.remove(id) ?: return true
            if (press.down == e.downTime) {
                if (press.rally) {
                    finishRally(ctx, press, e)
                    return true
                }
                press.finish(e.eventTime, e.isCanceled, testing)?.let {
                    execute(press, it, e.eventTime - press.down >= HOLD_MS)
                }
            }
            return true
        }
        if (e.action != KeyEvent.ACTION_DOWN) return false
        if (e.repeatCount > 0) return held.containsKey(id)
        held.remove(id)
        val device = e.device ?: return false
        if (isIntercom(device.name)) return false
        // Older Android has no public isExternal flag. Accept that device only in
        // explicit learning or after registration, never based on a product name.
        val known = buttons.indices.any { prefs(ctx).getString("key$it", null)?.startsWith(device.descriptor + "/") == true }
        val learning = AppHost.state.value.showSettings && testing && waiting >= 0
        val external = !device.isVirtual && (if (Build.VERSION.SDK_INT >= 29) device.isExternal else known || learning)
        val state = AppHost.state.value
        if (state.showSettings && testing && e.keyCode in accepted) {
            val source = if (external) device.name else "外部機器として識別不可"
            received = "#${++count}  $source · ${KeyEvent.keyCodeToString(e.keyCode)}"
        }
        if (!external) return false
        if (e.keyCode !in accepted || DashSwitches.learning.value != null) return false
        val p = prefs(ctx)
        val signal = device.descriptor + "/" + e.keyCode
        // Some remotes alternate PLAY and PAUSE instead of sending PLAY_PAUSE.
        fun registered(i: Int) = p.getString("key$i", null)
        val slot = buttons.indices.firstOrNull { registered(it) == signal }
            ?: if (e.keyCode in playback) buttons.indices.firstOrNull { i ->
                playback.any { code -> registered(i) == device.descriptor + "/" + code }
            } else null
        val label = device.name + " · " + KeyEvent.keyCodeToString(e.keyCode).removePrefix("KEYCODE_")
        if (state.showSettings && testing && waiting >= 0) {
            val target = waiting
            waiting = -1
            if (slot != null && slot != target) {
                status = "「${buttons[slot]}」に登録済みです。先に解除してください。"
            } else {
                p.edit().putString("key$target", signal).putString("label$target", label).apply()
                revision++
                status = "「${buttons[target]}」に登録しました"
            }
            held[id] = null
        } else {
            if (slot == null) return false
            if (state.showSettings) {
                if (!testing) return false
            } else {
                if (PhoneRally.active) {
                    if (!p.getBoolean("rallyOdo", true) || !DashSwitches.rallyInputAllowed()) return false
                } else if (state.phase != ConnectionPhase.PROJECTING || state.needsPassword) return false
                IdleVideos.interrupt()
            }
            val rally = if (state.showSettings) rallyTest else DashSwitches.rallyInputAllowed()
            if (rally && p.getBoolean("rallyOdo", true) && slot in 0..2) {
                val menu = if (state.showSettings) demo else DashSwitches.menu.value
                held[id] = RemotePress(slot, e.downTime, state.showSettings, slot, -1,
                    rally = true, menuOpen = menu.selected != null)
                return true
            }
            val press = RemotePress(slot, e.downTime, state.showSettings, shortAction(ctx, slot, state.showSettings),
                p.getInt("long$slot", -1))
            if (press.long < 0) {
                held[id] = null
                execute(press, press.short, false)
            } else {
                held[id] = press
            }
        }
        return true
    }
}

@Composable
internal fun RemoteSettings() {
    // The phone settings sheet is white even when the projected dash uses a dark theme.
    val colors = remember {
        lightColorScheme(
            primary = AppColors.BluePressed,
            surface = AppColors.Surface,
            onSurface = AppColors.Ink,
            onSurfaceVariant = AppColors.Ink2,
            outline = AppColors.Ink2,
        )
    }
    MaterialTheme(colorScheme = colors) {
        CompositionLocalProvider(LocalContentColor provides AppColors.Ink) {
            ProvideTextStyle(MaterialTheme.typography.bodyLarge.copy(
                color = androidx.compose.ui.graphics.Color.Unspecified,
                fontSize = 16.sp,
                lineHeight = 24.sp,
            )) { RemoteAssignments() }
        }
    }
}

@Composable
private fun RemoteAssignments() {
    val ctx = LocalContext.current
    val r = RemoteKeys
    val p = r.prefs(ctx)
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { open = !open }) {
            Text(if (open) "割り当てを閉じる" else "ボタン割り当て")
        }
        if (!open) return@Column
        DisposableEffect(Unit) {
            r.testing = true
            onDispose {
                r.testing = false
                r.rallyTest = false
                r.cancel()
                r.status = ""
                r.received = ""
            }
        }
        LaunchedEffect(r.waiting) {
            if (r.waiting >= 0) {
                kotlinx.coroutines.delay(12000)
                r.waiting = -1
                r.status = "未受信。Bluetooth接続を確認してください。Androidが処理するキーは登録できません。"
            }
        }
        Text("メーカー指定なし。スマホとペアリングして、登録をタップし実物のボタンを押します。最大6ボタンの短押し・長押しを個別に学習できます。Androidが通知しない信号は登録できません。設定中は受信テストになります。")
        var rallyEnabled by remember { mutableStateOf(p.getBoolean("rallyOdo", true)) }
        var target by remember { mutableStateOf(r.target(ctx)) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("ラリー画面でODO補正", Modifier.weight(1f), fontWeight = FontWeight.Bold)
            Switch(checked = rallyEnabled, onCheckedChange = {
                r.cancel()
                r.status = ""
                r.rallyTest = false
                if (!it) {
                    CompatRemote.enabled = false
                    p.edit().putBoolean("compat", false).apply()
                }
                rallyEnabled = it
                p.edit().putBoolean("rallyOdo", it).apply()
            })
        }
        if (rallyEnabled) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("メディアキー互換モード（任意）", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                Switch(checked = CompatRemote.enabled, onCheckedChange = {
                    r.cancel()
                    r.status = ""
                    r.received = ""
                    CompatRemote.enabled = it
                    r.rallyTest = it
                    p.edit().putBoolean("compat", it).apply()
                })
            }
            if (CompatRemote.enabled) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("車両ラリー表示中は他アプリ使用時も受信", Modifier.weight(1f))
                    Switch(checked = CompatRemote.background, onCheckedChange = {
                        CompatRemote.background = it
                        p.edit().putBoolean("background", it).apply()
                    })
                }
                var anonymous by remember { mutableStateOf(p.getBoolean("allowAnonymous", false)) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("送信元不明の音量・曲送りも使用（非推奨）", Modifier.weight(1f))
                    Switch(checked = anonymous, onCheckedChange = {
                        anonymous = it; p.edit().putBoolean("allowAnonymous", it).apply()
                        CompatRemote.clear()
                    })
                }
                Text("通常は登録機器のみ。送信元不明の信号を許可すると、スマホや別のイヤホンの操作でもズーム／距離補正が起きる場合があります。送信元不明の中央操作は常に無効です。")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("車両の地図表示中も他アプリ使用時に受信", Modifier.weight(1f))
                    Switch(checked = CompatRemote.mapBackground, onCheckedChange = {
                        CompatRemote.mapBackground = it
                        p.edit().putBoolean("mapBackground", it).apply()
                    })
                }
                if (CompatRemote.background || CompatRemote.mapBackground) PrioritySettings()
                Text("＋／－でODOを10m補正。中央を短く押し、確認が出たら3秒以内に＋でリセット、－で取消。中央長押しは不要です。")
                ResetBanner()
            } else {
                Text("＋／－でODOを10mずつ補正。中央短押しでメニューを開き、＋／－で選択、中央で決定、長押しで戻ります。")
                Text("メニューを閉じて中央を2秒以上押して離すと、選択した距離をリセットします。経過時間は残ります。")
            }
            Text("リセット対象")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                DistanceTarget.entries.forEach { item ->
                    TextButton(onClick = {
                        r.cancel()
                        r.status = ""
                        CompatRemote.clear()
                        target = item
                        p.edit().putString("resetTarget", item.name).apply()
                    }) { Text((if (item == target) "● " else "○ ") + item.label) }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("ラリー操作テスト（距離は変更しません）", Modifier.weight(1f))
                Switch(checked = r.rallyTest, onCheckedChange = {
                    r.cancel()
                    r.status = ""
                    r.rallyTest = it
                })
            }
            if (CompatRemote.enabled) Text("登録ボタンを優先します。未登録メディアキーの互換動作は、送信元不明を許可した場合のみ固定です。")
            else Text("下の通常割り当ては地図画面とODO補正OFF時に使用します。")
        }
        if (CompatRemote.enabled) {
            Text("地図・ハイブリッドの登録ボタンは割当を優先。送信元不明を許可すると音量・曲送りのみ反応し、再生・一時停止は常に無視します。")
        } else Text("地図の初期設定は＋で拡大、－で縮小、中央でメニューです。メニュー中は＋／－で上下選択。変更済みの短押しは各ボタンの「初期設定に戻す」で復元できます。")
        Text("受信テスト（車両不要）　${r.received.ifEmpty { "未受信" }}")
        val selected = r.demo.selected
        if (selected != null) {
            MenuAction.entries.forEachIndexed { index, item ->
                Text((if (index == selected) "▶  " else "　 ") + item.label)
            }
        }
        if (!CompatRemote.enabled) Text("長押しを設定したボタンは、0.6秒以上押して離すと長押し、それより短ければ短押しです。中央が届かない場合は＋長押しに決定、－長押しに戻るを設定できます。")
        if (r.waiting >= 0) Text("「${r.buttons[r.waiting.coerceIn(0,r.buttons.lastIndex)]}」を押してください")
        else if (r.status.isNotEmpty()) Text(r.status, color = AppColors.BluePressed)
        key(r.revision) {
            r.buttons.forEachIndexed { i, name ->
                if (i >= 3) Text("追加ボタンは初期状態では操作なし。機能を選択してください。", color = AppColors.Ink2)
                val label = p.getString("label$i", null)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(name, Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    TextButton(onClick = {
                        r.rallyTest = false
                        DashSwitches.learn(null)
                        r.demo = SwitchMenu()
                        r.waiting = if (r.waiting == i) -1 else i
                        r.status = ""
                    }) { Text(if (r.waiting == i) "取消" else "登録") }
                    TextButton(enabled = label != null, onClick = {
                        p.edit().remove("key$i").remove("label$i").apply()
                        r.cancel()
                        r.status = ""
                        r.revision++
                    }) { Text("解除", color = if (label == null) AppColors.Ink2 else AppColors.BluePressed) }
                }
                Text(label ?: "未登録", color = AppColors.Ink2)
                for (long in listOf(false, true)) {
                    val pref = if (long) "long$i" else "action$i"
                    val index = p.getInt(pref, if (long) -1 else defaultRemoteAction(i))
                    val kind = if (long) "長押し" else "短押し"
                    var expanded by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("$kind　${r.choices.getOrNull(index) ?: "短押しと同じ"} ▾")
                        }
                        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            if (!long) DropdownMenuItem(text = { Text("初期設定に戻す") }, onClick = {
                                expanded = false
                                r.cancel()
                                p.edit().remove(pref).apply()
                                r.revision++
                            })
                            val first = if (long) -1 else 0
                            for (j in first..r.choices.lastIndex) {
                                DropdownMenuItem(text = { Text(r.choices.getOrNull(j) ?: "短押しと同じ") }, onClick = {
                                    expanded = false
                                    r.cancel()
                                    r.status = ""
                                    p.edit().putInt(pref, j).apply()
                                    r.revision++
                                })
                            }
                        }
                    }
                }
            }
        }
    }
}
