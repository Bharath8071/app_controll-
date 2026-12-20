package com.bharath.focusguard.ui.main

import android.content.pm.PackageManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bharath.focusguard.data.local.entities.MonitoredApp
import com.bharath.focusguard.util.UsageStatsHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.random.Random

// ══════════════════════════════════════════════════════════════════
//  VERDIQT DUAL PALETTE — White Studio (Light) & Dark Grid
// ══════════════════════════════════════════════════════════════════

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
    val ribbonText: Color,
    val orange: Color,
    val orangeLogo: Color,
    val onOrange: Color,
    val blue: Color,
    val green: Color,
    val onGreen: Color,
    val amber: Color,
    val amberInk: Color,
    val purple: Color,
    val pink: Color,
    val teal: Color,
    val tealInk: Color,
    val error: Color,
    val trackEmpty: Color,
    val beatArenaBg: Color,
    val beatArenaKoBg: Color,
)

val KatonLightColors = KatonColors(
    isDark = false,
    bgStart = Color(0xFFE2E0E8),
    bgEnd = Color(0xFFF6F5F9),
    dotColor = Color(0x1F14131A),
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
    ribbonText = Color(0xFF14131A),
    orange = Color(0xFFF2541B),
    orangeLogo = Color(0xFFEA531B),
    onOrange = Color(0xFFFFFFFF),
    blue = Color(0xFF2F7BFF),
    green = Color(0xFF1E9E5A),
    onGreen = Color(0xFFFFFFFF),
    amber = Color(0xFFFFB22E),
    amberInk = Color(0xFFD97F08),
    purple = Color(0xFF8A4DFF),
    pink = Color(0xFFFF3D9E),
    teal = Color(0xFF2EF2D0),
    tealInk = Color(0xFF0B7C6B),
    error = Color(0xFFD2362E),
    trackEmpty = Color(0xFFECEAF0),
    beatArenaBg = Color(0xFFFFFFFF),
    beatArenaKoBg = Color(0xFFFFF0EE),
)

val KatonDarkColors = KatonColors(
    isDark = true,
    bgStart = Color(0xFF060606),
    bgEnd = Color(0xFF060606),
    dotColor = Color(0x47F2541B),
    sheetBg = Color(0xFF0C0C0C),
    cardBg = Color(0xFF151515),
    cardNestedBg = Color(0xFF0C0C0C),
    ink = Color(0xFFF2F2F2),
    muted = Color(0xFFA6A6A6),
    subtle = Color(0xFF7C7C7C),
    border = Color(0x4DFFFFFF),
    borderHairline = Color(0x21FFFFFF),
    sheetTopAccent = Color(0xFFF2541B),
    shadowColor = Color.Transparent,
    ribbonColor = Color(0xFFF79572),
    ribbonText = Color(0xFF14131A),
    orange = Color(0xFFF2541B),
    orangeLogo = Color(0xFFEA531B),
    onOrange = Color(0xFF14131A),
    blue = Color(0xFF2F7BFF),
    green = Color(0xFF1FBF6F),
    onGreen = Color(0xFF060606),
    amber = Color(0xFFFFB22E),
    amberInk = Color(0xFFFFB22E),
    purple = Color(0xFF8A4DFF),
    pink = Color(0xFFFF3D9E),
    teal = Color(0xFF2EF2D0),
    tealInk = Color(0xFF2EF2D0),
    error = Color(0xFFFF2A1A),
    trackEmpty = Color(0xFF1C1C1C),
    beatArenaBg = Color(0xFF151515),
    beatArenaKoBg = Color(0xFF221210),
)

private const val MAX_MASCOT_HP = 15

private data class HitPopup(val id: Long, val text: String, val xFraction: Float)

private fun Modifier.verdiqtBox(
    colors: KatonColors,
    background: Color = colors.cardBg,
    borderColor: Color = colors.border,
    borderWidth: Dp = if (colors.isDark) 1.dp else 1.5.dp,
    shadowOffset: Dp = if (colors.isDark) 0.dp else 3.dp,
    shadowColor: Color = colors.shadowColor,
): Modifier = this
    .drawBehind {
        if (shadowOffset > 0.dp && shadowColor.alpha > 0f) {
            val off = shadowOffset.toPx()
            drawRect(
                color = shadowColor,
                topLeft = Offset(off, off),
                size = size,
            )
        }
    }
    .background(background)
    .border(borderWidth, borderColor)

// ══════════════════════════════════════════════════════════════════
//  MAIN KATON HOME SCREEN
// ══════════════════════════════════════════════════════════════════

