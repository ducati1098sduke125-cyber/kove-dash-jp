package com.kovedash.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kovedash.app.AppHost
import com.kovedash.app.ride.Rides
import com.kovedash.app.ui.theme.AppColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun rideDate(id: Long) = SimpleDateFormat("yyyy/MM/dd HH:mm:ss", Locale.JAPAN).format(Date(id))

@Composable
internal fun RideControls() {
    val state by Rides.state.collectAsState()
    val active = state.active != null
    var open by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Long?>(null) }
    var exportId by rememberSaveable { mutableStateOf<Long?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/gpx+xml")) { uri ->
        if (uri != null) exportId?.let { Rides.export(it, uri) }
        exportId = null
    }
    val km = "%.2f km".format(Locale.US, state.meters / 1000)
    val title = when {
        active -> "● 記録中  $km"
        state.selected != null -> "軌跡表示中  $km"
        else -> "走行ログ・軌跡"
    }
    TextButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
        Text(title, color = if (active) AppColors.Red else AppColors.BluePressed)
    }
    if (!open) return
    AlertDialog(onDismissRequest = { open = false }, containerColor = AppColors.Surface, tonalElevation = 0.dp,
        title = { Text("走行ログ", color = AppColors.Ink) },
        text = {
            LazyColumn(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    Text("移動中の位置・時刻・標高を端末内に保存します。アプリ終了時に記録は終了し、保存済みの点は残ります。", color = AppColors.Ink2, fontSize = 13.sp)
                    if (state.selected != null) {
                        Text("$title　${state.count}点", color = AppColors.Ink)
                        if (state.count < 2) Text("精度の良いGPSで移動を検出すると軌跡を描きます。", color = AppColors.Ink2)
                    }
                    if (state.message.isNotBlank()) Text(state.message, color = AppColors.Ink)
                    Button(onClick = {
                        if (active) Rides.stop() else {
                            AppHost.startGpsIfPermitted()
                            Rides.start()
                        }
                    }, colors = ButtonDefaults.buttonColors(containerColor = if (active) AppColors.Red else AppColors.BluePressed),
                        modifier = Modifier.fillMaxWidth()) {
                        Text(if (active) "停止して保存" else "新しい記録を開始", color = AppColors.Surface)
                    }
                    if (!active && state.selected != null) TextButton(onClick = { Rides.select(null) }) {
                        Text("軌跡を非表示", color = AppColors.BluePressed)
                    }
                    Text("保存済み　${state.files.size}件", color = AppColors.Ink2)
                }
                items(state.files, key = { it }) { id ->
                    Column {
                        HorizontalDivider(color = AppColors.Line)
                        Text(rideDate(id), color = AppColors.Ink)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(enabled = !active, onClick = { Rides.select(id); open = false }) {
                                Text(if (state.selected == id) "表示中" else "表示", color = if (active) AppColors.Ink3 else AppColors.BluePressed)
                            }
                            TextButton(onClick = { exportId = id; picker.launch("KoveDash-$id.gpx") }) {
                                Text("GPX保存", color = AppColors.BluePressed)
                            }
                            TextButton(onClick = { deleting = id }) { Text("削除", color = AppColors.Red) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { open = false }) { Text("閉じる", color = AppColors.BluePressed) } })
    deleting?.let { id ->
        AlertDialog(onDismissRequest = { deleting = null }, containerColor = AppColors.Surface,
            title = { Text("ログを削除しますか？", color = AppColors.Ink) },
            text = { Text(rideDate(id) + " の記録は元に戻せません。", color = AppColors.Ink) },
            confirmButton = { TextButton(onClick = { Rides.delete(id); deleting = null }) { Text("削除", color = AppColors.Red) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("取消", color = AppColors.BluePressed) } })
    }
}
