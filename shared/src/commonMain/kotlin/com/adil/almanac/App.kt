package com.adil.almanac

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.adil.almanac.ui.AlmanacColors
import com.adil.almanac.ui.AlmanacTheme
import com.adil.almanac.ui.type

@Composable
fun App() = AlmanacTheme {
    Box(Modifier.fillMaxSize().background(AlmanacColors.Background), Alignment.Center) {
        BasicText("Almanac", style = type.date)
    }
}
