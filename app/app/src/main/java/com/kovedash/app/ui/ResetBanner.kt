package com.kovedash.app.ui

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
internal fun ResetBanner(modifier: Modifier = Modifier) {
    val question = CompatRemote.prompt
    if (question.isEmpty()) return
    val deadline = CompatRemote.deadline
    var remaining by remember(deadline) { mutableFloatStateOf(1f) }
    LaunchedEffect(deadline) {
        while (remaining > 0f) {
            remaining = ((deadline - SystemClock.elapsedRealtime()) / 3000f).coerceIn(0f, 1f)
            delay(50)
        }
    }
    val amber = Color(0xFFFFCE38)
    val shape = RoundedCornerShape(12.dp)
    Column(modifier.widthIn(max = 420.dp).background(Color(0xFF10151D), shape)
        .border(3.dp, amber, shape).padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(question, color = amber, fontWeight = FontWeight.Bold, fontSize = 22.sp)
        Spacer(Modifier.height(8.dp))
        Text("＋  決定       −  取消", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Box(Modifier.width(260.dp).height(6.dp).background(Color.DarkGray)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(remaining).background(amber))
        }
    }
}
