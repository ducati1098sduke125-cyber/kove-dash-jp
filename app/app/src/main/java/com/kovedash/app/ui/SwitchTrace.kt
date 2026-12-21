package com.kovedash.app.ui

/** A bounded, explicitly started trace. No raw payloads, text input, addresses or GPS. */
internal class SwitchTrace(private val clock: () -> Long) {
    private val rows = ArrayDeque<String>()
    private var start: Long? = null
    private var dropped = 0
    private var lastPhase = ""
    private val metadata = Regex(""""(msg_id|msg_type|msg_source|control_info|item|key_code|keycode|button|key|action)"\s*:\s*"?(-?\d{1,6})(?![.\d])""")
    val prompts = listOf("何も押さずに待機", "▲ を1回短押し", "▼ を1回短押し",
        "SET を1回短押し", "BACK を1回短押し", "何も押さずに待機")
    @Synchronized fun begin() {
        rows.clear()
        lastPhase = ""
        dropped = 0
        start = clock()
        log("START")
    }
    @Synchronized fun finish() {
        log("STOP")
        start = null
    }
    @Synchronized fun elapsed(): Long? {
        val time = start ?: return null
        val ms = clock() - time
        if (ms >= prompts.size * 5000L) {
            start = null
            return null
        }
        return ms
    }
    @Synchronized fun log(event: String) {
        val ms = elapsed() ?: return
        if (rows.size >= 1500) { rows.removeFirst(); dropped++ }
        rows.addLast("$ms\t${ms / 5000}\t$event")
    }
    @Synchronized fun phase(value: String) {
        if (value != lastPhase) {
            lastPhase = value
            log("STATE $value")
        }
    }
    fun packet(channel: String, bytes: ByteArray, length: Int = bytes.size) {
        if (elapsed() == null) return
        val text = String(bytes, 0, minOf(length, 1024), Charsets.UTF_8)
        val fields = metadata.findAll(text).take(12).joinToString(" ") {
            "${it.groupValues[1]}=${it.groupValues[2]}"
        }
        log("$channel len=$length $fields")
    }
    @Synchronized fun report() = buildString {
        appendLine("KoveDash switch trace / dropped=$dropped")
        prompts.forEachIndexed { index, prompt -> appendLine("$index $prompt") }
        appendLine("ms\tstep\tevent")
        rows.forEach { appendLine(it) }
    }
    @Synchronized fun summary() = "${rows.size}件　" +
        (rows.lastOrNull { "PROJECTION" in it }?.substringAfterLast('\t') ?: "")
}

internal val switchTrace = SwitchTrace { System.nanoTime() / 1_000_000L }
