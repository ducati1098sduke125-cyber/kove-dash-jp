// Added by k-tetsuhiro for kove-dash-jp (2026): projected screen switch (map / rally).
package com.kovedash.app.ui.dash

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.kovedash.app.project.ParkedMirror
import com.kovedash.app.R
import com.kovedash.app.ui.OpeningVideo
import com.kovedash.app.AppHost
import com.kovedash.app.DashScreen

// Each projection creates a new Presentation. Consume the opening even if it disconnects
// mid-playback or the bike is already moving on its first projection.
private var firstProjection = true

/**
 * What the dash projection renders, per [AppHost.dashScreen]. The map is dropped from
 * composition while the rally screen is up rather than kept rendering unseen; switching
 * back reloads its style, a moment of blank map, in exchange for not drawing Mapbox for
 * nothing on a long stage.
 */
@Composable
fun DashContent() {
    var opening by remember { mutableStateOf(firstProjection.also { firstProjection = false }) }
    if (opening) {
        val fix by AppHost.gps.collectAsState()
        if ((fix?.speedMps ?: 0.0) < 1.0) {
            OpeningVideo(R.raw.opening_meter, 1280f / 640f, skippable = false) { opening = false }
            return
        }
        opening = false
    }
    val mirror by ParkedMirror.active.collectAsState()
    val screen by AppHost.dashScreen.collectAsState()
    Box(Modifier.fillMaxSize()) {
        when (screen) {
            DashScreen.MAP -> NavMap(keepAlive = true, autoFollow = true)
            DashScreen.RALLY -> RallyScreen()
        }
        Box(Modifier.matchParentSize().zIndex(1f)) {
            val token = mirror
            if (token != null) ParkedMirror.Content(token)
            else {

                com.kovedash.app.ui.IdleOverlay(screen)
                com.kovedash.app.ui.SwitchOverlay()
            }
        }
    }
}