@Composable
fun KatonHomeScreen(
    apps: List<MonitoredAppUi>,
    packageManager: PackageManager,
    controllerEnabled: Boolean,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onSetControllerEnabled: (Boolean) -> Unit,
    usageGranted: Boolean,
    todayPhoneUsage: List<Pair<String, Long>>,
    onRequestUsage: () -> Unit,
    notificationGranted: Boolean,
    onRequestNotification: () -> Unit,
    onOpenPermissions: () -> Unit,
    onAddAppClick: () -> Unit,
    onEditBudget: (MonitoredApp) -> Unit,
    onRemoveApp: (MonitoredApp) -> Unit,
    onBlockNow: () -> Unit,
    notionConnected: Boolean,
    onOpenNotion: () -> Unit,
    // Placeholder XP/Rank props ready for future scoring logic
    points: Int = 0,
    rankCurrent: Int = 1,
    rankNext: Int = 2,
    rankProgress: Float = 0.08f,
) {
    val colors = if (darkTheme) KatonDarkColors else KatonLightColors
    val scope = rememberCoroutineScope()

    // Pull-up dashboard sheet state
    var sheetExpanded by remember { mutableStateOf(false) }

    // Mascot beat-to-KO state for disabling App Controller
    var beatMode by remember { mutableStateOf(false) }
    var mascotHp by remember { mutableIntStateOf(MAX_MASCOT_HP) }
    var nextPopupId by remember { mutableIntStateOf(0) }
    val popups = remember { mutableStateListOf<HitPopup>() }
    val shakeOffset = remember { Animatable(0f) }
    var hitFlash by remember { mutableStateOf(false) }

    val mascotExpression = when {
        !controllerEnabled || (beatMode && mascotHp <= 0) -> MascotMood.KO
        beatMode -> MascotMood.HURT
        else -> MascotMood.HAPPY
    }

    // Keep HP synced if controller is re-enabled externally
    LaunchedEffect(controllerEnabled) {
        if (controllerEnabled && !beatMode) {
            mascotHp = MAX_MASCOT_HP
        }
    }

    val appLabels = remember(apps) {
        apps.associate { it.app.packageName to it.app.displayName }
    }

    val pieData = remember(usageGranted, todayPhoneUsage, apps, appLabels) {
        val rawRows = when {
            usageGranted && todayPhoneUsage.isNotEmpty() -> todayPhoneUsage
            else -> apps
                .filter { it.minutesUsedToday > 0 }
                .map { it.app.packageName to (it.minutesUsedToday * 60_000L) }
        }
        val usingReal = usageGranted && todayPhoneUsage.isNotEmpty()
        val slices = UsageStatsHelper.topThreePlusOther(rawRows) { pkg ->
            appLabels[pkg] ?: fallbackAppName(packageManager, pkg)
        }
        Pair(slices, usingReal)
    }
    val pieSlices = pieData.first
    val totalPhoneMillis = remember(pieSlices) { pieSlices.sumOf { it.millis } }

    fun handleAppControllerToggle(targetEnabled: Boolean) {
        if (targetEnabled) {
            // Instant turn-ON & revive mascot
            beatMode = false
            mascotHp = MAX_MASCOT_HP
            onSetControllerEnabled(true)
        } else {
            // Enter Beat Mode and collapse sheet so mascot is visible
            sheetExpanded = false
            mascotHp = MAX_MASCOT_HP
            beatMode = true
        }
    }

    fun handleMascotTap() {
        if (!beatMode || mascotHp <= 0) return
        val newHp = (mascotHp - 1).coerceAtLeast(0)
        mascotHp = newHp

        val id = (++nextPopupId).toLong()
        val popText = if (newHp == 0) "KO!" else "-1"
        val popX = 0.25f + Random.nextFloat() * 0.5f
        popups.add(HitPopup(id, popText, popX))
        scope.launch {
            delay(550)
            popups.removeAll { it.id == id }
        }

        scope.launch {
            hitFlash = true
            shakeOffset.snapTo(0f)
            shakeOffset.animateTo(-14f, tween(45))
            shakeOffset.animateTo(14f, tween(55))
            shakeOffset.animateTo(-8f, tween(45))
            shakeOffset.animateTo(0f, tween(60))
            delay(40)
            hitFlash = false
        }

        if (newHp == 0) {
            onSetControllerEnabled(false)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(listOf(colors.bgStart, colors.bgEnd))
            )
            .drawBehind {
                val spacing = 14.dp.toPx()
                val radius = 1.dp.toPx()
                val cols = (size.width / spacing).toInt() + 1
                val rows = (size.height / spacing).toInt() + 1
                for (r in 0..rows) {
                    for (c in 0..cols) {
                        drawCircle(
                            color = colors.dotColor,
                            radius = radius,
                            center = Offset(c * spacing, r * spacing),
                        )
                    }
                }
            }
    ) {
        // Curved diagonal marquee ribbon behind the hero
        KatonMarqueeRibbon(
            colors = colors,
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .align(Alignment.TopCenter)
                .padding(top = 62.dp),
        )

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val totalHeight = maxHeight
            val topBarHeight = 58.dp
            val available = (totalHeight - topBarHeight).coerceAtLeast(360.dp)
            val collapsedHeight = (available * 0.50f).coerceIn(290.dp, 420.dp)
            val expandedHeight = (available * 0.94f).coerceAtLeast(collapsedHeight)

            val sheetHeight by animateDpAsState(
                targetValue = if (sheetExpanded) expandedHeight else collapsedHeight,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
                label = "sheetHeight",
            )

            // ── Top Bar + Hero Section (above sheet) ──
            Column(modifier = Modifier.fillMaxSize()) {
                KatonTopBar(
                    colors = colors,
                    onToggleTheme = onToggleTheme,
                )

                val heroMaxHeight = (available - collapsedHeight).coerceAtLeast(210.dp)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(heroMaxHeight)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (beatMode) {
                        KatonBeatModeHero(
                            colors = colors,
                            hp = mascotHp,
                            maxHp = MAX_MASCOT_HP,
                            mood = mascotExpression,
                            rankLevel = rankCurrent,
                            shakePx = shakeOffset.value,
                            hitFlash = hitFlash,
                            popups = popups,
                            onTapMascot = { handleMascotTap() },
                            onCancel = {
                                beatMode = false
                                mascotHp = MAX_MASCOT_HP
                            },
                            onRevive = { handleAppControllerToggle(true) },
                        )
                    } else {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            KatonConsoleMascotSlot(
                                colors = colors,
                                mood = mascotExpression,
                                rankLevel = rankCurrent,
                                shakePx = shakeOffset.value,
                                hitFlash = hitFlash,
                                onClick = {
                                    if (!controllerEnabled) handleAppControllerToggle(true)
                                },
                                modifier = Modifier.size(width = 162.dp, height = 148.dp),
                            )

                            Spacer(Modifier.height(6.dp))

                            // Points placeholder + Verdiqt tilted orange note
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "${points.toString().padStart(5, '0')}↑",
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 24.sp,
                                    color = colors.ink,
                                    letterSpacing = (-1).sp,
                                )
                                Text(
                                    text = if (controllerEnabled) "no brakes" else "ko — offline",
                                    fontFamily = FontFamily.Cursive,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    fontStyle = FontStyle.Italic,
                                    color = colors.orange,
                                    modifier = Modifier
                                        .rotate(-6f)
                                        .padding(bottom = 3.dp),
                                )
                            }

                            Spacer(Modifier.height(8.dp))

                            // Rank progress bar: (1) [amber fill] (2)
                            KatonRankBar(
                                colors = colors,
                                currentRank = rankCurrent,
                                nextRank = rankNext,
                                progress = rankProgress,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp),
                            )
                        }
                    }
                }
            }

            // ── Pull-Up Dashboard Sheet (anchored bottom) ──
            var dragDelta by remember { mutableFloatStateOf(0f) }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(sheetHeight)
                    .background(colors.sheetBg)
                    .border(
                        width = if (colors.isDark) 1.dp else 1.5.dp,
                        color = colors.border,
                    )
            ) {
                // Distinct top accent rule (orange in Dark Grid, ink in White Studio)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .background(colors.sheetTopAccent)
                )

                // Drag Handle (drag up/down or tap to toggle)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(sheetExpanded) {
                            detectVerticalDragGestures(
                                onDragStart = { dragDelta = 0f },
                                onVerticalDrag = { _, dragAmount ->
                                    if (!beatMode) dragDelta += dragAmount
                                },
                                onDragEnd = {
                                    if (!beatMode) {
                                        if (dragDelta < -36f) sheetExpanded = true
                                        else if (dragDelta > 36f) sheetExpanded = false
                                    }
                                    dragDelta = 0f
                                },
                            )
                        }
                        .clickable {
                            if (!beatMode) sheetExpanded = !sheetExpanded
                        }
                        .padding(vertical = 8.dp)
                        .semantics {
                            contentDescription = if (sheetExpanded) "Collapse dashboard sheet" else "Expand dashboard sheet"
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(4.dp)
                            .background(colors.sheetTopAccent)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (sheetExpanded) "TAP TO COLLAPSE" else "PULL UP FOR ALL",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = colors.subtle,
                    )
                }

                // Inner scrollable dashboard content
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState(), enabled = sheetExpanded)
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PermissionBanner(onFix = onOpenPermissions)

                    // Top 2-column Bento row: Pie Chart + Active Section
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        UsagePieCard(
                            colors = colors,
                            slices = pieSlices,
                            totalMillis = totalPhoneMillis,
                            usageGranted = usageGranted,
                            showLegend = sheetExpanded,
                            onRequestUsage = onRequestUsage,
                            modifier = Modifier.weight(1f),
                        )

                        ActiveSectionCard(
                            colors = colors,
                            controllerEnabled = controllerEnabled,
                            onToggleController = { handleAppControllerToggle(it) },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    // Monitoring Application card
                    MonitoringAppsSection(
                        colors = colors,
                        apps = apps,
                        packageManager = packageManager,
                        expanded = sheetExpanded,
                        onAddApp = onAddAppClick,
                        onEditBudget = onEditBudget,
                        onRemoveApp = onRemoveApp,
                    )

                    // Extra actions revealed when sheet is pulled up
                    AnimatedVisibility(
                        visible = sheetExpanded,
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!notificationGranted) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .verdiqtBox(colors = colors, background = colors.cardBg, borderColor = colors.amber)
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "SESSION ALERTS OFF",
                                            color = colors.ink,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 11.sp,
                                        )
                                        Text(
                                            "Enable notifications for 1-min warnings.",
                                            color = colors.muted,
                                            fontSize = 11.sp,
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .background(colors.amber)
                                            .border(1.dp, Color(0xFF14131A))
                                            .clickable { onRequestNotification() }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            "ENABLE",
                                            color = Color(0xFF14131A),
                                            fontWeight = FontWeight.Black,
                                            fontSize = 11.sp,
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .verdiqtBox(
                                            colors = colors,
                                            background = colors.orange,
                                            borderColor = if (colors.isDark) colors.orange else Color(0xFF14131A),
                                        )
                                        .clickable { onBlockNow() }
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        "I CALL IT — BLOCK NOW",
                                        color = colors.onOrange,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 11.sp,
                                        letterSpacing = 0.6.sp,
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .verdiqtBox(
                                            colors = colors,
                                            background = colors.amber,
                                            borderColor = Color(0xFF14131A),
                                        )
                                        .clickable { onAddAppClick() }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        "+ ADD",
                                        color = Color(0xFF14131A),
                                        fontWeight = FontWeight.Black,
                                        fontSize = 11.sp,
                                    )
                                }
                            }

                            // Notion status bar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verdiqtBox(
                                        colors = colors,
                                        background = colors.sheetBg,
                                        borderColor = if (notionConnected) colors.tealInk else colors.border,
                                    )
                                    .clickable { onOpenNotion() }
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .background(if (notionConnected) colors.teal else colors.subtle)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (notionConnected) "NOTION CONNECTED" else "CONNECT NOTION",
                                    color = if (notionConnected) colors.tealInk else colors.ink,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp,
                                    letterSpacing = 0.8.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ══════════════════════════════════════════════════════════════════
