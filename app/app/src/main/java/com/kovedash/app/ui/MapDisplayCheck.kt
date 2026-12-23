package com.kovedash.app.ui

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.kovedash.app.ui.theme.AppColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun MapDisplayCheck(destination: String = "") {
    val ctx = LocalContext.current.applicationContext
    var open by remember { mutableStateOf(false) }
    TextButton(onClick = { open = true }) { Text("横画面診断（車両不要）", color = AppColors.BluePressed) }
    if (!open) return
    var report by remember { mutableStateOf("起動可否を比較中…") }
    LaunchedEffect(destination) {
        report = withContext(Dispatchers.IO) {
            try { checkDisplays(ctx, destination) }
            catch (e: Exception) { "診断できませんでした（${e.javaClass.simpleName}）。Google マップのインストール状態を確認してください。" }
        }
    }
    AlertDialog(onDismissRequest = { open = false },
        containerColor = AppColors.Surface,
        titleContentColor = AppColors.Ink,
        textContentColor = AppColors.Ink,
        tonalElevation = 0.dp,
        title = { Text("横画面診断") },
        text = { Text(report, Modifier.verticalScroll(rememberScrollState()), color = AppColors.Ink) },
        confirmButton = { TextButton(onClick = { open = false }) { Text("閉じる", color = AppColors.BluePressed) } })
}

@Suppress("DEPRECATION")
private fun checkDisplays(ctx: Context, destination: String): String {
    if (Build.VERSION.SDK_INT < 29) return "事前判定にはAndroid 10以降が必要です。"
    val intent = mapsIntent(ctx, destination)
    val pm = ctx.packageManager
    val component = intent.resolveActivity(pm) ?: return "起動先が見つかりません。"
    val info = pm.getActivityInfo(component, 0)
    // Android 14–16 AOSP ActivityInfo.FLAG_ALLOW_EMBEDDED. Diagnostic hint only.
    val embedded = if (Build.VERSION.SDK_INT in 34..36) info.flags and Int.MIN_VALUE != 0 else null
    val dm = ctx.getSystemService(DisplayManager::class.java)
    val am = ctx.getSystemService(ActivityManager::class.java)
    val lines = mutableListOf<String>()
    fun probe(name: String, flags: Int? = null): LaunchCheck {
        var stage = "作成"
        return try {
            // No output surface, app launch, screen capture or vehicle connection.
            val vd = flags?.let { checkNotNull(dm.createVirtualDisplay("KoveDash check", 1280, 640, 160, null, it)) }
            try {
                stage = "判定"
                val id = if (vd == null) Display.DEFAULT_DISPLAY else vd.display.displayId
                val ok = am.isActivityStartAllowedOnDisplay(ctx, id, intent)
                val result = if (ok) LaunchCheck.YES else LaunchCheck.NO
                lines.add("$name　${result.label}")
                result
            } finally {
                vd?.release()
            }
        } catch (e: Exception) {
            lines.add("$name　$stage 失敗 ${e.javaClass.simpleName}")
            LaunchCheck.ERROR
        }
    }
    val own = DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY
    val presentation = DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION
    val shared = DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC
    val main = probe("スマホ")
    val original = probe("従来", own or presentation)
    val publicResult = probe("従来＋PUBLIC", own or presentation or shared)
    val plain = probe("PUBLIC＋OWN", shared or own)
    return buildString {
        appendLine("${Build.MANUFACTURER} ${Build.MODEL} / Android ${Build.VERSION.RELEASE}")
        appendLine(if (destination.isEmpty()) "地図起動" else "経路案内起動")
        appendLine("別画面機能 " + if (pm.hasSystemFeature(PackageManager.FEATURE_ACTIVITIES_ON_SECONDARY_DISPLAYS)) "あり" else "なし")
        if (embedded != null) appendLine("埋め込み許可 " + if (embedded) "あり" else "なし")
        appendLine(lines.joinToString("\n"))
        appendLine()
        appendLine(displayVerdict(main, original, publicResult, plain, embedded))
        append("\n診断ではアプリの起動や映像の転送は行いません。")
    }
}
