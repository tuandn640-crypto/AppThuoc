package com.tuan.thuoc

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val medId = i.getStringExtra("med")
        val time = i.getStringExtra("time")
        val date = i.getStringExtra("date")
        if (medId != null && time != null && date != null) {
            val med = Store.loadMeds(c).firstOrNull { it.id == medId && it.active }
            val key = "$medId|$date|$time"
            if (med != null && !Store.loadTaken(c).containsKey(key)) {
                Notifier.show(c, med, time, date)
            }
        }
        Scheduler.rescheduleAll(c)
    }
}

class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val med = i.getStringExtra("med") ?: return
        val time = i.getStringExtra("time") ?: return
        val date = i.getStringExtra("date") ?: return
        val key = "$med|$date|$time"
        c.getSystemService(NotificationManager::class.java).cancel(key.hashCode())
        when (i.action) {
            "thuoc.TAKEN" -> Store.setTaken(c, key, true)
            "thuoc.SNOOZE" -> {
                val code = ("snooze|$key").hashCode()
                val pi = Scheduler.alarmPi(c, code, med, time, date)
                Scheduler.setAlarm(c, System.currentTimeMillis() + 10 * 60 * 1000L, pi)
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        Scheduler.rescheduleAll(c)
    }
}