//  BOTTOM TAB BAR (Verdiqt Styled — shown on Home tab)
// ══════════════════════════════════════════════════════════════════

@Composable
fun KatonBottomTabBar(
    darkTheme: Boolean,
    currentTab: Int,
    onTab: (Int) -> Unit,
) {
    val colors = if (darkTheme) KatonDarkColors else KatonLightColors
    val labels = listOf("HOME", "STATS", "CONFIG")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .background(if (colors.isDark) Color(0xFF060606) else Color(0xFFFFFFFF))
            .border(width = if (colors.isDark) 1.dp else 1.5.dp, color = colors.border),
    ) {
        labels.forEachIndexed { idx, label ->
            val selected = currentTab == idx
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(if (selected) colors.orange else Color.Transparent)
                    .then(
                        if (idx > 0) Modifier.drawBehind {
                            drawLine(
                                color = colors.borderHairline,
                                start = Offset(0f, 0f),
                                end = Offset(0f, size.height),
                                strokeWidth = 1.dp.toPx(),
                            )
                        } else Modifier
                    )
                    .clickable { onTab(idx) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = if (selected) colors.onOrange else colors.muted,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Black else FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                )
            }
        }
    }
}

// ══════════════════════════════════════════════════════════════════
//  TOP BAR — Menu (stub), "katon" wordmark, Light/Dark toggle, Profile (stub)
// ══════════════════════════════════════════════════════════════════

