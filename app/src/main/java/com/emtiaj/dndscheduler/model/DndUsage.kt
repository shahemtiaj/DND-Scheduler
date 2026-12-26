package com.emtiaj.dndscheduler.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** One finished quiet session, used for Insights. */
@Entity(tableName = "dnd_usage")
data class DndUsage(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val durationMillis: Long,
    @ColumnInfo(defaultValue = "") val label: String = "",
    /** 0 = schedule, 1 = quick focus, 2 = prayer, 3 = unknown/legacy */
    @ColumnInfo(defaultValue = "3") val kind: Int = KIND_LEGACY,
) {
    companion object {
        const val KIND_SCHEDULE = 0
        const val KIND_QUICK = 1
        const val KIND_PRAYER = 2
        const val KIND_LEGACY = 3
        const val KIND_TIMER = 4
        const val KIND_CALENDAR = 5
        const val KIND_CHARGING = 6
        const val KIND_DRIVING = 7
        const val KIND_SLEEP_WATCH = 8
        const val KIND_PLACE = 9
    }
}
