package com.aminsambung.privacydisplay

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

/** Mengganti isi notifikasi dengan versi tersamar saat privasi aktif. */
class NotifGuardService : NotificationListenerService() {

    override fun onListenerConnected() {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("pd_hidden", "Notifikasi disamarkan", NotificationManager.IMPORTANCE_HIGH)
        )
    }

    @SuppressLint("MissingPermission")
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val p = Prefs(this)
        if (!p.hideNotif) return
        if (p.notifOnlyActive && !PrivacyOverlayService.active) return
        val pkg = sbn.packageName
        if (pkg == packageName || sbn.isOngoing || !sbn.isClearable) return
        if (!p.hideAll && !p.notifApps.contains(pkg)) return
        val n = sbn.notification
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        if (n.category == Notification.CATEGORY_CALL ||
            n.category == Notification.CATEGORY_ALARM ||
            n.category == Notification.CATEGORY_NAVIGATION
        ) return
        val nmc = NotificationManagerCompat.from(this)
        if (!nmc.areNotificationsEnabled()) return
        val label = try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        } catch (_: Exception) {
            pkg
        }
        val redacted = NotificationCompat.Builder(this, "pd_hidden")
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(label)
            .setContentText("Konten notifikasi disembunyikan")
            .setContentIntent(n.contentIntent)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .build()
        nmc.notify(sbn.key.hashCode(), redacted)
        cancelNotification(sbn.key)
    }
}