@Composable
private fun KatonTopBar(
    colors: KatonColors,
    onToggleTheme: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Top-left hamburger icon (placeholder for future side panel)
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .verdiqtBox(
                        colors = colors,
                        background = colors.sheetBg,
                        shadowOffset = if (colors.isDark) 0.dp else 2.dp,
                    )
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = { /* Future side panel */ },
                    )
                    .semantics { contentDescription = "Menu (coming soon)" },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(18.dp)) {
                    val stroke = 2.2.dp.toPx()
                    drawLine(colors.ink, Offset(1f, size.height * 0.22f), Offset(size.width - 1f, size.height * 0.22f), stroke, StrokeCap.Square)
                    drawLine(colors.ink, Offset(1f, size.height * 0.50f), Offset(size.width * 0.72f, size.height * 0.50f), stroke, StrokeCap.Square)
                    drawLine(colors.ink, Offset(1f, size.height * 0.78f), Offset(size.width - 1f, size.height * 0.78f), stroke, StrokeCap.Square)
                }
            }

            Spacer(Modifier.width(10.dp))

            Column {
                Text(
                    text = buildAnnotatedString {
                        append("kat")
                        withStyle(SpanStyle(color = colors.orangeLogo)) { append("o") }
                        append("n")
                    },
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 22.sp,
                    color = colors.ink,
                    letterSpacing = (-1).sp,
                )
                Text(
                    text = "focus guard",
                    fontSize = 10.sp,
                    color = colors.muted,
                    lineHeight = 10.sp,
                    modifier = Modifier.offset(y = (-4).dp),
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Live Verdiqt Light / Dark Theme Switcher
            Box(
                modifier = Modifier
                    .height(36.dp)
                    .verdiqtBox(
                        colors = colors,
                        background = if (colors.isDark) colors.cardBg else colors.amber,
                        shadowOffset = if (colors.isDark) 0.dp else 2.dp,
                    )
                    .clickable { onToggleTheme() }
                    .padding(horizontal = 10.dp)
                    .semantics {
                        contentDescription = if (colors.isDark) "Switch to Light Studio theme" else "Switch to Dark Grid theme"
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (colors.isDark) "LIGHT" else "DARK",
                    color = if (colors.isDark) colors.amber else Color(0xFF14131A),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.8.sp,
                )
            }

            // Top-right profile icon (placeholder for future profile)
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .verdiqtBox(
                        colors = colors,
                        background = colors.sheetBg,
                        shadowOffset = if (colors.isDark) 0.dp else 2.dp,
                    )
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = { /* Future profile */ },
                    )
                    .semantics { contentDescription = "Profile (coming soon)" },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(18.dp)) {
                    val sw = 2.dp.toPx()
                    drawCircle(
                        color = colors.ink,
                        radius = size.minDimension * 0.2f,
                        center = Offset(size.width / 2f, size.height * 0.34f),
                        style = Stroke(sw),
                    )
                    val path = Path().apply {
                        moveTo(size.width * 0.16f, size.height * 0.86f)
                        cubicTo(
                            size.width * 0.16f, size.height * 0.58f,
                            size.width * 0.84f, size.height * 0.58f,
                            size.width * 0.84f, size.height * 0.86f,
                        )
                    }
                    drawPath(path, colors.ink, style = Stroke(sw, cap = StrokeCap.Square))
                }
            }
        }
    }
}

// ══════════════════════════════════════════════════════════════════
//  MARQUEE RIBBON DECORATION
// ══════════════════════════════════════════════════════════════════

@Composable
private fun KatonMarqueeRibbon(
    colors: KatonColors,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val path = Path().apply {
            moveTo(-size.width * 0.1f, size.height * 0.82f)
            cubicTo(
                size.width * 0.25f, size.height * 0.25f,
                size.width * 0.72f, size.height * 0.92f,
                size.width * 1.1f, size.height * 0.18f,
            )
        }
        drawPath(
            path = path,
            color = colors.ribbonColor.copy(alpha = if (colors.isDark) 0.78f else 0.92f),
            style = Stroke(width = 24.dp.toPx(), cap = StrokeCap.Butt),
        )
    }
}

// ══════════════════════════════════════════════════════════════════
//  BEAT MODE HERO (15-tap KO challenge)
// ══════════════════════════════════════════════════════════════════

