package com.adil.almanac.ui

import androidx.compose.ui.Modifier

/** Lets a slider near the screen edge be dragged without setting off the system's back swipe. */
expect fun Modifier.ownsEdgeSwipes(): Modifier
