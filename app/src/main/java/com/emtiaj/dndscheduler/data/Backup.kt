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
        return list.size
    }
}
