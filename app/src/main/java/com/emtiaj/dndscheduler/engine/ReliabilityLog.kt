package com.emtiaj.dndscheduler.engine

import android.content.Context
import android.os.Build
import android.util.Log
import com.emtiaj.dndscheduler.R
import com.emtiaj.dndscheduler.data.DndDatabase
import com.emtiaj.dndscheduler.model.ReliabilityEvent
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Writes and reads the 14-day reliability log. */
class ReliabilityLog(private val context: Context) {
    private val dao get() = DndDatabase.get(context).reliabilityDao()

    suspend fun add(e: ReliabilityEvent) {
        try { dao.insert(e) } catch (ex: Exception) { Log.w("ReliabilityLog", "Can't write log", ex) }
    }

    suspend fun recent(days: Int = KEEP_DAYS): List<ReliabilityEvent> =
        dao.getSince(System.currentTimeMillis() - days * 86_400_000L)

    suspend fun purge() = dao.deleteOlderThan(System.currentTimeMillis() - KEEP_DAYS * 86_400_000L)

    companion object {
        const val KEEP_DAYS = 14

        /** Short plain-words name for an event type. */
        /**
         * Prayer names are logged in the language the app had at that moment. Show them in today's
         * language instead, so a Bangla log never mixes in "Isha" (old spellings are updated too).
         */
        fun displayLabel(ctx: Context, label: String): String {
            if (label.isBlank()) return label
            val ids = listOf(
                R.string.prayer_fajr, R.string.prayer_dhuhr, R.string.prayer_asr,
                R.string.prayer_maghrib, R.string.prayer_isha, R.string.prayer_jumuah, R.string.taraweeh,
                R.string.tahajjud, R.string.eid_fitr, R.string.eid_adha,
            )
            mapOf("যোহর" to 1, "এশা" to 4)[label]?.let { return ctx.getString(ids[it]) }
            for (loc in listOf(java.util.Locale.ENGLISH, java.util.Locale.forLanguageTag("bn"), java.util.Locale.forLanguageTag("zh-CN"))) {
                val conf = android.content.res.Configuration(ctx.resources.configuration).apply { setLocale(loc) }
                val res = ctx.createConfigurationContext(conf).resources
                ids.forEach { id -> if (res.getString(id) == label) return ctx.getString(id) }
            }
            return label
        }

        fun typeLabel(context: Context, type: Int): String = context.getString(
            when (type) {
                ReliabilityEvent.STARTED -> R.string.log_started
                ReliabilityEvent.ENDED -> R.string.log_ended
                ReliabilityEvent.FIXED -> R.string.log_fixed
                ReliabilityEvent.TURNED_OFF_BY_YOU -> R.string.log_turned_off_by_you
                ReliabilityEvent.ALREADY_ON -> R.string.log_already_on
                ReliabilityEvent.NO_ACCESS -> R.string.log_no_access
                ReliabilityEvent.MODE_DISABLED -> R.string.log_mode_disabled
                ReliabilityEvent.FALLBACK -> R.string.log_fallback
                ReliabilityEvent.FAILED -> R.string.log_failed
                else -> R.string.log_extended
            }
        )

        /** Numbers for the top of the log screen: changes on time out of all timed changes. */
        fun score(events: List<ReliabilityEvent>): Pair<Int, Int> {
            val timed = events.filter { it.type in ReliabilityEvent.TIMED && it.plannedAt > 0 }
            return timed.count { it.delaySeconds <= ReliabilityEvent.LATE_SECONDS } to timed.size
        }

        /** The whole log as plain English text, to send to the developer. Always English so it can be read. */
        fun report(context: Context, events: List<ReliabilityEvent>, health: List<HealthItem>): String {
            val fmt = DateTimeFormatter.ofPattern("EEE d MMM HH:mm:ss", Locale.ENGLISH).withZone(ZoneId.systemDefault())
            val sb = StringBuilder()
            sb.appendLine("DND Scheduler reliability report")
            sb.appendLine("App ${runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()} · ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            sb.appendLine("Created ${fmt.format(Instant.now())}")
            sb.appendLine()
            sb.appendLine("Setup")
            health.forEach { sb.appendLine("  [${if (it.ok) "x" else " "}] ${it.id}") }
            val (onTime, total) = score(events)
            sb.appendLine()
            sb.appendLine("On time: $onTime of $total planned changes (within 60 s)")
            sb.appendLine()
            events.sortedBy { it.ranAt }.forEach { e ->
                val type = when (e.type) {
                    ReliabilityEvent.STARTED -> "START"
                    ReliabilityEvent.ENDED -> "END"
                    ReliabilityEvent.FIXED -> "FIXED"
                    ReliabilityEvent.TURNED_OFF_BY_YOU -> "OFF BY USER"
                    ReliabilityEvent.ALREADY_ON -> "DND ALREADY ON"
                    ReliabilityEvent.NO_ACCESS -> "NO ACCESS"
                    ReliabilityEvent.MODE_DISABLED -> "MODE DISABLED"
                    ReliabilityEvent.FALLBACK -> "FALLBACK"
                    ReliabilityEvent.FAILED -> "FAILED"
                    else -> "OTHER"
                }
                val delay = if (e.plannedAt > 0) " delay ${e.delaySeconds}s" else ""
                val detail = if (e.detail.isNotEmpty()) " · ${e.detail}" else ""
                sb.appendLine("${fmt.format(Instant.ofEpochMilli(e.ranAt))}  $type  ${e.label}  (${e.trigger})$delay$detail")
            }
            return sb.toString()
        }

    }
}