@Composable
private fun KatonBeatModeHero(
    colors: KatonColors,
    hp: Int,
    maxHp: Int,
    mood: MascotMood,
    rankLevel: Int,
    shakePx: Float,
    hitFlash: Boolean,
    popups: List<HitPopup>,
    onTapMascot: () -> Unit,
    onCancel: () -> Unit,
    onRevive: () -> Unit,
) {
    val isKo = hp <= 0
    val hpFraction by animateFloatAsState(
        targetValue = (hp.toFloat() / maxHp.coerceAtLeast(1)).coerceIn(0f, 1f),
        animationSpec = tween(140, easing = FastOutSlowInEasing),
        label = "mascotHp",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verdiqtBox(
                colors = colors,
                background = if (isKo) colors.beatArenaKoBg else colors.beatArenaBg,
                borderColor = if (isKo) colors.error else colors.orange,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(
            modifier = Modifier
                .background(if (isKo) colors.error else colors.orange)
                .border(1.dp, Color(0xFF14131A))
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(
                text = if (isKo) "SEAL BROKEN — CONTROLLER OFF" else "TAP CONSOLE TO DISABLE",
                color = if (isKo) Color.White else colors.onOrange,
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.8.sp,
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            KatonConsoleMascotSlot(
                colors = colors,
                mood = mood,
                rankLevel = rankLevel,
                shakePx = shakePx,
                hitFlash = hitFlash,
                onClick = onTapMascot,
                modifier = Modifier.size(width = 160.dp, height = 142.dp),
            )

            popups.forEach { pop ->
                androidx.compose.runtime.key(pop.id) {
                    FloatingHitBadge(
                        colors = colors,
                        text = pop.text,
                        xFraction = pop.xFraction,
                        modifier = Modifier.align(Alignment.TopStart),
                    )
                }
            }
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "SEAL INTEGRITY",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    color = colors.muted,
                    letterSpacing = 0.7.sp,
                )
                Text(
                    "$hp / $maxHp",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    color = if (isKo) colors.error else colors.orange,
                )
            }
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .background(colors.trackEmpty)
                    .border(1.dp, colors.border),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(hpFraction)
                        .background(if (isKo) colors.error else colors.orange)
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                if (isKo) {
                    Box(
                        modifier = Modifier
                            .verdiqtBox(colors = colors, background = colors.green, borderColor = Color(0xFF14131A))
                            .clickable { onRevive() }
                            .padding(horizontal = 16.dp, vertical = 7.dp),
                    ) {
                        Text(
                            "REVIVE & TURN ON",
                            color = colors.onGreen,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .verdiqtBox(colors = colors, background = colors.sheetBg)
                            .clickable { onCancel() }
                            .padding(horizontal = 16.dp, vertical = 7.dp),
                    ) {
                        Text(
                            "CANCEL (KEEP ON)",
                            color = colors.ink,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingHitBadge(
    colors: KatonColors,
    text: String,
    xFraction: Float,
    modifier: Modifier = Modifier,
) {
    val rise = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        rise.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
    }
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val px = (maxWidth.value * xFraction).dp
        val py = (28f - rise.value * 34f).dp
        Box(
            modifier = Modifier
                .offset(x = px, y = py)
                .graphicsLayer { alpha = (1f - rise.value).coerceIn(0f, 1f) }
                .background(colors.amber)
                .border(1.dp, Color(0xFF14131A))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
            Text(text, color = Color(0xFF14131A), fontSize = 11.sp, fontWeight = FontWeight.Black)
        }
    }
}

// ══════════════════════════════════════════════════════════════════
//  MASCOT PLACEHOLDER SLOT (Swap this composable with future 3D asset!)
// ══════════════════════════════════════════════════════════════════

enum class MascotMood { HAPPY, HURT, KO }

/**
 * Single drop-in slot for the hero mascot.
 * Replace the Canvas drawing inside with your 3D PNG / Lottie / Rive asset later.
 */
@Composable
private fun KatonConsoleMascotSlot(
    colors: KatonColors,
    mood: MascotMood,
    rankLevel: Int,
    shakePx: Float,
    hitFlash: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shellColor = when {
        hitFlash -> colors.amber
        mood == MascotMood.KO -> if (colors.isDark) Color(0xFF2A2832) else Color(0xFF8C8996)
        else -> Color(0xFFFF5A1A)
    }

    val hitScale by animateFloatAsState(
        targetValue = if (hitFlash) 0.91f else 1f,
        animationSpec = tween(65, easing = FastOutSlowInEasing),
        label = "mascotHitScale",
    )

    Box(
        modifier = modifier
            .offset { IntOffset(shakePx.roundToInt(), 0) }
            .graphicsLayer { scaleX = hitScale; scaleY = hitScale }
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onClick,
            )
            .semantics {
                contentDescription = when (mood) {
                    MascotMood.HAPPY -> "KATON mascot console"
                    MascotMood.HURT -> "Tap mascot console to disable App Controller"
                    MascotMood.KO -> "Mascot defeated. Tap to revive App Controller"
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val ink = Color(0xFF14131A)
            val outline = 2.5.dp.toPx()

            // Ground shadow oval (light mode)
            if (!colors.isDark) {
                drawOval(
                    color = ink.copy(alpha = 0.14f),
                    topLeft = Offset(w * 0.18f, h * 0.90f),
                    size = Size(w * 0.64f, h * 0.08f),
                )
            }

            // Blue side shell (3D depth illusion)
            drawRoundRect(
                color = colors.blue,
                topLeft = Offset(w * 0.14f, h * 0.08f),
                size = Size(w * 0.68f, h * 0.80f),
                cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
            )
            drawRoundRect(
                color = ink,
                topLeft = Offset(w * 0.14f, h * 0.08f),
                size = Size(w * 0.68f, h * 0.80f),
                cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                style = Stroke(outline),
            )

            // Front orange console housing
            val bodyLeft = w * 0.20f
            val bodyTop = h * 0.06f
            val bodyW = w * 0.66f
            val bodyH = h * 0.80f
            drawRoundRect(
                color = shellColor,
                topLeft = Offset(bodyLeft, bodyTop),
                size = Size(bodyW, bodyH),
                cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
            )
            drawRoundRect(
                color = ink,
                topLeft = Offset(bodyLeft, bodyTop),
                size = Size(bodyW, bodyH),
                cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                style = Stroke(outline),
            )

            // Dark LED screen bezel
            val scrLeft = bodyLeft + bodyW * 0.11f
            val scrTop = bodyTop + bodyH * 0.10f
            val scrW = bodyW * 0.78f
            val scrH = bodyH * 0.46f
            drawRoundRect(
                color = Color(0xFF121117),
                topLeft = Offset(scrLeft, scrTop),
                size = Size(scrW, scrH),
                cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx()),
            )
            drawRoundRect(
                color = ink,
                topLeft = Offset(scrLeft, scrTop),
                size = Size(scrW, scrH),
                cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx()),
                style = Stroke(1.8.dp.toPx()),
            )

            // Pixel-art expression inside LED screen
            val cx = scrLeft + scrW / 2f
            val cy = scrTop + scrH / 2f
            val eyeDx = scrW * 0.22f
            val eyeY = cy - scrH * 0.10f
            when (mood) {
                MascotMood.HAPPY -> {
                    val es = 8.dp.toPx()
                    drawRect(Color(0xFF1FBF6F), Offset(cx - eyeDx - es / 2, eyeY - es / 2), Size(es, es))
                    drawRect(Color(0xFF1FBF6F), Offset(cx + eyeDx - es / 2, eyeY - es / 2), Size(es, es))
                    // Cute pixel sparkle accents
                    drawRect(colors.pink, Offset(scrLeft + 6.dp.toPx(), scrTop + 6.dp.toPx()), Size(4.dp.toPx(), 4.dp.toPx()))
                    drawRect(colors.teal, Offset(scrLeft + scrW - 10.dp.toPx(), scrTop + 6.dp.toPx()), Size(4.dp.toPx(), 4.dp.toPx()))
                    // Pixel smile
                    drawRect(colors.amber, Offset(cx - 10.dp.toPx(), cy + 7.dp.toPx()), Size(5.dp.toPx(), 4.dp.toPx()))
                    drawRect(colors.amber, Offset(cx - 4.dp.toPx(), cy + 10.dp.toPx()), Size(8.dp.toPx(), 4.dp.toPx()))
                    drawRect(colors.amber, Offset(cx + 5.dp.toPx(), cy + 7.dp.toPx()), Size(5.dp.toPx(), 4.dp.toPx()))
                }
                MascotMood.HURT -> {
                    // Squinting hurt eyes
                    drawLine(colors.amber, Offset(cx - eyeDx - 6.dp.toPx(), eyeY - 4.dp.toPx()), Offset(cx - eyeDx + 5.dp.toPx(), eyeY), 3.dp.toPx(), StrokeCap.Square)
                    drawLine(colors.amber, Offset(cx - eyeDx - 6.dp.toPx(), eyeY + 4.dp.toPx()), Offset(cx - eyeDx + 5.dp.toPx(), eyeY), 3.dp.toPx(), StrokeCap.Square)
                    drawLine(colors.amber, Offset(cx + eyeDx + 6.dp.toPx(), eyeY - 4.dp.toPx()), Offset(cx + eyeDx - 5.dp.toPx(), eyeY), 3.dp.toPx(), StrokeCap.Square)
                    drawLine(colors.amber, Offset(cx + eyeDx + 6.dp.toPx(), eyeY + 4.dp.toPx()), Offset(cx + eyeDx - 5.dp.toPx(), eyeY), 3.dp.toPx(), StrokeCap.Square)
                    // Flat tense mouth
                    drawRect(Color(0xFFFF2A1A), Offset(cx - 11.dp.toPx(), cy + 8.dp.toPx()), Size(22.dp.toPx(), 4.dp.toPx()))
                }
                MascotMood.KO -> {
                    // X X eyes
                    val r = 5.5.dp.toPx()
                    drawLine(Color(0xFFFF2A1A), Offset(cx - eyeDx - r, eyeY - r), Offset(cx - eyeDx + r, eyeY + r), 3.2.dp.toPx())
                    drawLine(Color(0xFFFF2A1A), Offset(cx - eyeDx + r, eyeY - r), Offset(cx - eyeDx - r, eyeY + r), 3.2.dp.toPx())
                    drawLine(Color(0xFFFF2A1A), Offset(cx + eyeDx - r, eyeY - r), Offset(cx + eyeDx + r, eyeY + r), 3.2.dp.toPx())
                    drawLine(Color(0xFFFF2A1A), Offset(cx + eyeDx + r, eyeY - r), Offset(cx + eyeDx - r, eyeY + r), 3.2.dp.toPx())
                    drawRect(Color(0xFFA6A6A6), Offset(cx - 8.dp.toPx(), cy + 7.dp.toPx()), Size(16.dp.toPx(), 6.dp.toPx()))
                }
            }

            // 4-button D-pad
            val dCx = bodyLeft + bodyW * 0.28f
            val dCy = bodyTop + bodyH * 0.74f
            val dr = 3.2.dp.toPx()
            val dd = 5.5.dp.toPx()
            drawCircle(ink, dr, Offset(dCx - dd, dCy))
            drawCircle(ink, dr, Offset(dCx + dd, dCy))
            drawCircle(ink, dr, Offset(dCx, dCy - dd))
            drawCircle(ink, dr, Offset(dCx, dCy + dd))

            // Big tactile confirm button
            val bCx = bodyLeft + bodyW * 0.70f
            val bCy = bodyTop + bodyH * 0.74f
            val bR = bodyW * 0.17f
            drawCircle(Color(0xFFF6F5F9), bR, Offset(bCx, bCy))
            drawCircle(ink, bR, Offset(bCx, bCy), style = Stroke(2.2.dp.toPx()))
            if (mood == MascotMood.KO) {
                drawLine(ink, Offset(bCx - 6.dp.toPx(), bCy), Offset(bCx + 6.dp.toPx(), bCy), 2.8.dp.toPx())
            } else {
                val check = Path().apply {
                    moveTo(bCx - 6.dp.toPx(), bCy)
                    lineTo(bCx - 1.5.dp.toPx(), bCy + 4.5.dp.toPx())
                    lineTo(bCx + 6.dp.toPx(), bCy - 4.dp.toPx())
                }
                drawPath(check, ink, style = Stroke(2.8.dp.toPx(), cap = StrokeCap.Square, join = StrokeJoin.Miter))
            }

            // Hanging teal charm tag
            val tagW = 18.dp.toPx()
            val tagH = 11.dp.toPx()
            drawRoundRect(
                color = colors.teal,
                topLeft = Offset(bodyLeft + bodyW * 0.42f, bodyTop + bodyH - 2.dp.toPx()),
                size = Size(tagW, tagH),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
            )
            drawRoundRect(
                color = ink,
                topLeft = Offset(bodyLeft + bodyW * 0.42f, bodyTop + bodyH - 2.dp.toPx()),
                size = Size(tagW, tagH),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                style = Stroke(1.8.dp.toPx()),
            )
        }

        // Tilted "LVL 1" sticker badge
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = 2.dp, y = 20.dp)
                .rotate(-10f)
                .verdiqtBox(
                    colors = colors,
                    background = colors.amber,
                    borderColor = Color(0xFF14131A),
                    borderWidth = 1.5.dp,
                    shadowOffset = if (colors.isDark) 0.dp else 2.dp,
                )
                .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
            Text(
                text = "LVL $rankLevel",
                color = Color(0xFF14131A),
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
            )
        }
    }
}

// ══════════════════════════════════════════════════════════════════
//  RANK BAR (1 → 2)
// ══════════════════════════════════════════════════════════════════

@Composable
private fun KatonRankBar(
    colors: KatonColors,
    currentRank: Int,
    nextRank: Int,
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val animProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(550, easing = FastOutSlowInEasing),
        label = "rankProgress",
    )
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .background(colors.green)
                .border(1.5.dp, Color(0xFF14131A)),
            contentAlignment = Alignment.Center,
        ) {
            Text("$currentRank", color = colors.onGreen, fontSize = 12.sp, fontWeight = FontWeight.Black)
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .height(14.dp)
                .background(colors.trackEmpty)
                .border(1.5.dp, colors.border),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animProgress.coerceAtLeast(0.06f))
                    .background(colors.amber)
                    .drawBehind {
                        drawLine(
                            color = Color(0xFF14131A),
                            start = Offset(size.width, 0f),
                            end = Offset(size.width, size.height),
                            strokeWidth = 1.5.dp.toPx(),
                        )
                    }
            )
        }

        Box(
            modifier = Modifier
                .size(26.dp)
                .background(colors.orange)
                .border(1.5.dp, Color(0xFF14131A)),
            contentAlignment = Alignment.Center,
        ) {
            Text("$nextRank", color = colors.onOrange, fontSize = 12.sp, fontWeight = FontWeight.Black)
        }
    }
}

