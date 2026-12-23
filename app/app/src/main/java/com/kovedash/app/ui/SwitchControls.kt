package com.kovedash.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kovedash.app.AppHost
import com.kovedash.app.nav.Navigator
import com.kovedash.app.service.ConnectionPhase
import com.kovedash.app.ui.theme.AppColors
import androidx.compose.ui.platform.LocalContext

@Composable
internal fun SwitchSettings() {
    val context = LocalContext.current
    val waiting by DashSwitches.learning.collectAsState()
    val codes by DashSwitches.bindings.collectAsState()
    val signal by DashSwitches.last.collectAsState()
    val diagnostic by DashSwitches.diagnostic.collectAsState()
    val feedback by DashSwitches.feedback.collectAsState()
    val state by AppHost.state.collectAsState()
    DisposableEffect(Unit) { onDispose { DashSwitches.learn(null) } }
    Column(Modifier.padding(horizontal = 16.dp)) {
        SwitchDiagnostic()
        Text("安全に駐車して「登録」をタップし、15秒以内に対応するボタンを短く押してください。同じ信号は新しい割り当てに移ります。", color = AppColors.Ink2, fontSize = 13.sp)
        Text("最終受信　$signal", color = AppColors.Ink)
        if (diagnostic.isNotEmpty()) Text(diagnostic, color = AppColors.Ink2, fontSize = 12.sp)
        Text(waiting?.let { "${it.label} を押してください" } ?: feedback, color = AppColors.Ink2)
        SwitchKey.entries.forEach { key ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(key.label, Modifier.width(60.dp), color = AppColors.Ink)
                Text(codes[key] ?: "未登録", Modifier.weight(1f), color = AppColors.Ink2)
                TextButton(onClick = { DashSwitches.learn(if (waiting == key) null else key) }) {
                    Text(if (waiting == key) "中止" else "登録")
                }
            }
        }
        TextButton(onClick = { DashSwitches.clear(context) }) { Text("割り当てを解除") }
        Text("メーター操作テスト（投影中のみ）", color = AppColors.Ink)
        Row {
            SwitchKey.entries.forEach { key ->
                TextButton(modifier = Modifier.weight(1f), onClick = { DashSwitches.press(key) },
                    enabled = waiting == null && state.phase == ConnectionPhase.PROJECTING) {
                    Text(key.label)
                }
            }
        }
    }
}

@Composable
internal fun SwitchOverlay() {
    val menu by DashSwitches.menu.collectAsState()
    val state by AppHost.state.collectAsState()
    val guidance by IdleVideos.guidance.collectAsState()
    val progress by Navigator.gpxProgress.collectAsState()
    val route by Navigator.activeRoute.collectAsState()
    DisposableEffect(Unit) { onDispose { DashSwitches.close() } }
    val question = CompatRemote.prompt
    if (question.isNotEmpty() && DashSwitches.rallyInputAllowed()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(question, color = Color.White, fontSize = 16.sp,
                modifier = Modifier.background(Color(0xED111820), RoundedCornerShape(10.dp)).padding(10.dp))
        }
        return
    }
    val selected = menu.selected ?: return
    if (state.phase != ConnectionPhase.PROJECTING || state.errorMessage != null ||
        progress?.offCourse == true || guidance || route != null) {
        SideEffect { DashSwitches.close() }
        return
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(Modifier.background(Color(0xED111820), RoundedCornerShape(10.dp)).padding(10.dp)) {
            MenuAction.entries.forEachIndexed { i, item ->
                Text((if (i == selected) "▶  " else "    ") + item.label,
                    color = if (i == selected) Color(0xFF56EECE) else Color.White,
                    fontSize = 16.sp, modifier = Modifier.padding(3.dp))
            }
        }
    }
}
