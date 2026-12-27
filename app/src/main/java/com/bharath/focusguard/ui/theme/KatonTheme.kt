package com.bharath.focusguard.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bharath.focusguard.R
import com.bharath.focusguard.data.prefs.UserPreferences
import kotlinx.coroutines.flow.first

// ══════════════════════════════════════════════════════════════════
//  EXACT VERDIQT OFL FONTS (bundled in res/font/)
// ══════════════════════════════════════════════════════════════════

object KatonFonts {
    val Display = FontFamily(
        Font(R.font.tektur_bold, FontWeight.Bold),
        Font(R.font.tektur_bold, FontWeight.Black),
    )
    val Ui = FontFamily(
        Font(R.font.onest_medium, FontWeight.Normal),
        Font(R.font.onest_medium, FontWeight.Medium),
        Font(R.font.onest_bold, FontWeight.SemiBold),
        Font(R.font.onest_bold, FontWeight.Bold),
        Font(R.font.onest_bold, FontWeight.Black),
    )
    val Hand = FontFamily(
        Font(R.font.shantell_sans_bold, FontWeight.Bold),
    )
}

/** Shared text style stripping Android extra font padding so labels dead-center inside boxes. */
fun katonStyle(
    family: FontFamily,
    size: TextUnit,
    color: Color,
    weight: FontWeight = FontWeight.Bold,
    letterSpacing: TextUnit = 0.sp,
    lineHeight: TextUnit = TextUnit.Unspecified,
): TextStyle = TextStyle(
    fontFamily = family,
    fontSize = size,
    color = color,
    fontWeight = weight,
    letterSpacing = letterSpacing,
    lineHeight = lineHeight,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
)

// ══════════════════════════════════════════════════════════════════
//  MOLDED RADII
// ══════════════════════════════════════════════════════════════════

object KatonRadius {
    val Card = 14.dp
    val Control = 8.dp
    val SheetTop = 22.dp
    val Pill = 999.dp
}

// ══════════════════════════════════════════════════════════════════
//  GLOBAL LIVE THEME + MASCOT DAMAGE STATE
// ══════════════════════════════════════════════════════════════════

/**
 * Shared Compose-observable theme & damage state so every screen in the app
 * (Onboarding, Permissions, Home, Stats, Settings, Dialogs, GateActivity, Overlays)
 * reflects the active Verdiqt Light/Dark theme AND reacts visibly to mascot damage.
 */
object KatonThemeState {
    var darkTheme by mutableStateOf(false)
    /** 0f = completely healthy, 1f = 0 HP / dead / sleeping until 1 AM. */
    var damage by mutableFloatStateOf(0f)

    val colors: KatonColors
        get() = (if (darkTheme) KatonDarkColors else KatonLightColors).applyDamage(damage)
}