// ══════════════════════════════════════════════════════════════════
//  PIE CHART CARD ("Total time on phone")
// ══════════════════════════════════════════════════════════════════

@Composable
private fun UsagePieCard(
    colors: KatonColors,
    slices: List<UsageStatsHelper.PieSlice>,
    totalMillis: Long,
    usageGranted: Boolean,
    showLegend: Boolean,
    onRequestUsage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val slicePalette = listOf(colors.blue, colors.orange, colors.amber, colors.green)

    Column(
        modifier = modifier
            .verdiqtBox(colors = colors, background = colors.cardBg)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "TOTAL TIME",
            color = colors.orange,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.8.sp,
            modifier = Modifier.align(Alignment.Start),
        )
        Spacer(Modifier.height(6.dp))

        if (slices.isEmpty()) {
            Box(
                modifier = Modifier
                    .size(74.dp)
                    .background(colors.trackEmpty, CircleShape)
                    .border(1.5.dp, colors.border, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "0m",
                    color = colors.muted,
                    fontWeight = FontWeight.Black,
                    fontSize = 13.sp,
                )
            }
            Spacer(Modifier.height(4.dp))
            if (!usageGranted) {
                Text(
                    "ENABLE ACCESS",
                    color = colors.blue,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.clickable { onRequestUsage() },
                )
            } else {
                Text(
                    "No usage yet",
                    color = colors.subtle,
                    fontSize = 10.sp,
                )
            }
        } else {
            val total = totalMillis.coerceAtLeast(1L).toFloat()
            Canvas(modifier = Modifier.size(76.dp)) {
                var startAngle = -90f
                slices.forEachIndexed { idx, slice ->
                    val sweep = (slice.millis.toFloat() / total) * 360f
                    val color = slicePalette.getOrElse(idx) { colors.purple }
                    drawArc(
                        color = color,
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = true,
                    )
                    drawArc(
                        color = if (colors.isDark) Color(0xFF060606) else Color(0xFF14131A),
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = true,
                        style = Stroke(width = 1.6.dp.toPx()),
                    )
                    startAngle += sweep
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = formatTotalMillis(totalMillis),
                color = colors.ink,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                fontSize = 12.sp,
            )

            if (showLegend) {
                Spacer(Modifier.height(4.dp))
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    slices.forEachIndexed { idx, slice ->
                        val pct = ((slice.millis * 100f) / total).roundToInt()
                        val dotCol = slicePalette.getOrElse(idx) { colors.purple }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(Modifier.size(7.dp).background(dotCol))
                            Text(
                                "${slice.label.take(10)} $pct%",
                                color = colors.muted,
                                fontSize = 9.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

// ══════════════════════════════════════════════════════════════════
//  ACTIVE SECTION CARD (Row 1: App Controller, Row 2: Placeholder)
// ══════════════════════════════════════════════════════════════════

@Composable
private fun ActiveSectionCard(
    colors: KatonColors,
    controllerEnabled: Boolean,
    onToggleController: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .verdiqtBox(colors = colors, background = colors.cardBg)
            .padding(10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "ACTIVE SECTION",
            color = colors.tealInk,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.8.sp,
        )

        Spacer(Modifier.height(10.dp))

        // Row 1: App Controller (wired to Mascot Beat-to-KO mechanic!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleController(!controllerEnabled) }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "CTRL",
                color = colors.ink,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
            )
            KatonStatusChipToggle(
                colors = colors,
                checked = controllerEnabled,
            )
        }

        Spacer(Modifier.height(8.dp))

        // Row 2: Visual placeholder toggle (no wired action yet)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "SLOT 2",
                color = colors.subtle,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
            KatonStatusChipToggle(
                colors = colors,
                checked = false,
                placeholder = true,
            )
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = if (controllerEnabled) "OFF → Beat KO" else "Tap ON to revive",
            color = colors.subtle,
            fontSize = 10.sp,
        )
    }
}

@Composable
private fun KatonStatusChipToggle(
    colors: KatonColors,
    checked: Boolean,
    placeholder: Boolean = false,
) {
    val bg = when {
        placeholder -> colors.trackEmpty
        checked -> colors.green
        else -> colors.error
    }
    val fg = when {
        placeholder -> colors.subtle
        checked -> colors.onGreen
        else -> Color.White
    }
    Box(
        modifier = Modifier
            .background(bg)
            .border(1.dp, if (placeholder) colors.borderHairline else Color(0xFF14131A))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = if (checked) "ON" else "OFF",
            color = fg,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
        )
    }
}

// ══════════════════════════════════════════════════════════════════
//  MONITORING APPLICATION SECTION
// ══════════════════════════════════════════════════════════════════

@Composable
private fun MonitoringAppsSection(
    colors: KatonColors,
    apps: List<MonitoredAppUi>,
    packageManager: PackageManager,
    expanded: Boolean,
    onAddApp: () -> Unit,
    onEditBudget: (MonitoredApp) -> Unit,
    onRemoveApp: (MonitoredApp) -> Unit,
) {
    val displayed = if (expanded) apps else apps.take(2)
    val badgeColors = listOf(colors.pink, colors.blue, colors.purple, colors.orange)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verdiqtBox(colors = colors, background = colors.cardNestedBg)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawLine(
                        color = colors.borderHairline,
                        start = Offset(0f, size.height),
                        end = Offset(size.width, size.height),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "MONITORING (${apps.size})",
                color = colors.ink,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.8.sp,
            )
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .background(colors.orange)
                    .border(1.dp, Color(0xFF14131A))
                    .clickable { onAddApp() }
                    .semantics { contentDescription = "Add app to monitor" },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "+",
                    color = colors.onOrange,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black,
                )
            }
        }

        if (displayed.isEmpty()) {
            Text(
                text = "No apps monitored yet. Tap + to gate one.",
                color = colors.muted,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
            )
        } else {
            displayed.forEachIndexed { idx, row ->
                KatonAppRow(
                    colors = colors,
                    row = row,
                    badgeColor = badgeColors[idx % badgeColors.size],
                    packageManager = packageManager,
                    showActions = expanded,
                    onEditBudget = { onEditBudget(row.app) },
                    onRemove = { onRemoveApp(row.app) },
                )
            }
        }
    }
}

