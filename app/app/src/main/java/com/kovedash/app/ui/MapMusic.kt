package com.kovedash.app.ui

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kovedash.app.AppHost
import com.kovedash.app.navshare.NavNotificationListener
import com.kovedash.app.ui.theme.AppColors
import kotlinx.coroutines.*

internal object MapMusic {
    var revision by mutableIntStateOf(0)
    fun prefs(ctx: Context) = ctx.getSharedPreferences("mapMusic", Context.MODE_PRIVATE)

    private fun current(ctx: Context): MapTrack? {
        val listener = ComponentName(ctx, NavNotificationListener::class.java)
        val sessions = ctx.getSystemService(MediaSessionManager::class.java)
            .getActiveSessions(listener)
        return chooseTrack(sessions.mapNotNull { controller ->
            if (controller.packageName == ctx.packageName) return@mapNotNull null
            val state = controller.playbackState?.state
            if (state != PlaybackState.STATE_PLAYING && state != PlaybackState.STATE_PAUSED)
                return@mapNotNull null
            val data = controller.metadata ?: return@mapNotNull null
            fun field(key: String) = data.getText(key)?.toString()?.trim()?.take(160).orEmpty()
            val title = field(MediaMetadata.METADATA_KEY_TITLE)
                .ifBlank { field(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) }
            val artist = field(MediaMetadata.METADATA_KEY_ARTIST)
                .ifBlank { field(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) }
                .ifBlank { field(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE) }
            MapTrack(title, artist, state == PlaybackState.STATE_PLAYING)
        })
    }

    @Composable
    fun read(visible: Boolean): MapTrack? {
        val ctx = LocalContext.current.applicationContext
        if (!visible) return null
        val track by produceState<MapTrack?>(null, ctx) {
            while (isActive) {
                value = withContext(Dispatchers.IO) {
                    runCatching { current(ctx) }.getOrNull()
                }
                delay(2000)
            }
        }
        return track
    }
}

@Composable
internal fun MusicSettings(granted: Boolean) {
    val ctx = LocalContext.current
    val prefs = remember { MapMusic.prefs(ctx) }
    var on by remember { mutableStateOf(prefs.getBoolean("enabled", false)) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("地図に曲名とアーティストを表示", Modifier.weight(1f), color = AppColors.Ink)
            Switch(checked = on, onCheckedChange = {
                on = it
                prefs.edit().putBoolean("enabled", it).apply()
                MapMusic.revision++
            })
        }
        Text("通知へのアクセスを使います。対応アプリの再生情報のみ表示し、曲名は保存しません。設定は自動保存されます。",
            color = AppColors.Ink2, fontSize = 13.sp)
        if (on && !granted) TextButton(onClick = AppHost::openNotificationAccessSettings) {
            Text("通知へのアクセスを許可", color = AppColors.BluePressed)
        }
        if (on && granted) {
            val track = MapMusic.read(true)
            Text(track?.let { listOf(it.title, it.artist).filter(String::isNotBlank).joinToString(" / ") }
                ?: "再生情報を待っています", color = AppColors.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun MusicStrip(track: MapTrack, modifier: Modifier) {
    Row(modifier.background(Color(0xE5121F2C), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(if (track.playing) "▶" else "Ⅱ", color = Color(0xFF61ECCE), fontSize = 14.sp)
        Spacer(Modifier.width(7.dp))
        Text(track.title, Modifier.weight(1.5f), color = Color.White, fontSize = 14.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (track.artist.isNotBlank()) Text(track.artist, Modifier.weight(1f).padding(start = 8.dp),
            color = Color(0xFFCDD9E3), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
