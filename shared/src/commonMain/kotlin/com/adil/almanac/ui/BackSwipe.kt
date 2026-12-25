package com.adil.almanac.ui

import androidx.compose.runtime.Composable

/**
 * The system's back gesture. [onProgress] follows the finger from 0 to 1, then either [onBack] or
 * [onCancel] is called. A plain back button only calls [onBack].
 */
@Composable
expect fun BackSwipe(enabled: Boolean, onProgress: (Float) -> Unit, onCancel: () -> Unit, onBack: () -> Unit)
