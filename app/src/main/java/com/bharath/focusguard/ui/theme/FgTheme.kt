package com.bharath.focusguard.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily

/** Redirected to Verdiqt OFL fonts (zero cursive). */
val CaveatFamily: FontFamily get() = KatonFonts.Display
val PatrickHandFamily: FontFamily get() = KatonFonts.Ui

@Composable
fun SketchTheme(content: @Composable () -> Unit) {
    KatonTheme(
        darkTheme = KatonThemeState.darkTheme,
        damage = KatonThemeState.damage,
        content = content,
    )
}

@Composable
fun FocusGuardLightTheme(content: @Composable () -> Unit) = SketchTheme(content)
