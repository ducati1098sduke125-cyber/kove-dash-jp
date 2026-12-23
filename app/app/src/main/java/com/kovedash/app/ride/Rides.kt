package com.kovedash.app.ride

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import com.kovedash.app.AppHost
import java.io.File
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

internal data class RideState(
    val active: Long? = null, val selected: Long? = null, val files: List<Long> = emptyList(),
    val meters: Double = 0.0, val count: Int = 0, val message: String = ""
)

internal object Rides {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private lateinit var dir: File
    private lateinit var app: Context
    private var path = RidePath()
    private var lastDraw = 0L
    private var started = 0L
    val state = MutableStateFlow(RideState())
    val line = MutableStateFlow<List<Sample>>(emptyList())

    fun init(context: Context) {
        if (::dir.isInitialized) return
        app = context.applicationContext
        dir = File(app.noBackupFilesDir, "rides")
        runOperation { refresh() }
        scope.launch {
            AppHost.gps.filterNotNull().collect { fix ->
                val id = state.value.active ?: return@collect
                val stamp = fix.elapsedMs ?: return@collect
                val now = SystemClock.elapsedRealtime()
                if (stamp < started || now - stamp !in 0L..5000L) return@collect
                try {
                    val sample = path.accept(fix) ?: return@collect
                    file(id).appendText(sample.encode())
                    state.value = state.value.copy(meters = path.meters, count = path.count)
                    if (path.count <= 2 || now - lastDraw >= 3000) {
                        lastDraw = now
                        line.value = path.snapshot()
                    }
                } catch (e: Exception) {
                    state.value = state.value.copy(active = null, message = "保存できないため記録を停止しました")
                    refresh()
                }
            }
        }
    }

    private fun file(id: Long) = File(dir, "$id.track")
    private fun refresh() {
        val ids = dir.listFiles().orEmpty().filter { it.extension == "track" && it.length() > 0 }
            .mapNotNull { it.nameWithoutExtension.toLongOrNull() }.sortedDescending()
        state.value = state.value.copy(files = ids)
    }

    private fun runOperation(block: () -> Unit) = scope.launch {
        try { block() } catch (e: Exception) {
            state.value = state.value.copy(message = "ログ操作に失敗しました。保存先をご確認ください。")
        }
    }

    fun start() = runOperation {
        if (state.value.active != null) return@runOperation
        check(dir.isDirectory || dir.mkdirs())
        var id = System.currentTimeMillis()
        while (file(id).exists()) id++
        started = SystemClock.elapsedRealtime()
        path = RidePath()
        line.value = emptyList()
        state.value = RideState(id, id, state.value.files)
    }

    fun stop() = runOperation {
        if (state.value.active == null) return@runOperation
        line.value = path.snapshot()
        val empty = path.count == 0
        state.value = state.value.copy(active = null, selected = if (empty) null else state.value.active,
            message = if (empty) "移動点がないため保存しませんでした" else "走行ログを保存しました")
        refresh()
    }

    fun select(id: Long?) = runOperation {
        if (state.value.active != null) return@runOperation
        val loaded = RidePath()
        if (id != null) file(id).useLines { rows -> rows.mapNotNull(Sample::parse).forEach(loaded::add) }
        path = loaded
        line.value = loaded.snapshot()
        state.value = state.value.copy(selected = id, count = path.count, meters = path.meters, message = "")
    }

    fun delete(id: Long) = runOperation {
        if (id == state.value.active) return@runOperation
        check(file(id).delete())
        if (state.value.selected == id) {
            path = RidePath()
            line.value = emptyList()
            state.value = RideState()
        }
        refresh()
    }

    fun export(id: Long, uri: Uri) = runOperation {
        file(id).useLines { rows ->
            checkNotNull(app.contentResolver.openOutputStream(uri, "wt")).bufferedWriter().use {
                writeGpx(rows.mapNotNull(Sample::parse), it)
            }
        }
        state.value = state.value.copy(message = "GPXを書き出しました")
    }
}
