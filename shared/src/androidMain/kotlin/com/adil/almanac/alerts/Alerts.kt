package com.adil.almanac.alerts

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.adil.almanac.shared.R
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/** The story an alert is about. Firebase hands it over as text when the alert is tapped. */
const val ALERT_STORY = "story"

/** The same name as in the manifest and in the backend. */
internal const val ALERT_CHANNEL = "breaking"

private val background = CoroutineScope(SupervisorJob() + Dispatchers.Default)

/**
 * Joins and leaves the group that gets breaking news, as the switch in Settings says.
 *
 * Until the reader says yes, Firebase isn't told that this phone exists. While the app isn't on the
 * screen, Android shows the alerts by itself. Otherwise [AlertService] does.
 */
fun followAlerts(context: Context, on: Flow<Boolean>, topic: String) {
    // A build without google-services.json works too, just without alerts.
    if (FirebaseApp.getApps(context).isEmpty()) return
    background.launch {
        on.collect { wanted ->
            val firebase = FirebaseMessaging.getInstance()
            if (wanted) {
                addChannel(context)
                firebase.isAutoInitEnabled = true
                // Firebase remembers this and tries again if there is no internet.
                firebase.subscribeToTopic(topic)
            } else if (firebase.isAutoInitEnabled) {
                firebase.unsubscribeFromTopic(topic).addOnCompleteListener {
                    firebase.isAutoInitEnabled = false
                    firebase.deleteToken()
                }
            }
        }
    }
}

private fun addChannel(context: Context) {
    if (Build.VERSION.SDK_INT < 26) return
    val channel = NotificationChannel(
        ALERT_CHANNEL, context.getString(R.string.alerts_channel), NotificationManager.IMPORTANCE_HIGH,
    )
    context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
}
