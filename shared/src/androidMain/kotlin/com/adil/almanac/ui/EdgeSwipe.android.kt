package com.adil.almanac.ui

import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.ui.Modifier

actual fun Modifier.ownsEdgeSwipes(): Modifier = systemGestureExclusion()
