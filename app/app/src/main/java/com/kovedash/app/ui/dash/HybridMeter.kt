package com.kovedash.app.ui.dash

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kovedash.app.rally.RallyHost
import com.kovedash.app.ui.theme.KoveColors
import java.util.Locale
import kotlin.math.roundToInt

internal val HYBRID_PANEL = 182.dp

@Composable
internal fun HybridMeter() {
    Row(Modifier.fillMaxSize().background(KoveColors.Void)) {
        Box(Modifier.weight(1f).fillMaxHeight()) { NavMap(keepAlive = true, autoFollow = true) }
        HybridReadout()
    }
}

@Composable
private fun HybridReadout() {
    val r by RallyHost.readout.collectAsState()
    val heading = r.capDeg?.let { "%03d°".format(Locale.US, it.roundToInt() % 360) } ?: "---°"
    Column(Modifier.width(HYBRID_PANEL).fillMaxHeight()
        .padding(top = 44.dp, bottom = 60.dp, end = 20.dp, start = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        HybridValue("ODO", "km", "%.2f".format(Locale.US, r.odoKm), KoveColors.MintBright)
        HybridValue(if (r.gpsOk) "CAP" else "GPS LOST", "", heading,
            if (r.capStale || !r.gpsOk) Color.LightGray else KoveColors.Yellow)
        HybridValue("PART", "km", "%.2f".format(Locale.US, r.partKm), KoveColors.HotWhite)
        HybridValue("ALT", "m", r.altitudeM?.takeIf { r.gpsOk }?.roundToInt()?.toString() ?: "--", KoveColors.HotWhite)
    }
}