@Immutable
data class KatonColors(
    val isDark: Boolean,
    val bgStart: Color,
    val bgEnd: Color,
    val dotColor: Color,
    val sheetBg: Color,
    val cardBg: Color,
    val cardNestedBg: Color,
    val ink: Color,
    val muted: Color,
    val subtle: Color,
    val border: Color,
    val borderHairline: Color,
    val sheetTopAccent: Color,
    val shadowColor: Color,
    val ribbonColor: Color,
    val orange: Color,
    val orangeLogo: Color,
    val onOrange: Color,
    val blue: Color,
    val blueSoft: Color,
    val green: Color,
    val greenSoft: Color,
    val onGreen: Color,
    val amber: Color,
    val amberSoft: Color,
    val amberInk: Color,
    val purple: Color,
    val pink: Color,
    val teal: Color,
    val tealInk: Color,
    val error: Color,
    val errorSoft: Color,
    val bruiseTint: Color,
    val tearColor: Color,
    val trackEmpty: Color,
    val navBarBg: Color,
) {
    /**
     * Smoothly dims, cools, and bruises the entire app palette as the mascot takes damage.
     * Text contrast remains high even at damage = 1f.
     */
    fun applyDamage(rawDamage: Float): KatonColors {
        val d = rawDamage.coerceIn(0f, 1f)
        if (d <= 0.001f) return this
        val bgBruise = if (isDark) Color(0xFF0E0C12) else Color(0xFFD0CDD6)
        val surfaceBruise = if (isDark) Color(0xFF1A1820) else Color(0xFFE7E4EC)
        val accentBruise = if (isDark) Color(0xFF5D5966) else Color(0xFF7D7886)
        val tBg = d * 0.65f
        val tAccent = d * 0.58f
        return copy(
            bgStart = lerp(bgStart, bgBruise, tBg),
            bgEnd = lerp(bgEnd, bgBruise, tBg),
            sheetBg = lerp(sheetBg, surfaceBruise, d * 0.42f),
            cardBg = lerp(cardBg, surfaceBruise, d * 0.40f),
            cardNestedBg = lerp(cardNestedBg, surfaceBruise, d * 0.35f),
            navBarBg = lerp(navBarBg, bgBruise, d * 0.45f),
            dotColor = lerp(dotColor, bruiseTint.copy(alpha = if (isDark) 0.25f else 0.22f), d * 0.7f),
            ribbonColor = lerp(ribbonColor, bruiseTint, d * 0.75f),
            sheetTopAccent = lerp(sheetTopAccent, bruiseTint, d * 0.65f),
            orange = lerp(orange, accentBruise, tAccent),
            orangeLogo = lerp(orangeLogo, accentBruise, tAccent),
            blue = lerp(blue, accentBruise, d * 0.42f),
            blueSoft = lerp(blueSoft, surfaceBruise, d * 0.5f),
            green = lerp(green, accentBruise, d * 0.45f),
            greenSoft = lerp(greenSoft, surfaceBruise, d * 0.5f),
            amber = lerp(amber, accentBruise, d * 0.45f),
            amberSoft = lerp(amberSoft, surfaceBruise, d * 0.5f),
            teal = lerp(teal, accentBruise, d * 0.5f),
            tealInk = lerp(tealInk, muted, d * 0.5f),
            pink = lerp(pink, accentBruise, d * 0.5f),
            purple = lerp(purple, accentBruise, d * 0.45f),
        )
    }
}

val KatonLightColors = KatonColors(
    isDark = false,
    bgStart = Color(0xFFE5E3EB),
    bgEnd = Color(0xFFF6F5F9),
    dotColor = Color(0x1C14131A),
    sheetBg = Color(0xFFFFFFFF),
    cardBg = Color(0xFFF3F1F6),
    cardNestedBg = Color(0xFFFFFFFF),
    ink = Color(0xFF14131A),
    muted = Color(0xFF4A4950),
    subtle = Color(0xFF7A7883),
    border = Color(0xFF14131A),
    borderHairline = Color(0x2614131A),
    sheetTopAccent = Color(0xFF14131A),
    shadowColor = Color(0xFF14131A),
    ribbonColor = Color(0xFFD5D3DE),
    orange = Color(0xFFF2541B),
    orangeLogo = Color(0xFFEA531B),
    onOrange = Color(0xFFFFFFFF),
    blue = Color(0xFF2F7BFF),
    blueSoft = Color(0xFFDCEBFF),
    green = Color(0xFF1E9E5A),
    greenSoft = Color(0xFFD6F5E5),
    onGreen = Color(0xFFFFFFFF),
    amber = Color(0xFFFFB22E),
    amberSoft = Color(0xFFFFEFCA),
    amberInk = Color(0xFFC97300),
    purple = Color(0xFF8A4DFF),
    pink = Color(0xFFFF3D9E),
    teal = Color(0xFF2EF2D0),
    tealInk = Color(0xFF0B7C6B),
    error = Color(0xFFD2362E),
    errorSoft = Color(0xFFFFE6E4),
    bruiseTint = Color(0xFF7B7786),
    tearColor = Color(0xFF5DA9FF),
    trackEmpty = Color(0xFFEAE8EF),
    navBarBg = Color(0xFFFFFFFF),
)

