package com.tuan.thuoc

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

val DAY_LABELS = arrayOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")

data class Med(
    val id: String,
    var name: String,
    var dose: String,
    var times: MutableList<String>,
    var repeatType: Int,          // 0 = hằng ngày, 1 = mỗi N ngày, 2 = theo thứ
    var interval: Int,
    var weekdays: MutableList<Int>, // 1 = Thứ 2 ... 7 = Chủ nhật
    var startDate: String,        // yyyy-MM-dd
    var active: Boolean = true
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("dose", dose)
        put("times", JSONArray(times))
        put("repeatType", repeatType)
        put("interval", interval)
        put("weekdays", JSONArray(weekdays))
        put("startDate", startDate)
        put("active", active)
    }

    fun isDue(date: LocalDate): Boolean {
        val start = LocalDate.parse(startDate)
        if (date.isBefore(start)) return false
        return when (repeatType) {
            1 -> ChronoUnit.DAYS.between(start, date) % interval.coerceAtLeast(1) == 0L
            2 -> weekdays.contains(date.dayOfWeek.value)
            else -> true
        }
    }

    fun repeatText(): String = when (repeatType) {
        1 -> "Mỗi $interval ngày"
        2 -> "Thứ: " + weekdays.sorted().joinToString(", ") { DAY_LABELS[it - 1] }
        else -> "Hằng ngày"
    }

    companion object {
        fun fromJson(o: JSONObject): Med {
            val ta = o.getJSONArray("times")
            val wa = o.getJSONArray("weekdays")
            return Med(
                id = o.getString("id"),
                name = o.getString("name"),
                dose = o.optString("dose", ""),
                times = MutableList(ta.length()) { ta.getString(it) },
                repeatType = o.optInt("repeatType", 0),
                interval = o.optInt("interval", 1),
                weekdays = MutableList(wa.length()) { wa.getInt(it) },
                startDate = o.getString("startDate"),
                active = o.optBoolean("active", true)
            )
        }
    }
}

data class Dose(val med: Med, val date: LocalDate, val time: String) {
    val key: String get() = "${med.id}|$date|$time"
    val dateTime: LocalDateTime get() = LocalDateTime.of(date, LocalTime.parse(time))
}

object Store {
    private fun sp(c: Context) = c.getSharedPreferences("thuoc", Context.MODE_PRIVATE)

    fun loadMeds(c: Context): MutableList<Med> {
        val s = sp(c).getString("meds", "[]") ?: "[]"
        val a = JSONArray(s)
        return MutableList(a.length()) { Med.fromJson(a.getJSONObject(it)) }
    }

    fun saveMeds(c: Context, list: List<Med>) {
        val a = JSONArray()
        list.forEach { a.put(it.toJson()) }
        sp(c).edit().putString("meds", a.toString()).apply()
    }

    fun loadTaken(c: Context): Map<String, Long> {
        val o = JSONObject(sp(c).getString("taken", "{}") ?: "{}")
        val m = HashMap<String, Long>()
        o.keys().forEach { m[it] = o.getLong(it) }
        return m
    }

    fun setTaken(c: Context, key: String, taken: Boolean) {
        val o = JSONObject(sp(c).getString("taken", "{}") ?: "{}")
        if (taken) o.put(key, System.currentTimeMillis()) else o.remove(key)
        sp(c).edit().putString("taken", o.toString()).apply()
        if (taken) Notifier.cancel(c, key)
    }

    fun dosesFor(meds: List<Med>, date: LocalDate): List<Dose> =
        meds.filter { it.active && it.isDue(date) }
            .flatMap { m -> m.times.map { Dose(m, date, it) } }
            .sortedBy { it.time }
}
