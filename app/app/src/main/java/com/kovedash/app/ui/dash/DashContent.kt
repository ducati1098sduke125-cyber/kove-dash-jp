// Added by k-tetsuhiro for kove-dash-jp (2026): projected screen switch (map / rally).
package com.kovedash.app.ui.dash
import com.kovedash.app.navshare.turnLabel

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import com.kovedash.app.ui.*
import com.kovedash.app.nav.Navigator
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
    var opening by remember { mutableStateOf(firstProjection.also { firstProjection = false } && !AppHost.state.value.bikeProfile.experimental) }
    if (opening) {
        val fix by AppHost.gps.collectAsState()
        if ((fix?.speedMps ?: 0.0) < 1.0) {
            OpeningVideo(R.raw.opening_meter, 1280f / 640f, skippable = false) { opening = false }
            return
        }
        opening = false
    }
    CompatRemote.Attach(onMeter = true)
    val mirror by ParkedMirror.active.collectAsState()
    val screen by AppHost.dashScreen.collectAsState()
    val state by AppHost.state.collectAsState()
    val route by Navigator.activeRoute.collectAsState()
    val course by Navigator.gpxCourse.collectAsState()
    val progress by Navigator.gpxProgress.collectAsState()
    val menu by DashSwitches.menu.collectAsState()
    val guidance by IdleVideos.guidance.collectAsState()
    val isMap = screen == DashScreen.MAP
    val alert = state.errorMessage != null || progress?.offCourse == true ||
        state.phase != com.kovedash.app.service.ConnectionPhase.PROJECTING
    val ctx = LocalContext.current
    val enabled = remember(MapMusic.revision) { MapMusic.prefs(ctx).getBoolean("enabled", false) }
    val nav by Navigator.progress.collectAsState()
    val routeState by Navigator.routeStatus.collectAsState()
    val callout = routeState == com.kovedash.app.nav.RouteStatus.Rerouting ||
        (route != null && (nav?.distanceToManeuverMeters ?: 0.0) <= TURN_CALLOUT_M)
    val track = MapMusic.read(showMapTrack(enabled, state.notificationAccessGranted, isMap,
        mirror != null, alert || callout || guidance, menu.selected != null))
    val destination = GoogleMapDisplay.destination
    val googleTurn by com.kovedash.app.navshare.NavForwarder.latest.collectAsState()
    val external = screen != DashScreen.RALLY && mirror == null && route == null && course == null && !alert
    DisposableEffect(Unit) { onDispose { GoogleMapDisplay.stop() } }
    if (destination != null && !external) SideEffect { GoogleMapDisplay.stop() }
    Box(Modifier.fillMaxSize()) {
        when (screen) {
            DashScreen.MAP -> if (external && destination != null) {
                var tick by remember { mutableLongStateOf(0L) }
                LaunchedEffect(Unit) {
                    while (true) { tick++; kotlinx.coroutines.delay(33L) }
                }
                FrameKeepAlivePip(tick)
            } else NavMap(keepAlive = true, autoFollow = true)
            DashScreen.RALLY -> RallyScreen()
            DashScreen.HYBRID -> HybridMeter()
        }
        Box(Modifier.matchParentSize().zIndex(1f)) {
            val token = mirror
            if (token != null) {
                ParkedMirror.Content(token)
                if (ParkedMirror.portraitMap && isMap && !alert && guidance && state.notificationAccessGranted) {
                    googleTurn?.let { GoogleTurn(it.turnLabel(), Modifier.align(Alignment.TopStart)
                        .padding(start = 20.dp, top = 44.dp).width(350.dp)) }
                }
            }
            else {

                if (external && destination != null) {
                    GoogleMapLayer(destination, Modifier.matchParentSize().padding(
                        top = 44.dp, bottom = if (track == null) 60.dp else 92.dp))
                } else {
                    if (!state.bikeProfile.experimental) Box(Modifier.fillMaxSize().padding(end = if (screen == DashScreen.HYBRID) HYBRID_PANEL else 0.dp)) { IdleOverlay(screen) }
                }
                if (external && guidance && destination == null && menu.selected == null && state.notificationAccessGranted) {
                    googleTurn?.let { GoogleTurn(it.turnLabel(), Modifier.align(Alignment.TopCenter).padding(top = 44.dp, end = if (screen == DashScreen.HYBRID) HYBRID_PANEL else 0.dp)) }
                }
                if (track != null) {
                    val position = if (destination != null) Modifier.align(Alignment.BottomCenter).padding(bottom = 60.dp)
                        else Modifier.align(Alignment.TopCenter).padding(top = 44.dp)
                    MusicStrip(track, position.width(350.dp).height(30.dp).zIndex(1f))
                }
                com.kovedash.app.ui.SwitchOverlay()
            }
        }
    }
}
