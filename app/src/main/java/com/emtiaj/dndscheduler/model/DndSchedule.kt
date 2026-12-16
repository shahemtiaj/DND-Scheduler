package com.emtiaj.dndscheduler.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.DayOfWeek

/**
 * A repeating quiet window. The table name and the first nine columns are the
 * same as v1.0 so existing users keep their schedules.
 *
 * [days] holds ISO day numbers (1 = Monday … 7 = Sunday), comma separated.
 */
@Entity(tableName = "dnd_schedules")
data class DndSchedule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
    val days: String = ALL_DAYS,
    val isEnabled: Boolean = true,
    val isDeleted: Boolean = false,
    @ColumnInfo(defaultValue = "1") val mode: Int = FocusMode.PRIORITY.id,
    @ColumnInfo(defaultValue = "moon") val icon: String = "moon",
    @ColumnInfo(defaultValue = "0") val color: Int = 0,
    /** Epoch millis. While now < skipUntil this schedule is ignored ("skip next"). */
    @ColumnInfo(defaultValue = "0") val skipUntil: Long = 0,
) {
    val startMinuteOfDay: Int get() = startHour * 60 + startMinute
    val endMinuteOfDay: Int get() = endHour * 60 + endMinute
    val crossesMidnight: Boolean get() = endMinuteOfDay <= startMinuteOfDay
    val focusMode: FocusMode get() = FocusMode.fromId(mode)
    val dayOfWeekSet: Set<DayOfWeek> get() = parseDays(days)

    /** Length in minutes. Equal start and end means a full 24 hours. */
    val durationMinutes: Int
        get() {
            val d = endMinuteOfDay - startMinuteOfDay
            return if (d <= 0) d + 24 * 60 else d
        }

    companion object {
        const val ALL_DAYS = "1,2,3,4,5,6,7"
        const val WEEKDAYS_BD = "7,1,2,3,4" // Sun-Thu, the Bangladesh work week
        const val WEEKDAYS_INTL = "1,2,3,4,5"

        fun parseDays(raw: String): Set<DayOfWeek> =
            raw.split(',').mapNotNull { it.trim().toIntOrNull() }
                .filter { it in 1..7 }
                .map { DayOfWeek.of(it) }
                .toSet()

        fun formatDays(days: Set<DayOfWeek>): String =
            days.map { it.value }.sorted().joinToString(",")
    }
}