val KatonDarkColors = KatonColors(
    isDark = true,
    bgStart = Color(0xFF060606),
    bgEnd = Color(0xFF060606),
    dotColor = Color(0x40F2541B),
    sheetBg = Color(0xFF0C0C0C),
    cardBg = Color(0xFF151515),
    cardNestedBg = Color(0xFF0C0C0C),
    ink = Color(0xFFF2F2F2),
    muted = Color(0xFFA6A6A6),
    subtle = Color(0xFF7C7C7C),
    border = Color(0x47FFFFFF),
    borderHairline = Color(0x21FFFFFF),
    sheetTopAccent = Color(0xFFF2541B),
    shadowColor = Color.Transparent,
    ribbonColor = Color(0xFFF79572),
    orange = Color(0xFFF2541B),
    orangeLogo = Color(0xFFEA531B),
    onOrange = Color(0xFF14131A),
    blue = Color(0xFF2F7BFF),
    blueSoft = Color(0xFF12233F),
    green = Color(0xFF1FBF6F),
    greenSoft = Color(0xFF102E1F),
    onGreen = Color(0xFF060606),
    amber = Color(0xFFFFB22E),
    amberSoft = Color(0xFF33260E),
    amberInk = Color(0xFFFFB22E),
    purple = Color(0xFF8A4DFF),
    pink = Color(0xFFFF3D9E),
    teal = Color(0xFF2EF2D0),
    tealInk = Color(0xFF2EF2D0),
    error = Color(0xFFFF2A1A),
    errorSoft = Color(0xFF331412),
    bruiseTint = Color(0xFF55515F),
    tearColor = Color(0xFF6AB8FF),
    trackEmpty = Color(0xFF1C1C1C),
    navBarBg = Color(0xFF060606),
)

val LocalKatonColors = compositionLocalOf { KatonLightColors }
val LocalKatonDamage = compositionLocalOf { 0f }

private fun katonTypography(ink: Color): Typography = Typography(
    displayLarge = katonStyle(KatonFonts.Display, 30.sp, ink, FontWeight.Bold, lineHeight = 36.sp),
    headlineLarge = katonStyle(KatonFonts.Display, 26.sp, ink, FontWeight.Bold, lineHeight = 32.sp),
    headlineMedium = katonStyle(KatonFonts.Display, 22.sp, ink, FontWeight.Bold, lineHeight = 28.sp),
    headlineSmall = katonStyle(KatonFonts.Display, 20.sp, ink, FontWeight.Bold, lineHeight = 26.sp),
    titleLarge = katonStyle(KatonFonts.Display, 18.sp, ink, FontWeight.Bold, lineHeight = 24.sp),
    titleMedium = katonStyle(KatonFonts.Ui, 16.sp, ink, FontWeight.Bold, lineHeight = 22.sp),
    bodyLarge = katonStyle(KatonFonts.Ui, 15.sp, ink, FontWeight.Medium, lineHeight = 22.sp),
    bodyMedium = katonStyle(KatonFonts.Ui, 13.sp, ink, FontWeight.Medium, lineHeight = 19.sp),
    labelLarge = katonStyle(KatonFonts.Ui, 13.sp, ink, FontWeight.Bold, letterSpacing = 0.2.sp),
    labelSmall = katonStyle(KatonFonts.Ui, 11.sp, ink, FontWeight.Bold, letterSpacing = 0.4.sp),
)

val LocalThemeReveal = compositionLocalOf<((Offset) -> Unit)?> { null }

