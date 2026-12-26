package com.emtiaj.dndscheduler.data

import android.content.Context
import com.emtiaj.dndscheduler.BuildConfig
import com.emtiaj.dndscheduler.model.DndSchedule
import org.json.JSONArray
import org.json.JSONObject

/**
 * Schedules and settings as one small JSON file, for a new phone or after a
 * reinstall. Usage history and live engine state are left out on purpose.
 */
object Backup {
    private const val FORMAT = "dnd-scheduler-backup"
    private const val VERSION = 1

    suspend fun export(context: Context): String {
        val schedules = DndDatabase.get(context).dndDao().getAll()
        val arr = JSONArray()
        schedules.forEach { s ->
            arr.put(JSONObject().apply {
                put("name", s.name); put("startHour", s.startHour); put("startMinute", s.startMinute)
                put("endHour", s.endHour); put("endMinute", s.endMinute); put("days", s.days)
                put("enabled", s.isEnabled); put("mode", s.mode); put("icon", s.icon); put("color", s.color)
            })
        }
        val settings = JSONObject()
        Prefs.get(context).exportAll().forEach { (k, v) ->
            // Typed so Int and Long survive the trip (JSON has one number type).
            when (v) {
                is Boolean -> settings.put(k, JSONObject().put("b", v))
                is Int -> settings.put(k, JSONObject().put("i", v))
                is Long -> settings.put(k, JSONObject().put("l", v))
                is Float -> settings.put(k, JSONObject().put("f", v.toDouble()))
                is String -> settings.put(k, JSONObject().put("s", v))
            }
        }
        return JSONObject().apply {
            put("format", FORMAT); put("version", VERSION)
            put("app", BuildConfig.VERSION_NAME); put("created", System.currentTimeMillis())
            put("schedules", arr); put("settings", settings)
            // 5.0: the prayer tracker, saved mosques, calendar and milestone choices.
            put("extra", JSONObject().apply { EXTRA_FILES.forEach { f -> put(f, dumpFile(context, f)) } })
        }.toString(2)
    }

    /** Replaces schedules and settings. Returns how many schedules came back, or -1 for a file that isn't a backup. */
    suspend fun import(context: Context, json: String): Int {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return -1
        if (root.optString("format") != FORMAT) return -1
        val arr = root.optJSONArray("schedules") ?: JSONArray()
        val list = (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            runCatching {
                DndSchedule(
                    name = o.getString("name"),
                    startHour = o.getInt("startHour").coerceIn(0, 23), startMinute = o.getInt("startMinute").coerceIn(0, 59),
                    endHour = o.getInt("endHour").coerceIn(0, 23), endMinute = o.getInt("endMinute").coerceIn(0, 59),
                    days = o.optString("days", DndSchedule.ALL_DAYS), isEnabled = o.optBoolean("enabled", true),
                    mode = o.optInt("mode", 1), icon = o.optString("icon", "moon"), color = o.optInt("color", 0),
                )
            }.getOrNull()
        }
        val dao = DndDatabase.get(context).dndDao()
        dao.getAll().forEach { dao.delete(it) }
        list.forEach { dao.insert(it) }

        val settings = root.optJSONObject("settings")
        if (settings != null) {
            val map = HashMap<String, Any?>()
            settings.keys().forEach { k ->
                val o = settings.optJSONObject(k) ?: return@forEach
                map[k] = when {
                    o.has("b") -> o.getBoolean("b")
                    o.has("i") -> o.getInt("i")
                    o.has("l") -> o.getLong("l")
                    o.has("f") -> o.getDouble("f").toFloat()
                    o.has("s") -> o.getString("s")
                    else -> null
                }
            }
            Prefs.get(context).importAll(map)
        }
        root.optJSONObject("extra")?.let { extra -> EXTRA_FILES.forEach { f -> extra.optJSONObject(f)?.let { loadFile(context, f, it) } } }
        com.emtiaj.dndscheduler.engine.MosquePlaces.sync(context)
        return list.size
    }

    /** 5.0: the smaller preference files added since 4.2. */
    val EXTRA_FILES = listOf("v42_tracker", "v42_suggest", "v50_places", "v50_islamic", "v50_milestones", "v50_auto")

    /** Keys that describe this phone or this moment, never copied. */
    private val SKIP = setOf(
        "at", "since", "shown", "pending", "drive_since", "asleep_since", "sure_count", "sleep_checked", "owed",
        "missed_calls", "missed_msgs", "missed_other", "missed_apps", "missed_keys",
    )

    fun dumpFile(context: Context, file: String): JSONObject {
        val o = JSONObject()
        context.getSharedPreferences(file, Context.MODE_PRIVATE).all.forEach { (k, v) ->
            if (k in SKIP) return@forEach
            when (v) {
                is Boolean -> o.put(k, JSONObject().put("b", v))
                is Int -> o.put(k, JSONObject().put("i", v))
                is Long -> o.put(k, JSONObject().put("l", v))
                is Float -> o.put(k, JSONObject().put("f", v.toDouble()))
                is String -> o.put(k, JSONObject().put("s", v))
                is Set<*> -> o.put(k, JSONObject().put("set", JSONArray(v.map { it.toString() })))
            }
        }
        return o
    }

    fun loadFile(context: Context, file: String, o: JSONObject) {
        val sp = context.getSharedPreferences(file, Context.MODE_PRIVATE)
        val e = sp.edit().clear()
        o.keys().forEach { k ->
            if (k in SKIP) return@forEach
            val v = o.optJSONObject(k) ?: return@forEach
            when {
                v.has("b") -> e.putBoolean(k, v.getBoolean("b"))
                v.has("i") -> e.putInt(k, v.getInt("i"))
                v.has("l") -> e.putLong(k, v.getLong("l"))
                v.has("f") -> e.putFloat(k, v.getDouble("f").toFloat())
                v.has("s") -> e.putString(k, v.getString("s"))
                v.has("set") -> { val a = v.getJSONArray("set"); e.putStringSet(k, (0 until a.length()).map { a.getString(it) }.toSet()) }
            }
        }
        e.commit()
    }
}
