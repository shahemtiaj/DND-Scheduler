package com.emtiaj.dndscheduler.engine

import com.emtiaj.dndscheduler.data.Prefs
import java.time.Instant

/**
 * "+10 min" for a running prayer or schedule: extra minutes stored per window and added
 * to its end when the timeline is built. Only that one occurrence changes.
 */
object Extensions {
    const val MAX_MINUTES = 120

    fun key(w: QuietWindow): String = "${w.source}:${w.scheduleId ?: 0}:${w.start.epochSecond}"

    fun parse(s: String): Map<String, Int> = s.split(';').mapNotNull { part ->
        val i = part.lastIndexOf('=')
        if (i <= 0) null else part.substring(i + 1).toIntOrNull()?.let { part.substring(0, i) to it }
    }.toMap()

    fun encode(m: Map<String, Int>): String = m.entries.joinToString(";") { "${it.key}=${it.value}" }

    fun apply(windows: List<QuietWindow>, ext: Map<String, Int>): List<QuietWindow> {
        if (ext.isEmpty()) return windows
        return windows.map { w ->
            val add = ext[key(w)] ?: return@map w
            if (w.end == Instant.MAX) w else w.copy(end = w.end.plusSeconds(add * 60L))
        }
    }

    /** Old entries (windows that started more than two days ago) are dropped. */
    fun prune(prefs: Prefs, now: Instant) {
        val raw = prefs.extensions
        if (raw.isEmpty()) return
        val keep = parse(raw).filterKeys { k ->
            k.substringAfterLast(':').toLongOrNull()?.let { it > now.epochSecond - 2 * 86_400 } ?: false
        }
        val enc = encode(keep)
        if (enc != raw) prefs.extensions = enc
    }

    /** Adds [minutes] to the window that owns the end of [state]. Returns false if nothing can be extended. */
    fun add(prefs: Prefs, windows: List<QuietWindow>, state: FocusState, minutes: Int): Boolean {
        val end = state.until ?: return false
        val owner = windows.filter { it.end == end && it.source != QuietSource.QUICK && it.source != QuietSource.TIMER }
            .maxByOrNull { it.start } ?: return false
        val m = parse(prefs.extensions).toMutableMap()
        // The window's own start identifies it, so look up the key without the extension.
        val k = key(owner)
        val now = (m[k] ?: 0) + minutes
        if (now > MAX_MINUTES) return false
        m[k] = now
        prefs.extensions = encode(m)
        return true
    }
}
