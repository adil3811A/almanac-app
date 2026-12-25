package com.adil.almanac.ui

import androidx.compose.runtime.Composable

/** Alerts are Android only for now. */
@Composable
actual fun rememberAlertPermission(onAnswer: (allowed: Boolean, canAskAgain: Boolean) -> Unit): AlertPermission =
    object : AlertPermission {
        override val allowed = false
        override fun ask() = onAnswer(false, true)
        override fun openPhoneSettings() = Unit
    }
