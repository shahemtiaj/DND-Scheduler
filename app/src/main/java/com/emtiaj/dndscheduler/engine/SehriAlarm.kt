package com.emtiaj.dndscheduler.engine

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import java.time.LocalDate
import java.time.LocalTime

/**
 * Sehri alarm: one daily alarm in the phone's own Clock app, early enough for every
 * remaining day of Ramadan (Sehri ends a little earlier each day in spring).
 */
object SehriAlarm {
    val CHOICES = listOf(30, 45, 60, 90)

    /** The earliest Sehri end from tomorrow to the end of Ramadan, minus [before] minutes. Pure. */
    fun time(cfg: PrayerConfig, today: LocalDate, before: Int): LocalTime {
        var d = today.plusDays(1)
        var earliest = PrayerSilence.times(cfg, d).sehriEnd
        repeat(30) {
            d = d.plusDays(1)
            if (cfg.hijri(d).month != 9) return earliest.minusMinutes(before.toLong())
            val t = PrayerSilence.times(cfg, d).sehriEnd
            if (t.isBefore(earliest)) earliest = t
        }
        return earliest.minusMinutes(before.toLong())
    }

    /** Opens the Clock app with the alarm filled in. Returns false if no clock app takes it. */
    fun open(c: Context, at: LocalTime, label: String): Boolean {
        val i = Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, at.hour)
            .putExtra(AlarmClock.EXTRA_MINUTES, at.minute)
            .putExtra(AlarmClock.EXTRA_MESSAGE, label)
            .putExtra(AlarmClock.EXTRA_DAYS, arrayListOf(1, 2, 3, 4, 5, 6, 7))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { c.startActivity(i) }.isSuccess
    }
}
