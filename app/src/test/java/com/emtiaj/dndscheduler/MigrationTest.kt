package com.emtiaj.dndscheduler

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.emtiaj.dndscheduler.data.DndDatabase
import com.emtiaj.dndscheduler.data.LegacyDays
import com.emtiaj.dndscheduler.model.FocusMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.DayOfWeek

/**
 * Builds a database exactly like v1.0 left it (schema version 4, same identity
 * hash) and checks that v2 opens it and keeps every schedule.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class MigrationTest {

    @Test fun v1DatabaseUpgradesWithoutLosingSchedules() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        DndDatabase.resetForTests()
        val file = ctx.getDatabasePath(DndDatabase.NAME)
        file.parentFile?.mkdirs()
        file.delete()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE IF NOT EXISTS `dnd_schedules` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `startHour` INTEGER NOT NULL, `startMinute` INTEGER NOT NULL, `endHour` INTEGER NOT NULL, `endMinute` INTEGER NOT NULL, `days` TEXT NOT NULL, `isEnabled` INTEGER NOT NULL, `isDeleted` INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `dnd_usage` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `startTimeMillis` INTEGER NOT NULL, `endTimeMillis` INTEGER NOT NULL, `durationMillis` INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'ba08b414a468c91381a28a7541c92610')")
            // Calendar numbers: 1 = Sunday … 7 = Saturday
            db.execSQL("INSERT INTO dnd_schedules VALUES (1, 'Sleep', 23, 0, 7, 0, '1,2,3,4,5,6,7', 1, 0)")
            db.execSQL("INSERT INTO dnd_schedules VALUES (2, 'Office', 9, 30, 17, 0, '1,2,3,4,5', 0, 0)") // Sun–Thu
            db.execSQL("INSERT INTO dnd_schedules VALUES (3, 'Old', 1, 0, 2, 0, '7', 1, 1)")             // trashed
            db.execSQL("INSERT INTO dnd_usage VALUES (1, 1000, 61000, 60000)")
            db.version = 4
        }

        val room = DndDatabase.get(ctx)
        val all = room.dndDao().getAll()
        assertEquals(2, all.size)

        val sleep = all.first { it.name == "Sleep" }
        assertEquals(DayOfWeek.entries.toSet(), sleep.dayOfWeekSet)
        assertEquals(FocusMode.PRIORITY, sleep.focusMode)
        assertEquals("moon", sleep.icon)

        val office = all.first { it.name == "Office" }
        assertEquals(setOf(DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY), office.dayOfWeekSet)
        assertEquals(false, office.isEnabled)
        assertEquals(30, office.startMinute)
        assertEquals("work", office.icon)

        assertEquals(1, room.usageDao().getSince(0).size)
        DndDatabase.resetForTests()
    }

    @Test fun legacyDayParsing() {
        assertEquals("1,2,3,4,5,6,7", LegacyDays.toIso("1,2,3,4,5,6,7"))
        assertEquals("6", LegacyDays.toIso("7"))           // Saturday
        assertEquals("7", LegacyDays.toIso("1"))           // Sunday
        assertEquals("1,5", LegacyDays.toIso("Mon, Fri"))
        assertEquals("1,2,3,4,5,6,7", LegacyDays.toIso(""))
        assertEquals("6,7", LegacyDays.toIso("0,6"))       // zero-based: Sun, Sat
    }
}
