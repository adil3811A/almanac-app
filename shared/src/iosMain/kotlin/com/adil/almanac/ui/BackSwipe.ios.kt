package com.adil.almanac.ui

import androidx.compose.runtime.Composable

/** iOS has no system back. Every screen has its own button. */
@Composable
actual fun BackSwipe(enabled: Boolean, onProgress: (Float) -> Unit, onCancel: () -> Unit, onBack: () -> Unit) = Unit
