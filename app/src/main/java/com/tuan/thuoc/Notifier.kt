package com.tuan.thuoc

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat

object Notifier {
    private const val CH = "thuoc_nhac"

    fun createChannel(c: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(CH, "Nhắc uống thuốc", NotificationManager.IMPORTANCE_HIGH)
            ch.enableVibration(true)
            c.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }

    fun cancel(c: Context, key: String) {
        c.getSystemService(NotificationManager::class.java).cancel(key.hashCode())
    }

    private fun actionPi(c: Context, action: String, req: Int, med: String, time: String, date: String): PendingIntent {
        val i = Intent(c, ActionReceiver::class.java).setAction(action)
        i.putExtra("med", med)
        i.putExtra("time", time)
        i.putExtra("date", date)
        return PendingIntent.getBroadcast(c, req, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun show(c: Context, med: Med, time: String, date: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        createChannel(c)
        val key = "${med.id}|$date|$time"
        val id = key.hashCode()
        val open = PendingIntent.getActivity(c, id, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val text = "$time – ${med.name}" + if (med.dose.isNotBlank()) " (${med.dose})" else ""
        val n = NotificationCompat.Builder(c, CH)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Đến giờ uống thuốc")
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(open)
            .addAction(0, "Đã uống", actionPi(c, "thuoc.TAKEN", id, med.id, time, date))
            .addAction(0, "Nhắc lại sau 10 phút", actionPi(c, "thuoc.SNOOZE", id + 1, med.id, time, date))
            .build()
        c.getSystemService(NotificationManager::class.java).notify(id, n)
    }
}
