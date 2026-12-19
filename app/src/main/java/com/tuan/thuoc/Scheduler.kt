package com.tuan.thuoc

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object Scheduler {

    fun code(medId: String, time: String): Int = (medId + "|" + time).hashCode()

    fun alarmPi(c: Context, code: Int, med: String?, time: String?, date: String?): PendingIntent {
        val i = Intent(c, AlarmReceiver::class.java).setData(Uri.parse("thuoc://alarm/$code"))
        if (med != null) {
            i.putExtra("med", med)
            i.putExtra("time", time)
            i.putExtra("date", date)
        }
        return PendingIntent.getBroadcast(
            c, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    // setAlarmClock: không cần quyền đặc biệt, chính xác và không bị Doze trì hoãn
    fun setAlarm(c: Context, millis: Long, pi: PendingIntent) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val show = PendingIntent.getActivity(
            c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        am.setAlarmClock(AlarmManager.AlarmClockInfo(millis, show), pi)
    }

    fun nextOccurrence(med: Med, time: String, now: LocalDateTime): LocalDateTime? {
        val t = LocalTime.parse(time)
        val today = now.toLocalDate()
        for (i in 0..800) {
            val d = today.plusDays(i.toLong())
            val dt = LocalDateTime.of(d, t)
            if (dt.isAfter(now) && med.isDue(d)) return dt
        }
        return null
    }

    fun rescheduleAll(c: Context) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val sp = c.getSharedPreferences("thuoc", Context.MODE_PRIVATE)
        (sp.getStringSet("codes", emptySet()) ?: emptySet()).forEach { s ->
            val pi = alarmPi(c, s.toInt(), null, null, null)
            am.cancel(pi)
            pi.cancel()
        }
        val newCodes = mutableSetOf<String>()
        val now = LocalDateTime.now()
        Store.loadMeds(c).filter { it.active }.forEach { m ->
            m.times.forEach { t ->
                val next = nextOccurrence(m, t, now) ?: return@forEach
                val code = code(m.id, t)
                val millis = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                setAlarm(c, millis, alarmPi(c, code, m.id, t, next.toLocalDate().toString()))
                newCodes.add(code.toString())
            }
        }
        sp.edit().putStringSet("codes", newCodes).apply()
    }
}
