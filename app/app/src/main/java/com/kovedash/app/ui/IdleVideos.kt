package com.kovedash.app.ui

import android.content.Context
import android.media.MediaMetadataRetriever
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
import androidx.compose.ui.window.Dialog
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

    val defaults = listOf(R.raw.idle_01, R.raw.idle_02, R.raw.idle_03, R.raw.idle_04,
        R.raw.idle_05, R.raw.idle_06, R.raw.idle_07, R.raw.idle_08)
        .mapIndexed { i, id -> "idle_0${i+1}" to id }.toMap()
    val revision = mutableIntStateOf(0)
    fun prefs(ctx: Context) = ctx.getSharedPreferences("idle", Context.MODE_PRIVATE)
    fun dir(ctx: Context) = File(ctx.filesDir, "idle")
    fun files(ctx: Context) = dir(ctx).listFiles().orEmpty().filter { it.extension == "mp4" }
        .sortedBy { it.lastModified() }.map { it.name }

    fun importVideo(ctx: Context, uri: Uri) {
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
            val meta = MediaMetadataRetriever()
            try {
                meta.setDataSource(temp.path)
                require(meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes")
                require(meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)!!.toLong() > 0L)
            } finally { meta.release() }
            check(temp.renameTo(File(dir, "${UUID.randomUUID()}.mp4")))
        } finally { temp.delete() }
    }
}

@Composable
private fun IdleClip(name: String, preview: Boolean, done: () -> Unit) {
    val id = IdleVideos.defaults[name]
    val file = if (id == null) File(IdleVideos.dir(LocalContext.current), name) else null
    key(name) {
        if (id != null) IdleSprite(id, done)
        else OpeningVideo(0, 2f, preview, file, done)
    }
}

@Composable
internal fun IdleOverlay(screen: com.kovedash.app.DashScreen) {
    val ctx = LocalContext.current
    val enabled = remember(IdleVideos.revision.intValue) {
        val prefs = IdleVideos.prefs(ctx)
        IdleVideos.defaults.keys.filter { prefs.getBoolean(it, true) }.toSet() + IdleVideos.files(ctx)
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
    val reason = when {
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
    LaunchedEffect(interaction, reason, enabled, screen) {
        stop()
        if (reason != null) IdleVideos.status.value = reason
        else {
            while (isActive) {
                val sample = AppHost.gps.value
                val age = sample?.elapsedMs?.let { SystemClock.elapsedRealtime() - it } ?: -1L
                current = cycle.tick(SystemClock.elapsedRealtime(), sample?.speedMps, age, false, enabled)
                IdleVideos.status.value = when {
                    age !in 0L..3000L || sample?.speedMps == null -> "速度不明"
                    sample.speedMps != 0.0 -> "移動検出 (GPS)"
                    current != null -> "再生中"
                    else -> "停車待機中"
                }
                delay(100)
            }
        }
    }
    if (fix?.speedMps != 0.0 || blocked) {
        SideEffect { stop() }
    } else current?.let { IdleClip(it, false) { stop() } }
}

@Composable
internal fun IdleSettings() {
    val ctx = LocalContext.current
    val prefs = remember { IdleVideos.prefs(ctx) }
    val scope = rememberCoroutineScope()
    var preview by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            try {
                withContext(Dispatchers.IO) { IdleVideos.importVideo(ctx, uri) }
                IdleVideos.revision.intValue++
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Toast.makeText(ctx, "動画を追加できませんでした", Toast.LENGTH_LONG).show()
            } finally { busy = false }
        }
    }
    val files = remember(IdleVideos.revision.intValue) { IdleVideos.files(ctx) }
    Column(Modifier.padding(horizontal = 16.dp)) {
        Text("変更は自動保存されます。追加動画はMP4を選んでください。")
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
                    if (File(IdleVideos.dir(ctx), name).delete()) IdleVideos.revision.intValue++
                }) { Text("削除") }
            }
        }
        Row {
            TextButton(enabled = !busy, onClick = { picker.launch(arrayOf("video/mp4")) }) {
                Text(if (busy) "追加中…" else "動画を追加")
            }
            TextButton(onClick = {
                prefs.edit().clear().apply()
                IdleVideos.revision.intValue++
            }) { Text("標準動画を復元") }
        }
    }
    preview?.let { name ->
        Dialog(onDismissRequest = { preview = null }) {
            Box(Modifier.fillMaxWidth().aspectRatio(2f)) {
                IdleClip(name, true) { preview = null }
            }
        }
    }
}