@Composable
private fun KatonAppRow(
    colors: KatonColors,
    row: MonitoredAppUi,
    badgeColor: Color,
    packageManager: PackageManager,
    showActions: Boolean,
    onEditBudget: () -> Unit,
    onRemove: () -> Unit,
) {
    val iconBitmap = remember(row.app.packageName) {
        try {
            drawableToBitmap(packageManager.getApplicationIcon(row.app.packageName))
        } catch (_: Exception) {
            null
        }
    }

    val ratio = if (row.app.dailyBudgetMinutes > 0) {
        (row.minutesUsedToday.toFloat() / row.app.dailyBudgetMinutes).coerceIn(0f, 1f)
    } else 0f
    val pct = (ratio * 100f).roundToInt()
    val barColor = when {
        ratio >= 1f -> colors.error
        ratio >= 0.7f -> colors.amber
        else -> colors.green
    }
    val pctTextColor = when {
        ratio >= 1f -> colors.error
        ratio >= 0.7f -> colors.amberInk
        else -> colors.green
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (showActions) {
                    Modifier
                        .background(colors.cardBg)
                        .border(1.dp, colors.border)
                        .padding(8.dp)
                } else Modifier
            ),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap.asImageBitmap(),
                    contentDescription = row.app.displayName,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(0.dp))
                        .border(1.dp, colors.border),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(badgeColor)
                        .border(1.dp, Color(0xFF14131A)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        row.app.displayName.take(1).uppercase(),
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = row.app.displayName.uppercase(),
                    color = colors.ink,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .background(colors.trackEmpty)
                        .border(0.8.dp, colors.borderHairline),
                ) {
                    if (ratio > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(ratio)
                                .background(barColor)
                        )
                    }
                }
            }

            Text(
                text = "$pct%",
                color = pctTextColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.width(38.dp),
                textAlign = TextAlign.End,
            )
        }

        if (showActions) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${row.minutesUsedToday}m / ${row.app.dailyBudgetMinutes}m",
                    color = colors.muted,
                    fontSize = 10.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .background(colors.sheetBg)
                            .border(1.dp, colors.border)
                            .clickable { onEditBudget() }
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text("EDIT", color = colors.ink, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    }
                    Box(
                        modifier = Modifier
                            .background(colors.error)
                            .border(1.dp, Color(0xFF14131A))
                            .clickable { onRemove() }
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text("DEL", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}

// ══════════════════════════════════════════════════════════════════
//  HELPERS
// ══════════════════════════════════════════════════════════════════

private fun formatTotalMillis(millis: Long): String {
    val totalMin = (millis / 60_000L).toInt()
    val h = totalMin / 60
    val m = totalMin % 60
    return if (h > 0) "${h}H ${m}M" else "${m}M"
}

private fun fallbackAppName(pm: PackageManager, pkg: String): String {
    return try {
        val info = pm.getApplicationInfo(pkg, 0)
        pm.getApplicationLabel(info).toString()
    } catch (_: Exception) {
        val parts = pkg.split('.')
        when {
            parts.size >= 2 && parts.last() == "android" -> parts[parts.size - 2]
            else -> parts.lastOrNull()?.takeIf { it.isNotBlank() } ?: pkg
        }
    }
}