@Composable
fun KatonTheme(
    darkTheme: Boolean = KatonThemeState.darkTheme,
    damage: Float = KatonThemeState.damage,
    syncFromPrefs: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    if (syncFromPrefs) {
        // Ensures standalone activities/overlays (Onboarding, GateActivity, OverlayComposeHost)
        // immediately load the user's saved theme and controller state.
        LaunchedEffect(Unit) {
            try {
                val prefs = UserPreferences(context)
                val dark = prefs.katonDarkTheme.first()
                KatonThemeState.darkTheme = dark
                UserPreferences.setDarkThemeSync(context, dark)
                val enabled = prefs.controllerEnabled.first()
                if (!enabled) KatonThemeState.damage = 1f
            } catch (_: Exception) {
            }
        }
    }

    val colors = (if (darkTheme) KatonDarkColors else KatonLightColors).applyDamage(damage)
    val scheme = if (colors.isDark) {
        darkColorScheme(
            background = colors.bgStart,
            surface = colors.sheetBg,
            onBackground = colors.ink,
            onSurface = colors.ink,
            primary = colors.orange,
            onPrimary = colors.onOrange,
            primaryContainer = colors.amberSoft,
            onPrimaryContainer = colors.ink,
            secondary = colors.blue,
            onSecondary = Color.White,
            secondaryContainer = colors.blueSoft,
            onSecondaryContainer = colors.ink,
            error = colors.error,
            onError = Color.White,
            outline = colors.border,
            surfaceVariant = colors.cardBg,
            onSurfaceVariant = colors.muted,
        )
    } else {
        lightColorScheme(
            background = colors.bgStart,
            surface = colors.sheetBg,
            onBackground = colors.ink,
            onSurface = colors.ink,
            primary = colors.orange,
            onPrimary = colors.onOrange,
            primaryContainer = colors.amberSoft,
            onPrimaryContainer = colors.ink,
            secondary = colors.blue,
            onSecondary = Color.White,
            secondaryContainer = colors.blueSoft,
            onSecondaryContainer = colors.ink,
            error = colors.error,
            onError = Color.White,
            outline = colors.border,
            surfaceVariant = colors.cardBg,
            onSurfaceVariant = colors.muted,
        )
    }

    CompositionLocalProvider(
        LocalKatonColors provides colors,
        LocalKatonDamage provides damage.coerceIn(0f, 1f),
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = katonTypography(colors.ink),
            content = content,
        )
    }
}

/** Molded rounded Verdiqt container with crisp outline & Light-mode hard offset shadow. */
fun Modifier.verdiqtBox(
    colors: KatonColors,
    background: Color = colors.cardBg,
    borderColor: Color = colors.border,
    cornerRadius: Dp = KatonRadius.Card,
    borderWidth: Dp = if (colors.isDark) 1.dp else 1.5.dp,
    shadowOffset: Dp = if (colors.isDark) 0.dp else 3.dp,
    shadowColor: Color = colors.shadowColor,
): Modifier = this
    .drawBehind {
        if (shadowOffset > 0.dp && shadowColor.alpha > 0f) {
            val off = shadowOffset.toPx()
            val cr = cornerRadius.toPx()
            drawRoundRect(
                color = shadowColor,
                topLeft = Offset(off, off),
                size = size,
                cornerRadius = CornerRadius(cr, cr),
            )
        }
    }
    .clip(RoundedCornerShape(cornerRadius))
    .background(background, RoundedCornerShape(cornerRadius))
    .border(borderWidth, borderColor, RoundedCornerShape(cornerRadius))

/** Full-screen Verdiqt dotted studio background reacting live to Light/Dark & mascot damage. */
fun Modifier.verdiqtBackground(colors: KatonColors): Modifier = this
    .background(Brush.linearGradient(listOf(colors.bgStart, colors.bgEnd)))
    .drawBehind {
        val spacing = 14.dp.toPx()
        val radius = 1.dp.toPx()
        val cols = (size.width / spacing).toInt() + 1
        val rows = (size.height / spacing).toInt() + 1
        for (r in 0..rows) {
            for (c in 0..cols) {
                drawCircle(colors.dotColor, radius, Offset(c * spacing, r * spacing))
            }
        }
    }
