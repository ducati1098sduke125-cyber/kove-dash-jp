package com.kovedash.app.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import android.net.Uri
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.github.penfeizhou.animation.io.StreamReader
import com.github.penfeizhou.animation.webp.decode.ANMFChunk
import com.github.penfeizhou.animation.webp.decode.WebPParser
import com.github.penfeizhou.animation.webp.io.WebPReader
import com.kovedash.app.AppHost
import com.kovedash.app.R
import com.kovedash.app.nav.Navigator
import com.kovedash.app.service.LinkStatus
import com.kovedash.app.service.ConnectionPhase
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File
import java.util.UUID

internal object IdleVideos {
    val status = MutableStateFlow("待機中")
    val guidance = MutableStateFlow(false)
    val interaction = MutableStateFlow(0L)
    fun interrupt() { interaction.value = SystemClock.elapsedRealtimeNanos() }

    val defaults = listOf(R.raw.idle_8539, R.raw.idle_8540, R.raw.idle_8541,
        R.raw.idle_8542, R.raw.idle_8543).mapIndexed { i, id -> "idle_${8539+i}" to id }.toMap()
    fun size(ctx: Context) = sizeStep(prefs(ctx).getInt("size", DEFAULT_SIZE).toFloat())
    val revision = mutableIntStateOf(0)
    fun prefs(ctx: Context) = ctx.getSharedPreferences("idle", Context.MODE_PRIVATE)
    fun dir(ctx: Context) = File(ctx.filesDir, "idle")
    fun files(ctx: Context) = dir(ctx).listFiles().orEmpty().filter { it.extension == "webp" }
        .sortedBy { it.lastModified() }.map { it.name }

    fun importWebP(ctx: Context, uri: Uri) {
        val dir = dir(ctx).apply { mkdirs() }
        val temp = File.createTempFile("import", ".tmp", dir)
        try {
            requireNotNull(ctx.contentResolver.openInputStream(uri)).use { input ->
                temp.outputStream().use { output ->
                    val bytes = ByteArray(65536)
                    while (true) {
                        val count = input.read(bytes)
                        if (count < 0) break
                        output.write(bytes, 0, count)
                    }
                }
            }
            val header = ByteArray(30)
            temp.inputStream().use { java.io.DataInputStream(it).readFully(header) }
            require(String(header, 0, 4) == "RIFF" && String(header, 8, 8) == "WEBPVP8X")
            require((header[20].toInt() and 0x12) == 0x12)
            fun dimension(offset: Int) = 1 + (header[offset].toInt() and 255) +
                ((header[offset+1].toInt() and 255) shl 8) + ((header[offset+2].toInt() and 255) shl 16)
            require(dimension(24) <= 4096 && dimension(27) <= 4096)
            temp.inputStream().use { input ->
                val chunks = WebPParser.parse(WebPReader(StreamReader(input)))
                require(chunks.any { it is ANMFChunk })
            }
            check(temp.renameTo(File(dir, "${UUID.randomUUID()}.webp")))
        } finally { temp.delete() }
    }
}

@Composable
internal fun IdleOverlay(screen: com.kovedash.app.DashScreen) {
    val ctx = LocalContext.current
    val enabled = remember(IdleVideos.revision.intValue) {
        val prefs = IdleVideos.prefs(ctx)
        IdleVideos.defaults.keys.filter { prefs.getBoolean(it, true) }.toSet() + IdleVideos.files(ctx)
    }
    val limit = remember(IdleVideos.revision.intValue) {
        IdleVideos.prefs(ctx).getInt("limitKmh", DEFAULT_IDLE_KMH).coerceIn(0, MAX_IDLE_KMH)
    }
    val cycle = remember { IdleCycle() }
    var current by remember { mutableStateOf<String?>(null) }
    val fix by AppHost.gps.collectAsState()
    val state by AppHost.state.collectAsState()
    val route by Navigator.activeRoute.collectAsState()
    val preview by Navigator.preview.collectAsState()
    val progress by Navigator.gpxProgress.collectAsState()
    val guidance by IdleVideos.guidance.collectAsState()
    val interaction by IdleVideos.interaction.collectAsState()
    val rally by com.kovedash.app.rally.RallyHost.readout.collectAsState()
    val switchMenu by DashSwitches.menu.collectAsState()
    val reason = when {
        switchMenu.selected != null -> "メニュー操作中"
        screen == com.kovedash.app.DashScreen.RALLY && !rally.gpsOk -> "GPS LOST"
        guidance || route != null -> "ナビ案内中"
        preview != null -> "ルート確認中"
        progress?.offCourse == true -> "コース逸脱"
        state.phase == ConnectionPhase.ERROR || state.phase == ConnectionPhase.RECONNECTING ||
            state.errorMessage != null || state.needsPassword ||
            state.wifiLink == LinkStatus.FAILED || state.bleLink == LinkStatus.FAILED -> "接続警告"
        state.showSettings -> "設定中"
        enabled.isEmpty() -> "動画なし"
        else -> null
    }
    val blocked = reason != null
    fun stop() {
        current = null
        cycle.stop()
    }
    LaunchedEffect(interaction, reason, enabled, screen, limit) {
        stop()
        if (reason != null) IdleVideos.status.value = reason
        else {
            while (isActive) {
                val sample = AppHost.gps.value
                val age = sample?.elapsedMs?.let { SystemClock.elapsedRealtime() - it } ?: -1L
                current = cycle.tick(SystemClock.elapsedRealtime(), sample?.speedMps, age, false, enabled, limit)
                IdleVideos.status.value = when {
                    age !in 0L..3000L || sample?.speedMps == null -> "速度不明"
                    !withinIdleLimit(sample.speedMps, limit) -> "表示上限外（$limit km/h）"
                    current != null -> "再生中"
                    else -> "再生待機中（$limit km/h以下）"
                }
                delay(100)
            }
        }
    }
    if (!withinIdleLimit(fix?.speedMps, limit) || blocked) {
        SideEffect { stop() }
    } else current?.let { name ->
        key(name) { IdleSprite(name, IdleVideos.size(ctx), false, compact = fix?.speedMps != 0.0) { stop() } }
    }
}

