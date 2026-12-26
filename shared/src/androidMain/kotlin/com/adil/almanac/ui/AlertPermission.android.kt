package com.adil.almanac.ui

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.adil.almanac.alerts.ALERT_CHANNEL

@Composable
actual fun rememberAlertPermission(onAnswer: (allowed: Boolean, canAskAgain: Boolean) -> Unit): AlertPermission {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val answer by rememberUpdatedState(onAnswer)
    val permission = remember(context) { AndroidAlertPermission(context) }
    val box = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permission.check()
        val again = Build.VERSION.SDK_INT >= 33 &&
            activity?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == true
        answer(granted && permission.allowed, again)
    }
    permission.show = {
        // Before Android 13 there is no box: notifications are on unless they were turned off.
        if (Build.VERSION.SDK_INT >= 33 && !permission.allowed) box.launch(Manifest.permission.POST_NOTIFICATIONS)
        else answer(permission.allowed, false)
    }
    LifecycleResumeEffect(permission) {
        permission.check()
        onPauseOrDispose { }
    }
    return permission
}

private class AndroidAlertPermission(private val context: Context) : AlertPermission {
    private val phone = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    var show: () -> Unit = {}
    override var allowed by mutableStateOf(enabled())
        private set

    fun check() {
        allowed = enabled()
    }

    override fun ask() = show()

    override fun openPhoneSettings() {
        val intent = when {
            Build.VERSION.SDK_INT < 26 ->
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
            // Only the breaking news is turned off, so lead the reader to that switch.
            phone.areNotificationsEnabled() && channelOff() ->
                Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    .putExtra(Settings.EXTRA_CHANNEL_ID, ALERT_CHANNEL)
            else ->
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    private fun enabled() = phone.areNotificationsEnabled() && !channelOff()

    /** Android lets the reader turn off one kind of notification. It doesn't exist before the first yes. */
    private fun channelOff() = Build.VERSION.SDK_INT >= 26 &&
        phone.getNotificationChannel(ALERT_CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE
}
