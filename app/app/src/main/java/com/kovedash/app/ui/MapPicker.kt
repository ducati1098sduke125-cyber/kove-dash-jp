package com.kovedash.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kovedash.app.AppHost
import com.kovedash.app.DashView
import com.kovedash.app.GSI_CATALOG
import com.kovedash.app.GsiTiles
import com.kovedash.app.ui.theme.AppColors

@Composable
internal fun MapPicker() {
    val selected by AppHost.dashView.collectAsState()
    val links = LocalUriHandler.current
    Column(Modifier.selectableGroup()) {
        DashView.entries.forEach { view ->
            val checked = view == selected
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .selectable(checked, role = Role.RadioButton, onClick = { AppHost.selectView(view) }),
                verticalAlignment = Alignment.CenterVertically) {
                RadioButton(checked, onClick = null, colors = RadioButtonDefaults.colors(
                    selectedColor = AppColors.BluePressed, unselectedColor = AppColors.Ink2))
                Spacer(Modifier.width(12.dp))
                Text(view.tiles?.let { "国土地理院　${it.title}" } ?: "Mapbox　${view.label}",
                    color = if (checked) AppColors.BluePressed else AppColors.Ink)
            }
        }
    }
    Text("スマホと車両の地図を同時に変更します。広域ではMapboxを表示します。航空写真はさらに拡大してください。検索・経路案内は従来どおりです。",
        color = AppColors.Ink2, fontSize = 13.sp)
    Text("出典：国土地理院（地理院タイル一覧）", color = AppColors.BluePressed,
        modifier = Modifier.clickable { links.openUri(GSI_CATALOG) }.padding(vertical = 10.dp))
    Text("航空写真の一部にGRUS画像（© Axelspace）を含みます。", color = AppColors.Ink2, fontSize = 12.sp)
}

@Composable
internal fun GsiCredit(tiles: GsiTiles, dash: Boolean, modifier: Modifier, wide: Boolean) {
    val links = LocalUriHandler.current
    val link = if (dash) Modifier else Modifier.clickable { links.openUri(GSI_CATALOG) }
    Text(if (wide) "Mapbox · 拡大で${tiles.title}" else "出典：国土地理院 · ${tiles.title}", color = Color.White,
        fontSize = 10.sp, lineHeight = 13.sp, maxLines = 1,
        modifier = modifier.then(link).background(Color(0xDF17202B), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp))
}