@Composable
internal fun IdleSettings() {
    val ctx = LocalContext.current
    val prefs = remember { IdleVideos.prefs(ctx) }
    val scope = rememberCoroutineScope()
    var preview by remember { mutableStateOf(IdleVideos.defaults.keys.first()) }
    var percent by remember { mutableIntStateOf(IdleVideos.size(ctx)) }
    fun resize(value: Int) {
        percent = value
        prefs.edit().putInt("size", value).apply()
    }
    var busy by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            try {
                withContext(Dispatchers.IO) { IdleVideos.importWebP(ctx, uri) }
                IdleVideos.revision.intValue++
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Toast.makeText(ctx, "透過アニメーションWebPを選択してください", Toast.LENGTH_LONG).show()
            } finally { busy = false }
        }
    }
    val files = remember(IdleVideos.revision.intValue) { IdleVideos.files(ctx) }
    Column(Modifier.padding(horizontal = 16.dp)) {
        var limit by remember { mutableIntStateOf(prefs.getInt("limitKmh", DEFAULT_IDLE_KMH).coerceIn(0, MAX_IDLE_KMH)) }
        Text(if (limit == 0) "表示速度　停車時のみ" else "表示速度　0〜$limit km/h")
        Slider(value = limit.toFloat(), valueRange = 0f..MAX_IDLE_KMH.toFloat(), steps = MAX_IDLE_KMH - 1,
            onValueChange = {
                limit = kotlin.math.round(it).toInt()
                prefs.edit().putInt("limitKmh", limit).apply()
                IdleVideos.revision.intValue++
            })
        Text("設定速度以下が5秒続くと再生します。低速走行中は右下に縮小表示します。ミラーリングは停車時のみです。")
        Text("キャラクターの高さ　表示可能範囲の$percent%")
        Box(Modifier.fillMaxWidth().aspectRatio(2f).background(Color(0xff243144))) {
            Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().fillMaxHeight(44f / 320).background(Color.Black))
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(60f / 320).background(Color.Black))
            key(preview) { IdleSprite(preview, percent, true) {} }
        }
        Slider(value = percent.toFloat(), onValueChange = { resize(sizeStep(it)) },
            valueRange = 10f..100f, steps = 17)
        TextButton(onClick = { resize(DEFAULT_SIZE) }) { Text("初期値（50%）に戻す") }
        Text("変更は自動保存されます。追加素材は透過アニメーションWebPを選択してください。")
        (IdleVideos.defaults.keys.toList() + files).forEachIndexed { index, name ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                val standard = name in IdleVideos.defaults
                Text(if (standard) name else "追加 ${index - IdleVideos.defaults.size + 1}", Modifier.weight(1f))
                TextButton(onClick = { preview = name }) { Text("プレビュー") }
                if (standard) {
                    Switch(checked = prefs.getBoolean(name, true), onCheckedChange = {
                        prefs.edit().putBoolean(name, it).apply()
                        IdleVideos.revision.intValue++
                    })
                } else TextButton(onClick = {
                    if (File(IdleVideos.dir(ctx), name).delete()) {
                        if (preview == name) preview = IdleVideos.defaults.keys.first()
                        IdleVideos.revision.intValue++
                    }
                }) { Text("削除") }
            }
        }
        Row {
            TextButton(enabled = !busy, onClick = { picker.launch(arrayOf("image/webp")) }) {
                Text(if (busy) "追加中…" else "WebPを追加")
            }
            TextButton(onClick = {
                prefs.edit().apply { IdleVideos.defaults.keys.forEach { remove(it) } }.apply()
                IdleVideos.revision.intValue++
            }) { Text("標準素材を復元") }
        }
    }
}
