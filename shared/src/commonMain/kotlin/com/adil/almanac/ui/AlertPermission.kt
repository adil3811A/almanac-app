package com.adil.almanac.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable

/** The phone's own say on notifications. */
@Stable
interface AlertPermission {
    /** Kept up to date when the reader comes back from the phone's settings. */
    val allowed: Boolean

    /** Shows the phone's permission box, if it still can. */
    fun ask()

    fun openPhoneSettings()
}

/** @param onAnswer whether alerts are allowed, and if not, whether the box can be shown again. */
@Composable
expect fun rememberAlertPermission(onAnswer: (allowed: Boolean, canAskAgain: Boolean) -> Unit): AlertPermission
