package com.bharath.focusguard.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Unified palette delegating live to [KatonThemeState] so every legacy screen
 * (Onboarding, Permissions, Stats, Settings, Dialogs, GateActivity, Overlays)
 * automatically matches Verdiqt Light/Dark AND reacts to mascot damage.
 */
object FgColor {
    private val c: KatonColors get() = KatonThemeState.colors

    val BgDot: Color get() = c.bgStart
    val Paper: Color get() = c.sheetBg
    val Ink: Color get() = c.ink
    val Slate: Color get() = c.muted

    val Red: Color get() = c.error
    val Blue: Color get() = c.blue
    val BlueSoft: Color get() = c.blueSoft
    val Green: Color get() = c.green
    val GreenSoft: Color get() = c.greenSoft
    val Yellow: Color get() = c.amber
    val YellowPad: Color get() = c.amberSoft
    val Peach: Color get() = c.ribbonColor
    val Pink: Color get() = c.pink

    val Mist: Color get() = c.bgEnd
    val Line: Color get() = c.border
    val Tide: Color get() = c.green
    val TideInk: Color get() = c.tealInk
    val TideField: Color get() = c.greenSoft
    val Lock: Color get() = c.orange
    val LockField: Color get() = c.blueSoft
    val Flag: Color get() = c.error
    val FlagField: Color get() = c.errorSoft
}
