package com.emtiaj.dndscheduler.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.emtiaj.dndscheduler.model.DndSchedule
import com.emtiaj.dndscheduler.model.DndUsage
import com.emtiaj.dndscheduler.model.ReliabilityEvent
import kotlinx.coroutines.flow.Flow

@Dao
interface DndDao {
    @Query("SELECT * FROM dnd_schedules WHERE isDeleted = 0 ORDER BY startHour, startMinute")
    fun observeAll(): Flow<List<DndSchedule>>

    @Query("SELECT * FROM dnd_schedules WHERE isDeleted = 0 ORDER BY startHour, startMinute")
    suspend fun getAll(): List<DndSchedule>

    @Query("SELECT * FROM dnd_schedules WHERE id = :id")
    suspend fun getById(id: Long): DndSchedule?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(schedule: DndSchedule): Long

    @Update
    suspend fun update(schedule: DndSchedule)

    @Delete
    suspend fun delete(schedule: DndSchedule)

    @Query("UPDATE dnd_schedules SET isEnabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("UPDATE dnd_schedules SET isDeleted = :deleted WHERE id = :id")
    suspend fun setDeleted(id: Long, deleted: Boolean)

    @Query("UPDATE dnd_schedules SET skipUntil = :until WHERE id = :id")
    suspend fun setSkipUntil(id: Long, until: Long)

    @Query("DELETE FROM dnd_schedules WHERE isDeleted = 1")
    suspend fun purgeDeleted()
}

@Dao
interface DndUsageDao {
    @Insert
    suspend fun insert(usage: DndUsage)

    @Query("SELECT * FROM dnd_usage WHERE endTimeMillis >= :since ORDER BY startTimeMillis")
    fun observeSince(since: Long): Flow<List<DndUsage>>

    @Query("SELECT * FROM dnd_usage WHERE endTimeMillis >= :since ORDER BY startTimeMillis")
    suspend fun getSince(since: Long): List<DndUsage>

    @Query("DELETE FROM dnd_usage")
    suspend fun clear()

    @Query("DELETE FROM dnd_usage WHERE endTimeMillis < :before")
    suspend fun deleteOlderThan(before: Long)
}

@Dao
interface ReliabilityDao {
    @Insert
    suspend fun insert(e: ReliabilityEvent): Long

    @Query("SELECT * FROM reliability_log WHERE ranAt >= :since ORDER BY ranAt DESC")
    fun observeSince(since: Long): Flow<List<ReliabilityEvent>>

    @Query("SELECT * FROM reliability_log WHERE ranAt >= :since ORDER BY ranAt DESC")
    suspend fun getSince(since: Long): List<ReliabilityEvent>

    @Query("SELECT * FROM reliability_log ORDER BY ranAt DESC LIMIT 1")
    suspend fun latest(): ReliabilityEvent?

    @Query("DELETE FROM reliability_log WHERE ranAt < :before")
    suspend fun deleteOlderThan(before: Long)

    @Query("DELETE FROM reliability_log")
    suspend fun clear()
}

@Database(entities = [DndSchedule::class, DndUsage::class, ReliabilityEvent::class], version = 6, exportSchema = true)
abstract class DndDatabase : RoomDatabase() {
    abstract fun dndDao(): DndDao
    abstract fun usageDao(): DndUsageDao
    abstract fun reliabilityDao(): ReliabilityDao

    companion object {
        /** Same file name as v1.0 so existing schedules carry over. */
        const val NAME = "dnd_database"

        @Volatile private var instance: DndDatabase? = null

        fun get(context: Context): DndDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, DndDatabase::class.java, NAME)
                .addMigrations(MIGRATION_4_5, MIGRATION_5_6)
                // v1-v3 were never shipped; if one is found, start fresh instead of crashing
                .fallbackToDestructiveMigrationFrom(true, 1, 2, 3)
                .fallbackToDestructiveMigrationOnDowngrade(true)
                .build().also { instance = it }
        }

        /** Tests only: forget the cached instance so a fresh file can be opened. */
        @androidx.annotation.VisibleForTesting
        fun resetForTests() { instance?.close(); instance = null }

        /** 4.0: the reliability log. */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `reliability_log` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `plannedAt` INTEGER NOT NULL, `ranAt` INTEGER NOT NULL, `type` INTEGER NOT NULL, `label` TEXT NOT NULL, `trigger` TEXT NOT NULL, `detail` TEXT NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reliability_log_ranAt` ON `reliability_log` (`ranAt`)")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE dnd_schedules ADD COLUMN mode INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE dnd_schedules ADD COLUMN icon TEXT NOT NULL DEFAULT 'moon'")
                db.execSQL("ALTER TABLE dnd_schedules ADD COLUMN color INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE dnd_schedules ADD COLUMN skipUntil INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE dnd_usage ADD COLUMN label TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE dnd_usage ADD COLUMN kind INTEGER NOT NULL DEFAULT 3")
                // v1.0 kept trashed schedules around; v2 uses Undo instead.
                db.execSQL("DELETE FROM dnd_schedules WHERE isDeleted = 1")

                // Rewrite the day lists into ISO numbers (1 = Monday … 7 = Sunday)
                // and give each old schedule a fitting icon and colour.
                val rows = ArrayList<Triple<Long, String, String>>()
                db.query("SELECT id, days, name FROM dnd_schedules").use { c ->
                    while (c.moveToNext()) rows += Triple(c.getLong(0), c.getString(1) ?: "", c.getString(2) ?: "")
                }
                rows.forEachIndexed { i, (id, days, name) ->
                    val iso = LegacyDays.toIso(days)
                    val icon = LegacyDays.guessIcon(name)
                    db.execSQL(
                        "UPDATE dnd_schedules SET days = ?, icon = ?, color = ? WHERE id = ?",
                        arrayOf<Any>(iso, icon, i % 8, id),
                    )
                }
            }
        }
    }
}

/** Converts v1.0 day strings. v1.0 stored java.util.Calendar numbers (1 = Sunday … 7 = Saturday). */
object LegacyDays {
    private val names = mapOf(
        "mon" to 1, "tue" to 2, "wed" to 3, "thu" to 4, "fri" to 5, "sat" to 6, "sun" to 7,
    )

    fun toIso(raw: String): String {
        val tokens = raw.split(',', ' ', ';', '|').map { it.trim() }.filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return DndSchedule.ALL_DAYS
        val numbers = tokens.mapNotNull { it.toIntOrNull() }
        val result = if (numbers.size == tokens.size) {
            val zeroBased = numbers.any { it == 0 }
            numbers.mapNotNull { n ->
                val cal = if (zeroBased) n + 1 else n           // 1 = Sunday
                if (cal !in 1..7) null else if (cal == 1) 7 else cal - 1
            }
        } else {
            tokens.mapNotNull { names[it.lowercase().take(3)] }
        }
        return if (result.isEmpty()) DndSchedule.ALL_DAYS else result.distinct().sorted().joinToString(",")
    }

    fun guessIcon(name: String): String {
        val n = name.lowercase()
        return when {
            listOf("sleep", "night", "bed", "ঘুম", "রাত").any { it in n } -> "moon"
            listOf("work", "office", "অফিস", "কাজ").any { it in n } -> "work"
            listOf("study", "class", "school", "পড়া", "ক্লাস").any { it in n } -> "book"
            listOf("prayer", "namaz", "salah", "নামাজ").any { it in n } -> "mosque"
            listOf("meeting", "মিটিং").any { it in n } -> "meeting"
            listOf("gym", "workout", "ব্যায়াম").any { it in n } -> "fitness"
            else -> "moon"
        }
    }
}
