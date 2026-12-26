package com.adil.almanac.alerts

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.net.Uri
import android.os.Build
import com.adil.almanac.shared.R
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/** Shows an alert that arrives while the app is on the screen, the same way Android does otherwise. */
class AlertService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        val alert = message.notification ?: return
        val open = packageManager.getLaunchIntentForPackage(packageName) ?: return
        message.data[ALERT_STORY]?.let {
            // The address only makes each alert's intent different, or Android would reuse an old one.
            open.putExtra(ALERT_STORY, it).setData(Uri.parse("almanac://alert/$it"))
        }
        val tap = PendingIntent.getActivity(
            this, 0, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        @Suppress("DEPRECATION")
        val notification = (if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, ALERT_CHANNEL) else Notification.Builder(this))
            .setSmallIcon(R.drawable.listening_small)
            .setColor(resources.getColor(R.color.alerts_gold, theme))
            .setContentTitle(alert.title)
            .setContentText(alert.body)
            .setStyle(Notification.BigTextStyle().bigText(alert.body))
            .setContentIntent(tap)
            .setAutoCancel(true)
            .build()
        getSystemService(NotificationManager::class.java).notify(alert.tag, 0, notification)
    }
}
