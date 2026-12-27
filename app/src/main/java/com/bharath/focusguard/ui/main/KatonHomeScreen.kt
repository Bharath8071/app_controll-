package com.bharath.focusguard.ui.main

import android.content.pm.PackageManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bharath.focusguard.data.local.entities.MonitoredApp
import com.bharath.focusguard.ui.theme.KatonColors
import com.bharath.focusguard.ui.theme.KatonFonts
import com.bharath.focusguard.ui.theme.KatonRadius
import com.bharath.focusguard.ui.theme.KatonThemeState
import com.bharath.focusguard.ui.theme.LocalKatonColors
import com.bharath.focusguard.ui.theme.katonStyle
import com.bharath.focusguard.ui.theme.verdiqtBackground
import com.bharath.focusguard.ui.theme.verdiqtBox
import com.bharath.focusguard.util.KatonFeedback
import com.bharath.focusguard.util.UsageStatsHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.random.Random

private const val MAX_MASCOT_HP = 38
private const val HIT_COOLDOWN_MS = 500L // Forces slow, deliberate hits — prevents rapid spam-killing
private const val HEAL_IDLE_MS = 3_000L
private const val PET_PURR_INTERVAL_DP = 140f
private const val PET_TO_REVIVE_DP = 950f // ~3–4 seconds of gentle continuous petting

private val Stage1Lines = listOf("why...?", "ouch...", "I just want to help", "hey... that hurt")
private val Stage2Lines = listOf("please stop...", "think of your goals...", "it really hurts...", "why are you doing this?")
private val Stage3Lines = listOf("I trusted you...", "don't leave me...", "almost gone...", "please... no more")

private data class GuiltWhimper(val id: Long, val text: String, val xFraction: Float)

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
    onOpenMenu: () -> Unit = {},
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
    points: Int = 0,
    rankCurrent: Int = 1,
    rankNext: Int = 2,
    rankProgress: Float = 0.08f,
) {
    val colors = LocalKatonColors.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var sheetExpanded by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    // Guilt-driven 38 HP mascot state (no HP bar/number shown — pain shows across the whole app!)
    var mascotHp by remember { mutableIntStateOf(if (controllerEnabled) MAX_MASCOT_HP else 0) }
    var lastHitMillis by remember { mutableLongStateOf(0L) }
    var lastTapToken by remember { mutableIntStateOf(0) }
    var isHealing by remember { mutableStateOf(false) }
    var postHealSad by remember { mutableStateOf(false) }
    var guiltLine by remember { mutableStateOf("") }
    var hitBruise by remember { mutableStateOf(false) }
    var nextWhimperId by remember { mutableIntStateOf(0) }
    val whimpers = remember { mutableStateListOf<GuiltWhimper>() }
    val shakeOffset = remember { Animatable(0f) }

    // Gentle petting revival progress (0f..1f) while dead / KO'd
    var petProgress by remember { mutableFloatStateOf(0f) }
    var petAccumSincePurr by remember { mutableFloatStateOf(0f) }
    var isBeingPetted by remember { mutableStateOf(false) }

    // Sync whole-app damage state so every screen (Home, Stats, Settings, Permissions, Overlays) reacts!
    val hpRatio = (mascotHp.toFloat() / MAX_MASCOT_HP.toFloat()).coerceIn(0f, 1f)
    val effectiveDamage = when {
        !controllerEnabled || mascotHp <= 0 -> (1f - petProgress).coerceIn(0f, 1f)
        else -> (1f - hpRatio).coerceIn(0f, 1f)
    }
    LaunchedEffect(effectiveDamage) {
        KatonThemeState.damage = effectiveDamage
    }

    // Sync with external controller changes (e.g., 1:00 AM auto-revive!)
    LaunchedEffect(controllerEnabled) {
        if (controllerEnabled && mascotHp <= 0) {
            mascotHp = MAX_MASCOT_HP
            petProgress = 0f
            isHealing = false
            postHealSad = false
            guiltLine = ""
        } else if (!controllerEnabled) {
            mascotHp = 0
            isHealing = false
            postHealSad = false
        }
    }

    // 3-second idle auto-heal: if user stops hurting it before 0 HP, it heals back with a sad face
    LaunchedEffect(lastTapToken, controllerEnabled) {
        if (!controllerEnabled || mascotHp <= 0 || mascotHp >= MAX_MASCOT_HP) {
            isHealing = false
            return@LaunchedEffect
        }
        isHealing = false
        delay(HEAL_IDLE_MS)
        isHealing = true
        guiltLine = "still hurts..."
        while (mascotHp < MAX_MASCOT_HP && controllerEnabled) {
            delay(85L)
            mascotHp = (mascotHp + 1).coerceAtMost(MAX_MASCOT_HP)
        }
        if (controllerEnabled) {
            isHealing = false
            postHealSad = true
            guiltLine = "glad you stopped..."
            KatonFeedback.playHealed(context)
            delay(2000L)
            postHealSad = false
            guiltLine = ""
        }
    }

    val damageStage = when {
        !controllerEnabled || mascotHp <= 0 -> 4
        hpRatio <= 0.33f -> 3
        hpRatio <= 0.66f -> 2
        mascotHp < MAX_MASCOT_HP -> 1
        else -> 0
    }

    val mascotMood = when {
        !controllerEnabled || mascotHp <= 0 -> when {
            petProgress >= 0.72f -> MascotMood.SAD_HEAL
            petProgress >= 0.28f -> MascotMood.SLEEPY_STIR
            else -> MascotMood.KO
        }
        isHealing || postHealSad -> MascotMood.SAD_HEAL
        damageStage == 3 -> MascotMood.CRITICAL
        damageStage == 2 -> MascotMood.CRYING
        damageStage == 1 -> MascotMood.HURT
        else -> MascotMood.HAPPY
    }

    val appLabels = remember(apps) {
        apps.associate { it.app.packageName to it.app.displayName }
    }

    val donutSlices = remember(usageGranted, todayPhoneUsage, apps, appLabels) {
        val rawRows = if (usageGranted && todayPhoneUsage.isNotEmpty()) {
            todayPhoneUsage
        } else {
            apps.filter { it.minutesUsedToday > 0 }
                .map { it.app.packageName to (it.minutesUsedToday * 60_000L) }
        }
        UsageStatsHelper.topThreePlusOther(rawRows) { pkg ->
            appLabels[pkg] ?: fallbackAppName(packageManager, pkg)
        }
    }
    val totalPhoneMillis = remember(donutSlices) { donutSlices.sumOf { it.millis } }

    fun spawnWhisper(text: String) {
        val id = (++nextWhimperId).toLong()
        val xFrac = 0.16f + Random.nextFloat() * 0.56f
        whimpers.add(GuiltWhimper(id, text, xFrac))
        scope.launch {
            delay(850L)
            whimpers.removeAll { it.id == id }
        }
    }

    fun handleMascotTap() {
        // When KO'd / sleeping: single taps do NOT heal! Prompt gentle petting instead.
        if (!controllerEnabled || mascotHp <= 0) {
            guiltLine = "be gentle... stroke softly"
            spawnWhisper("pet gently")
            KatonFeedback.playResist(context)
            scope.launch {
                shakeOffset.snapTo(0f)
                shakeOffset.animateTo(-4f, tween(55))
                shakeOffset.animateTo(4f, tween(65))
                shakeOffset.animateTo(0f, tween(70))
            }
            return
        }

        // Enforce deliberate slow cooldown so frantic rapid tapping won't instantly kill it
        val now = System.currentTimeMillis()
        if (now - lastHitMillis < HIT_COOLDOWN_MS) {
            KatonFeedback.playResist(context)
            return
        }
        lastHitMillis = now

        if (sheetExpanded) sheetExpanded = false
        isHealing = false
        postHealSad = false
        val newHp = (mascotHp - 1).coerceAtLeast(0)
        mascotHp = newHp
        lastTapToken++

        val newRatio = newHp.toFloat() / MAX_MASCOT_HP.toFloat()
        val stage = when {
            newHp == 0 -> 4
            newRatio <= 0.33f -> 3
            newRatio <= 0.66f -> 2
            else -> 1
        }

        guiltLine = when (stage) {
            1 -> Stage1Lines[Random.nextInt(Stage1Lines.size)]
            2 -> Stage2Lines[Random.nextInt(Stage2Lines.size)]
            3 -> Stage3Lines[Random.nextInt(Stage3Lines.size)]
            else -> "sleeping until 1 AM · gently pet to wake"
        }

        if (stage < 4 && (newHp % 2 == 0 || stage >= 2)) {
            spawnWhisper(
                when (stage) {
                    1 -> "ouch"
                    2 -> "stop..."
                    else -> "why..."
                }
            )
        }

        val shakeMag = when (stage) {
            1 -> 9f
            2 -> 13f
            3 -> 6f
            else -> 5f
        }
        scope.launch {
            hitBruise = true
            shakeOffset.snapTo(0f)
            shakeOffset.animateTo(-shakeMag, tween(75))
            shakeOffset.animateTo(shakeMag * 0.5f, tween(95))
            shakeOffset.animateTo(0f, tween(120))
            delay(75L)
            hitBruise = false
        }

        if (newHp == 0) {
            petProgress = 0f
            petAccumSincePurr = 0f
            KatonFeedback.playKo(context)
            onSetControllerEnabled(false)
        } else {
            KatonFeedback.playHit(context, stage)
        }
    }

    fun handleGentleStroke(dragDeltaPx: Offset) {
        if (controllerEnabled && mascotHp > 0) return
        val distDp = hypot(dragDeltaPx.x, dragDeltaPx.y) / density.density
        // Ignore harsh/super-fast flicks; reward slow tender stroking
        if (distDp <= 0.2f || distDp > 42f) return

        isBeingPetted = true
        val newProgress = (petProgress + distDp / PET_TO_REVIVE_DP).coerceIn(0f, 1f)
        petProgress = newProgress
        petAccumSincePurr += distDp

        guiltLine = when {
            newProgress >= 0.78f -> "oh... that feels warm"
            newProgress >= 0.40f -> "mm... thank you..."
            else -> "keep petting gently..."
        }

        if (petAccumSincePurr >= PET_PURR_INTERVAL_DP) {
            petAccumSincePurr = 0f
            KatonFeedback.playPetPurr(context, newProgress)
            spawnWhisper("♥")
        }

        if (newProgress >= 1f) {
            isBeingPetted = false
            petProgress = 0f
            petAccumSincePurr = 0f
            mascotHp = MAX_MASCOT_HP
            guiltLine = "I forgive you..."
            KatonFeedback.playRevive(context)
            onSetControllerEnabled(true)
            scope.launch {
                delay(2200L)
                if (mascotHp == MAX_MASCOT_HP) guiltLine = ""
            }
        }
    }

    // Smooth nested scrolling inside the sheet:
    // - Swiping UP inside the collapsed sheet expands it naturally
    // - Swiping DOWN when already at the top collapses it
    // - Once expanded, scrolling moves smoothly inside the sheet!
    val sheetNestedScroll = remember(sheetExpanded) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!sheetExpanded && available.y < -6f) {
                    sheetExpanded = true
                    return available
                }
                if (sheetExpanded && scrollState.value == 0 && available.y > 14f) {
                    sheetExpanded = false
                    return available
                }
                return Offset.Zero
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .verdiqtBackground(colors)
    ) {
        // Curved diagonal ribbon (dims and bruises with the mascot!)
        KatonMarqueeRibbon(
            colors = colors,
            modifier = Modifier
                .fillMaxWidth()
                .height(175.dp)
                .align(Alignment.TopCenter)
                .padding(top = 86.dp),
        )

        Column(modifier = Modifier.fillMaxSize()) {
            KatonTopBar(
                colors = colors,
                darkTheme = darkTheme,
                onToggleTheme = onToggleTheme,
                onOpenMenu = onOpenMenu,
            )

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val available = maxHeight.coerceAtLeast(420.dp)
                val collapsedHeight = (available * 0.52f).coerceIn(300.dp, 430.dp)
                val expandedHeight = (available * 0.96f).coerceAtLeast(collapsedHeight)

                var sheetDragOffsetPx by remember { mutableFloatStateOf(0f) }
                var isDraggingSheet by remember { mutableStateOf(false) }
                val baseSheetHeight = if (sheetExpanded) expandedHeight else collapsedHeight
                val draggedSheetHeight = with(density) {
                    (baseSheetHeight - sheetDragOffsetPx.toDp()).coerceIn(collapsedHeight, expandedHeight)
                }
                val animatedSheetHeight by animateDpAsState(
                    targetValue = baseSheetHeight,
                    animationSpec = spring(
                        dampingRatio = 0.88f,
                        stiffness = 300f,
                    ),
                    label = "sheetHeight",
                )
                val sheetHeight = if (isDraggingSheet) draggedSheetHeight else animatedSheetHeight

                val heroHeight = (available - collapsedHeight).coerceAtLeast(210.dp)

                // ── Hero Mascot Section (NO HP bar, NO HP numbers — pure emotion!) ──
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(heroHeight)
                        .padding(horizontal = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(152.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        KatonConsoleMascotSlot(
                            colors = colors,
                            mood = mascotMood,
                            hpRatio = if (!controllerEnabled || mascotHp <= 0) petProgress else hpRatio,
                            damageStage = if (!controllerEnabled || mascotHp <= 0) {
                                when {
                                    petProgress >= 0.7f -> 1
                                    petProgress >= 0.3f -> 2
                                    else -> 4
                                }
                            } else damageStage,
                            rankLevel = rankCurrent,
                            shakePx = shakeOffset.value,
                            hitBruise = hitBruise,
                            isBeingPetted = isBeingPetted,
                            onTap = { handleMascotTap() },
                            onGentleStroke = { delta -> handleGentleStroke(delta) },
                            onStrokeEnd = { isBeingPetted = false },
                            modifier = Modifier.size(width = 168.dp, height = 148.dp),
                        )

                        whimpers.forEach { w ->
                            androidx.compose.runtime.key(w.id) {
                                FloatingGuiltWhisper(
                                    colors = colors,
                                    text = w.text,
                                    xFraction = w.xFraction,
                                    isWarm = w.text == "♥",
                                    modifier = Modifier.align(Alignment.TopStart),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    // When hurt/healing/sleeping show ONLY the quiet emotional whisper (no HP number/bar!)
                    if (mascotHp < MAX_MASCOT_HP || !controllerEnabled || guiltLine.isNotEmpty()) {
                        val whisperText = when {
                            guiltLine.isNotEmpty() -> guiltLine
                            !controllerEnabled || mascotHp <= 0 -> "sleeping until 1 AM · gently pet to wake"
                            else -> "still here..."
                        }
                        Text(
                            text = whisperText,
                            style = katonStyle(
                                family = KatonFonts.Hand,
                                size = 14.sp,
                                color = when {
                                    !controllerEnabled && petProgress > 0.3f -> colors.tealInk
                                    damageStage == 3 && controllerEnabled -> colors.error
                                    else -> colors.muted
                                },
                                weight = FontWeight.Bold,
                            ),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "${points.toString().padStart(5, '0')}↑",
                                style = katonStyle(
                                    family = KatonFonts.Display,
                                    size = 24.sp,
                                    color = colors.ink,
                                    letterSpacing = 0.5.sp,
                                ),
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = "no brakes",
                                style = katonStyle(
                                    family = KatonFonts.Hand,
                                    size = 14.sp,
                                    color = colors.orange,
                                ),
                                modifier = Modifier.rotate(-6f),
                            )
                        }

                        Spacer(Modifier.height(8.dp))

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

                // ── Pull-Up Molded Dashboard Sheet (real-time finger drag + silky settle) ──
                val sheetShape = RoundedCornerShape(topStart = KatonRadius.SheetTop, topEnd = KatonRadius.SheetTop)
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(sheetHeight)
                        .clip(sheetShape)
                        .background(colors.sheetBg, sheetShape)
                        .border(
                            width = if (colors.isDark) 1.dp else 1.5.dp,
                            color = colors.border,
                            shape = sheetShape,
                        )
                ) {
                    // Clean molded drag handle bar ONLY
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(sheetExpanded, collapsedHeight, expandedHeight) {
                                val thresholdPx = with(density) { 44.dp.toPx() }
                                detectVerticalDragGestures(
                                    onDragStart = {
                                        isDraggingSheet = true
                                        sheetDragOffsetPx = 0f
                                    },
                                    onVerticalDrag = { _, dragAmount ->
                                        sheetDragOffsetPx += dragAmount
                                    },
                                    onDragEnd = {
                                        isDraggingSheet = false
                                        if (!sheetExpanded && sheetDragOffsetPx < -thresholdPx) {
                                            sheetExpanded = true
                                        } else if (sheetExpanded && sheetDragOffsetPx > thresholdPx) {
                                            sheetExpanded = false
                                        }
                                        sheetDragOffsetPx = 0f
                                    },
                                    onDragCancel = {
                                        isDraggingSheet = false
                                        sheetDragOffsetPx = 0f
                                    },
                                )
                            }
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() },
                                onClick = { sheetExpanded = !sheetExpanded },
                            )
                            .padding(vertical = 12.dp)
                            .semantics {
                                contentDescription = if (sheetExpanded) "Collapse sheet" else "Expand sheet"
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(46.dp)
                                .height(4.5.dp)
                                .clip(CircleShape)
                                .background(colors.sheetTopAccent)
                        )
                    }

                    // Always-scrollable inner content wired to expand/collapse cleanly via nestedScroll
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .nestedScroll(sheetNestedScroll)
                            .verticalScroll(scrollState)
                            .padding(horizontal = 14.dp)
                            .padding(bottom = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        PermissionBanner(onFix = onOpenPermissions)

                        UsageDonutCard(
                            colors = colors,
                            slices = donutSlices,
                            totalMillis = totalPhoneMillis,
                            usageGranted = usageGranted,
                            onRequestUsage = onRequestUsage,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        MonitoringAppsSection(
                            colors = colors,
                            apps = apps,
                            packageManager = packageManager,
                            expanded = sheetExpanded,
                            onAddApp = onAddAppClick,
                            onEditBudget = onEditBudget,
                            onRemoveApp = onRemoveApp,
                        )

                        AnimatedVisibility(
                            visible = sheetExpanded,
                            enter = fadeIn(),
                            exit = fadeOut(),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (!notificationGranted) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .verdiqtBox(colors = colors, background = colors.cardBg, borderColor = colors.amber)
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                "SESSION ALERTS OFF",
                                                style = katonStyle(KatonFonts.Ui, 11.sp, colors.ink, FontWeight.Black),
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                "Enable notifications for 1-min warnings.",
                                                style = katonStyle(KatonFonts.Ui, 11.sp, colors.muted, FontWeight.Medium),
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Box(
                                            modifier = Modifier
                                                .verdiqtBox(
                                                    colors = colors,
                                                    background = colors.amber,
                                                    borderColor = Color(0xFF14131A),
                                                    cornerRadius = KatonRadius.Control,
                                                    shadowOffset = if (colors.isDark) 0.dp else 2.dp,
                                                )
                                                .clickable { onRequestNotification() }
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                "ENABLE",
                                                style = katonStyle(KatonFonts.Ui, 11.sp, Color(0xFF14131A), FontWeight.Black),
                                                textAlign = TextAlign.Center,
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .verdiqtBox(
                                                colors = colors,
                                                background = colors.orange,
                                                borderColor = if (colors.isDark) colors.orange else Color(0xFF14131A),
                                                cornerRadius = KatonRadius.Control,
                                            )
                                            .clickable { onBlockNow() },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            "I CALL IT — BLOCK NOW",
                                            style = katonStyle(KatonFonts.Display, 12.sp, colors.onOrange, letterSpacing = 0.5.sp),
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .height(44.dp)
                                            .verdiqtBox(
                                                colors = colors,
                                                background = colors.amber,
                                                borderColor = Color(0xFF14131A),
                                                cornerRadius = KatonRadius.Control,
                                            )
                                            .clickable { onAddAppClick() }
                                            .padding(horizontal = 16.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            "+ ADD",
                                            style = katonStyle(KatonFonts.Display, 12.sp, Color(0xFF14131A)),
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(40.dp)
                                        .verdiqtBox(
                                            colors = colors,
                                            background = colors.sheetBg,
                                            borderColor = if (notionConnected) colors.tealInk else colors.border,
                                            cornerRadius = KatonRadius.Control,
                                            shadowOffset = if (colors.isDark) 0.dp else 2.dp,
                                        )
                                        .clickable { onOpenNotion() },
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (notionConnected) colors.teal else colors.subtle)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        if (notionConnected) "NOTION CONNECTED" else "CONNECT NOTION",
                                        style = katonStyle(
                                            family = KatonFonts.Ui,
                                            size = 11.sp,
                                            color = if (notionConnected) colors.tealInk else colors.ink,
                                            weight = FontWeight.Black,
                                            letterSpacing = 0.6.sp,
                                        ),
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ══════════════════════════════════════════════════════════════════
//  SHARED BOTTOM TAB BAR (ALL tabs use Verdiqt molded style!)
// ══════════════════════════════════════════════════════════════════

@Composable
fun KatonBottomTabBar(
    darkTheme: Boolean,
    currentTab: Int,
    onTab: (Int) -> Unit,
) {
    val colors = LocalKatonColors.current
    val labels = listOf("HOME", "STATS", "CONFIG")

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.navBarBg)
            .drawBehind {
                drawLine(
                    color = colors.border,
                    start = Offset(0f, 0f),
                    end = Offset(size.width, 0f),
                    strokeWidth = if (colors.isDark) 1.dp.toPx() else 1.5.dp.toPx(),
                )
            }
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            labels.forEachIndexed { idx, label ->
                val selected = currentTab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .verdiqtBox(
                            colors = colors,
                            background = if (selected) colors.orange else colors.cardBg,
                            borderColor = if (selected && colors.isDark) colors.orange else colors.border,
                            cornerRadius = KatonRadius.Control,
                            shadowOffset = if (selected && !colors.isDark) 2.dp else 0.dp,
                        )
                        .clickable { onTab(idx) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = katonStyle(
                            family = KatonFonts.Display,
                            size = 12.sp,
                            color = if (selected) colors.onOrange else colors.muted,
                            letterSpacing = 0.6.sp,
                        ),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

// ══════════════════════════════════════════════════════════════════
//  SHARED TOP BAR (Used across Home, Stats & Settings!)
// ══════════════════════════════════════════════════════════════════

@Composable
fun KatonTopBar(
    colors: KatonColors = LocalKatonColors.current,
    darkTheme: Boolean = colors.isDark,
    subtitle: String = "focus guard",
    onToggleTheme: () -> Unit,
    onOpenMenu: () -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(60.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .verdiqtBox(
                        colors = colors,
                        background = colors.sheetBg,
                        cornerRadius = KatonRadius.Control,
                        shadowOffset = if (colors.isDark) 0.dp else 2.dp,
                    )
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = onOpenMenu,
                    )
                    .semantics { contentDescription = "Open settings menu" },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(18.dp)) {
                    val stroke = 2.2.dp.toPx()
                    drawLine(colors.ink, Offset(1f, size.height * 0.24f), Offset(size.width - 1f, size.height * 0.24f), stroke, StrokeCap.Round)
                    drawLine(colors.ink, Offset(1f, size.height * 0.50f), Offset(size.width * 0.72f, size.height * 0.50f), stroke, StrokeCap.Round)
                    drawLine(colors.ink, Offset(1f, size.height * 0.76f), Offset(size.width - 1f, size.height * 0.76f), stroke, StrokeCap.Round)
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(verticalArrangement = Arrangement.Center) {
                Text(
                    text = buildAnnotatedString {
                        append("kat")
                        withStyle(SpanStyle(color = colors.orangeLogo)) { append("o") }
                        append("n")
                    },
                    style = katonStyle(KatonFonts.Display, 24.sp, colors.ink, letterSpacing = (-0.5).sp),
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    text = subtitle,
                    style = katonStyle(KatonFonts.Ui, 10.sp, colors.muted, FontWeight.Medium),
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val triggerReveal = com.bharath.focusguard.ui.theme.LocalThemeReveal.current
            var toggleCenter by remember { mutableStateOf(Offset.Zero) }
            Box(
                modifier = Modifier
                    .height(38.dp)
                    .onGloballyPositioned { coords -> toggleCenter = coords.boundsInRoot().center }
                    .verdiqtBox(
                        colors = colors,
                        background = if (darkTheme) colors.cardBg else colors.amber,
                        cornerRadius = KatonRadius.Control,
                        shadowOffset = if (colors.isDark) 0.dp else 2.dp,
                    )
                    .clickable {
                        if (triggerReveal != null) triggerReveal(toggleCenter) else onToggleTheme()
                    }
                    .padding(horizontal = 12.dp)
                    .semantics {
                        contentDescription = if (darkTheme) "Switch to Light theme" else "Switch to Dark theme"
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (darkTheme) "LIGHT" else "DARK",
                    style = katonStyle(KatonFonts.Display, 11.sp, if (darkTheme) colors.amber else Color(0xFF14131A), letterSpacing = 0.6.sp),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }

            Box(
                modifier = Modifier
                    .size(38.dp)
                    .verdiqtBox(
                        colors = colors,
                        background = colors.sheetBg,
                        cornerRadius = KatonRadius.Control,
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
                    drawCircle(colors.ink, size.minDimension * 0.2f, Offset(size.width / 2f, size.height * 0.34f), style = Stroke(sw))
                    val path = Path().apply {
                        moveTo(size.width * 0.16f, size.height * 0.86f)
                        cubicTo(size.width * 0.16f, size.height * 0.58f, size.width * 0.84f, size.height * 0.58f, size.width * 0.84f, size.height * 0.86f)
                    }
                    drawPath(path, colors.ink, style = Stroke(sw, cap = StrokeCap.Round))
                }
            }
        }
    }
}

@Composable
private fun KatonMarqueeRibbon(colors: KatonColors, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val path = Path().apply {
            moveTo(-size.width * 0.1f, size.height * 0.82f)
            cubicTo(size.width * 0.25f, size.height * 0.25f, size.width * 0.72f, size.height * 0.92f, size.width * 1.1f, size.height * 0.18f)
        }
        drawPath(path, colors.ribbonColor.copy(alpha = if (colors.isDark) 0.62f else 0.90f), style = Stroke(width = 24.dp.toPx(), cap = StrokeCap.Butt))
    }
}

@Composable
private fun FloatingGuiltWhisper(
    colors: KatonColors,
    text: String,
    xFraction: Float,
    isWarm: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val drift = remember { Animatable(0f) }
    LaunchedEffect(Unit) { drift.animateTo(1f, tween(820, easing = FastOutSlowInEasing)) }
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val px = (maxWidth.value * xFraction).dp
        val py = (28f - drift.value * 26f).dp
        Box(
            modifier = Modifier
                .offset(x = px, y = py)
                .graphicsLayer { alpha = (1f - drift.value).coerceIn(0f, 1f) * 0.92f }
                .clip(RoundedCornerShape(8.dp))
                .background(if (isWarm) colors.greenSoft else if (colors.isDark) Color(0xFF1F1D24) else Color(0xFFEAE7F0))
                .border(1.dp, if (isWarm) colors.tealInk else colors.bruiseTint, RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                style = katonStyle(KatonFonts.Hand, 11.sp, if (isWarm) colors.tealInk else colors.muted),
                textAlign = TextAlign.Center,
            )
        }
    }
}

// ══════════════════════════════════════════════════════════════════
//  MASCOT CONSOLE SLOT (Single drop-in slot for future 3D model)
// ══════════════════════════════════════════════════════════════════

enum class MascotMood { HAPPY, HURT, CRYING, CRITICAL, SAD_HEAL, SLEEPY_STIR, KO }

/**
 * Supports BOTH:
 * - Deliberate taps (damages when alive; gently refused when sleeping)
 * - Soft continuous stroking drag gestures (gently pets & revives when KO'd!)
 */
@Composable
private fun KatonConsoleMascotSlot(
    colors: KatonColors,
    mood: MascotMood,
    hpRatio: Float,
    damageStage: Int,
    rankLevel: Int,
    shakePx: Float,
    hitBruise: Boolean,
    isBeingPetted: Boolean,
    onTap: () -> Unit,
    onGentleStroke: (Offset) -> Unit,
    onStrokeEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val baseOrange = Color(0xFFFF5A1A)
    val damagedShell = lerp(colors.bruiseTint, baseOrange, hpRatio.coerceIn(0f, 1f))
    val shellColor = when {
        mood == MascotMood.KO -> if (colors.isDark) Color(0xFF2B2833) else Color(0xFF7B7884)
        hitBruise -> lerp(damagedShell, Color(0xFF5C5866), 0.58f)
        isBeingPetted -> lerp(damagedShell, Color(0xFFFF9E7D), 0.35f)
        else -> damagedShell
    }
    val sideColor = lerp(Color(0xFF4F5566), Color(0xFF2F7BFF), hpRatio.coerceIn(0.12f, 1f))

    val flinchScale by animateFloatAsState(
        targetValue = when {
            hitBruise -> 0.94f
            isBeingPetted -> 1.03f
            mood == MascotMood.KO -> 0.96f
            else -> 1f
        },
        animationSpec = tween(95, easing = FastOutSlowInEasing),
        label = "flinchScale",
    )

    val infinite = rememberInfiniteTransition(label = "mascotAmbient")
    val tearProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
        label = "tearDrop",
    )
    val flickerAlpha by infinite.animateFloat(
        initialValue = 0.62f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "screenFlicker",
    )

    Box(
        modifier = modifier
            .offset { IntOffset(shakePx.roundToInt(), 0) }
            .graphicsLayer { scaleX = flinchScale; scaleY = flinchScale }
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onTap() })
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = { onStrokeEnd() },
                    onDragCancel = { onStrokeEnd() },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        onGentleStroke(dragAmount)
                    },
                )
            }
            .semantics {
                contentDescription = when (mood) {
                    MascotMood.HAPPY -> "KATON mascot protecting your apps"
                    MascotMood.HURT, MascotMood.CRYING, MascotMood.CRITICAL -> "KATON mascot is hurt"
                    MascotMood.SAD_HEAL -> "KATON mascot is sad and healing"
                    MascotMood.SLEEPY_STIR -> "KATON mascot is waking up from gentle petting"
                    MascotMood.KO -> "KATON mascot is sleeping until 1 AM. Gently stroke to revive."
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val ink = Color(0xFF14131A)
            val outline = 2.4.dp.toPx()
            val cr = CornerRadius(18.dp.toPx(), 18.dp.toPx())

            if (!colors.isDark) {
                drawOval(ink.copy(alpha = 0.14f), Offset(w * 0.18f, h * 0.90f), Size(w * 0.64f, h * 0.08f))
            }

            drawRoundRect(sideColor, Offset(w * 0.14f, h * 0.08f), Size(w * 0.68f, h * 0.80f), cr)
            drawRoundRect(ink, Offset(w * 0.14f, h * 0.08f), Size(w * 0.68f, h * 0.80f), cr, style = Stroke(outline))

            val bodyLeft = w * 0.20f
            val bodyTop = h * 0.06f
            val bodyW = w * 0.66f
            val bodyH = h * 0.80f
            drawRoundRect(shellColor, Offset(bodyLeft, bodyTop), Size(bodyW, bodyH), cr)
            drawRoundRect(ink, Offset(bodyLeft, bodyTop), Size(bodyW, bodyH), cr, style = Stroke(outline))

            val scrLeft = bodyLeft + bodyW * 0.11f
            val scrTop = bodyTop + bodyH * 0.10f
            val scrW = bodyW * 0.78f
            val scrH = bodyH * 0.46f
            val scrCr = CornerRadius(10.dp.toPx(), 10.dp.toPx())
            drawRoundRect(if (mood == MascotMood.KO) Color(0xFF0A0A0E) else Color(0xFF121117), Offset(scrLeft, scrTop), Size(scrW, scrH), scrCr)
            drawRoundRect(ink, Offset(scrLeft, scrTop), Size(scrW, scrH), scrCr, style = Stroke(1.8.dp.toPx()))

            val faceAlpha = when (mood) {
                MascotMood.CRITICAL -> flickerAlpha
                MascotMood.KO -> 0.82f
                else -> 1f
            }
            val cx = scrLeft + scrW / 2f
            val cy = scrTop + scrH / 2f
            val eyeDx = scrW * 0.22f
            val eyeY = cy - scrH * 0.09f

            when (mood) {
                MascotMood.HAPPY -> {
                    val es = 8.dp.toPx()
                    drawRect(Color(0xFF1FBF6F), Offset(cx - eyeDx - es / 2, eyeY - es / 2), Size(es, es))
                    drawRect(Color(0xFF1FBF6F), Offset(cx + eyeDx - es / 2, eyeY - es / 2), Size(es, es))
                    drawRect(Color(0xFFFF3D9E), Offset(scrLeft + 6.dp.toPx(), scrTop + 6.dp.toPx()), Size(4.dp.toPx(), 4.dp.toPx()))
                    drawRect(Color(0xFF2EF2D0), Offset(scrLeft + scrW - 10.dp.toPx(), scrTop + 6.dp.toPx()), Size(4.dp.toPx(), 4.dp.toPx()))
                    drawRect(Color(0xFFFFB22E), Offset(cx - 10.dp.toPx(), cy + 7.dp.toPx()), Size(5.dp.toPx(), 4.dp.toPx()))
                    drawRect(Color(0xFFFFB22E), Offset(cx - 4.dp.toPx(), cy + 10.dp.toPx()), Size(8.dp.toPx(), 4.dp.toPx()))
                    drawRect(Color(0xFFFFB22E), Offset(cx + 5.dp.toPx(), cy + 7.dp.toPx()), Size(5.dp.toPx(), 4.dp.toPx()))
                }
                MascotMood.HURT, MascotMood.SAD_HEAL -> {
                    val eyeColor = if (mood == MascotMood.SAD_HEAL) Color(0xFF7CB8FF) else Color(0xFFB8B4C4)
                    drawLine(eyeColor, Offset(cx - eyeDx - 7.dp.toPx(), eyeY - 2.dp.toPx()), Offset(cx - eyeDx + 5.dp.toPx(), eyeY - 7.dp.toPx()), 2.4.dp.toPx(), StrokeCap.Round)
                    drawLine(eyeColor, Offset(cx + eyeDx + 7.dp.toPx(), eyeY - 2.dp.toPx()), Offset(cx + eyeDx - 5.dp.toPx(), eyeY - 7.dp.toPx()), 2.4.dp.toPx(), StrokeCap.Round)
                    val es = 7.dp.toPx()
                    drawRect(eyeColor, Offset(cx - eyeDx - es / 2, eyeY), Size(es, es))
                    drawRect(eyeColor, Offset(cx + eyeDx - es / 2, eyeY), Size(es, es))
                    val frown = Path().apply {
                        moveTo(cx - 10.dp.toPx(), cy + 13.dp.toPx())
                        quadraticBezierTo(cx, cy + 5.dp.toPx(), cx + 10.dp.toPx(), cy + 13.dp.toPx())
                    }
                    drawPath(frown, eyeColor, style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round))
                }
                MascotMood.SLEEPY_STIR -> {
                    val softCol = Color(0xFF9AD2FF)
                    drawLine(softCol, Offset(cx - eyeDx - 6.dp.toPx(), eyeY + 1.dp.toPx()), Offset(cx - eyeDx + 6.dp.toPx(), eyeY + 1.dp.toPx()), 2.6.dp.toPx(), StrokeCap.Round)
                    drawLine(softCol, Offset(cx + eyeDx - 6.dp.toPx(), eyeY + 1.dp.toPx()), Offset(cx + eyeDx + 6.dp.toPx(), eyeY + 1.dp.toPx()), 2.6.dp.toPx(), StrokeCap.Round)
                    drawLine(softCol, Offset(cx - 6.dp.toPx(), cy + 11.dp.toPx()), Offset(cx + 6.dp.toPx(), cy + 11.dp.toPx()), 2.2.dp.toPx(), StrokeCap.Round)
                }
                MascotMood.CRYING, MascotMood.CRITICAL -> {
                    val eyeColor = if (mood == MascotMood.CRITICAL) Color(0xFFD97C76) else Color(0xFF8FBFFF)
                    drawLine(eyeColor.copy(alpha = faceAlpha), Offset(cx - eyeDx - 6.dp.toPx(), eyeY - 2.dp.toPx()), Offset(cx - eyeDx + 5.dp.toPx(), eyeY + 2.dp.toPx()), 2.8.dp.toPx(), StrokeCap.Round)
                    drawLine(eyeColor.copy(alpha = faceAlpha), Offset(cx + eyeDx + 6.dp.toPx(), eyeY - 2.dp.toPx()), Offset(cx + eyeDx - 5.dp.toPx(), eyeY + 2.dp.toPx()), 2.8.dp.toPx(), StrokeCap.Round)
                    val tearY = eyeY + 4.dp.toPx() + tearProgress * 18.dp.toPx()
                    val tearAlpha = (1f - tearProgress * 0.7f) * faceAlpha
                    drawCircle(colors.tearColor.copy(alpha = tearAlpha), 2.8.dp.toPx(), Offset(cx + eyeDx - 2.dp.toPx(), tearY))
                    drawCircle(colors.tearColor.copy(alpha = tearAlpha * 0.7f), 2.2.dp.toPx(), Offset(cx - eyeDx + 2.dp.toPx(), eyeY + 6.dp.toPx() + ((tearProgress + 0.5f) % 1f) * 14.dp.toPx()))
                    val frown = Path().apply {
                        moveTo(cx - 11.dp.toPx(), cy + 14.dp.toPx())
                        quadraticBezierTo(cx, cy + 4.dp.toPx(), cx + 11.dp.toPx(), cy + 14.dp.toPx())
                    }
                    drawPath(frown, eyeColor.copy(alpha = faceAlpha), style = Stroke(2.6.dp.toPx(), cap = StrokeCap.Round))
                }
                MascotMood.KO -> {
                    val r = 5.5.dp.toPx()
                    val xCol = Color(0xFFB35E5A)
                    drawLine(xCol, Offset(cx - eyeDx - r, eyeY - r), Offset(cx - eyeDx + r, eyeY + r), 3.dp.toPx(), StrokeCap.Round)
                    drawLine(xCol, Offset(cx - eyeDx + r, eyeY - r), Offset(cx - eyeDx - r, eyeY + r), 3.dp.toPx(), StrokeCap.Round)
                    drawLine(xCol, Offset(cx + eyeDx - r, eyeY - r), Offset(cx + eyeDx + r, eyeY + r), 3.dp.toPx(), StrokeCap.Round)
                    drawLine(xCol, Offset(cx + eyeDx + r, eyeY - r), Offset(cx + eyeDx - r, eyeY + r), 3.dp.toPx(), StrokeCap.Round)
                    drawLine(Color(0xFF7D7A85), Offset(cx - 8.dp.toPx(), cy + 11.dp.toPx()), Offset(cx + 8.dp.toPx(), cy + 11.dp.toPx()), 2.6.dp.toPx(), StrokeCap.Round)
                }
            }

            if (damageStage >= 2) {
                val crackColor = Color.White.copy(alpha = if (damageStage >= 3) 0.52f else 0.34f)
                val crack1 = Path().apply {
                    moveTo(scrLeft + scrW * 0.18f, scrTop)
                    lineTo(scrLeft + scrW * 0.28f, scrTop + scrH * 0.32f)
                    lineTo(scrLeft + scrW * 0.19f, scrTop + scrH * 0.58f)
                }
                drawPath(crack1, crackColor, style = Stroke(1.3.dp.toPx(), cap = StrokeCap.Round))
            }
            if (damageStage >= 3) {
                val crack2 = Path().apply {
                    moveTo(scrLeft + scrW * 0.84f, scrTop + scrH)
                    lineTo(scrLeft + scrW * 0.72f, scrTop + scrH * 0.62f)
                    lineTo(scrLeft + scrW * 0.80f, scrTop + scrH * 0.36f)
                    moveTo(scrLeft + scrW * 0.72f, scrTop + scrH * 0.62f)
                    lineTo(scrLeft + scrW * 0.58f, scrTop + scrH * 0.74f)
                }
                drawPath(crack2, Color.White.copy(alpha = 0.55f), style = Stroke(1.4.dp.toPx(), cap = StrokeCap.Round))
            }

            val dCx = bodyLeft + bodyW * 0.28f
            val dCy = bodyTop + bodyH * 0.74f
            val dr = 3.2.dp.toPx()
            val dd = 5.5.dp.toPx()
            drawCircle(ink, dr, Offset(dCx - dd, dCy))
            drawCircle(ink, dr, Offset(dCx + dd, dCy))
            drawCircle(ink, dr, Offset(dCx, dCy - dd))
            drawCircle(ink, dr, Offset(dCx, dCy + dd))

            val bCx = bodyLeft + bodyW * 0.70f
            val bCy = bodyTop + bodyH * 0.74f
            val bR = bodyW * 0.17f
            drawCircle(if (mood == MascotMood.KO) Color(0xFF96939F) else Color(0xFFF6F5F9), bR, Offset(bCx, bCy))
            drawCircle(ink, bR, Offset(bCx, bCy), style = Stroke(2.2.dp.toPx()))
            when (mood) {
                MascotMood.KO -> drawLine(ink, Offset(bCx - 5.dp.toPx(), bCy), Offset(bCx + 5.dp.toPx(), bCy), 2.4.dp.toPx(), StrokeCap.Round)
                MascotMood.HAPPY -> {
                    val check = Path().apply {
                        moveTo(bCx - 6.dp.toPx(), bCy)
                        lineTo(bCx - 1.5.dp.toPx(), bCy + 4.5.dp.toPx())
                        lineTo(bCx + 6.dp.toPx(), bCy - 4.dp.toPx())
                    }
                    drawPath(check, ink, style = Stroke(2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                else -> drawCircle(ink.copy(alpha = 0.55f), 2.8.dp.toPx(), Offset(bCx, bCy))
            }

            val tagColor = if (mood == MascotMood.KO) Color(0xFF5D606B) else lerp(Color(0xFF5D606B), Color(0xFF2EF2D0), hpRatio.coerceIn(0.15f, 1f))
            val tagCr = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            drawRoundRect(tagColor, Offset(bodyLeft + bodyW * 0.42f, bodyTop + bodyH - 2.dp.toPx()), Size(18.dp.toPx(), 11.dp.toPx()), tagCr)
            drawRoundRect(ink, Offset(bodyLeft + bodyW * 0.42f, bodyTop + bodyH - 2.dp.toPx()), Size(18.dp.toPx(), 11.dp.toPx()), tagCr, style = Stroke(1.8.dp.toPx()))
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = 2.dp, y = 18.dp)
                .rotate(-10f)
                .verdiqtBox(
                    colors = colors,
                    background = if (mood == MascotMood.KO) Color(0xFF8C8996) else colors.amber,
                    borderColor = Color(0xFF14131A),
                    cornerRadius = 6.dp,
                    borderWidth = 1.5.dp,
                    shadowOffset = if (colors.isDark) 0.dp else 2.dp,
                )
                .padding(horizontal = 7.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "LVL $rankLevel",
                style = katonStyle(KatonFonts.Display, 10.sp, Color(0xFF14131A)),
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun KatonRankBar(
    colors: KatonColors,
    currentRank: Int,
    nextRank: Int,
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val animProgress by animateFloatAsState(progress.coerceIn(0f, 1f), tween(550, easing = FastOutSlowInEasing), label = "rankProgress")
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier.size(28.dp).clip(CircleShape).background(colors.green).border(1.5.dp, Color(0xFF14131A), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("$currentRank", style = katonStyle(KatonFonts.Display, 13.sp, colors.onGreen), textAlign = TextAlign.Center)
        }
        Box(
            modifier = Modifier.weight(1f).height(14.dp).clip(CircleShape).background(colors.trackEmpty).border(1.5.dp, colors.border, CircleShape),
        ) {
            Box(modifier = Modifier.fillMaxHeight().fillMaxWidth(animProgress.coerceAtLeast(0.08f)).clip(CircleShape).background(colors.amber))
        }
        Box(
            modifier = Modifier.size(28.dp).clip(CircleShape).background(colors.orange).border(1.5.dp, Color(0xFF14131A), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("$nextRank", style = katonStyle(KatonFonts.Display, 13.sp, colors.onOrange), textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun UsageDonutCard(
    colors: KatonColors,
    slices: List<UsageStatsHelper.PieSlice>,
    totalMillis: Long,
    usageGranted: Boolean,
    onRequestUsage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val slicePalette = listOf(colors.teal, colors.orange, colors.amber, colors.blue)

    Column(
        modifier = modifier
            .verdiqtBox(colors = colors, background = colors.cardBg)
            .padding(14.dp),
    ) {
        Text(
            text = "TOTAL TIME ON PHONE",
            style = katonStyle(KatonFonts.Ui, 11.sp, colors.ink, FontWeight.Black, letterSpacing = 0.7.sp),
        )
        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Box(modifier = Modifier.size(106.dp), contentAlignment = Alignment.Center) {
                if (slices.isEmpty()) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val sw = 16.dp.toPx()
                        val d = size.minDimension - sw
                        drawArc(colors.trackEmpty, 0f, 360f, false, Offset(sw / 2f, sw / 2f), Size(d, d), style = Stroke(sw, cap = StrokeCap.Butt))
                    }
                    Text("0M", style = katonStyle(KatonFonts.Display, 16.sp, colors.muted), textAlign = TextAlign.Center)
                } else {
                    val total = totalMillis.coerceAtLeast(1L).toFloat()
                    val gapDeg = if (slices.size > 1) 5f else 0f
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val sw = 17.dp.toPx()
                        val d = size.minDimension - sw
                        val topLeft = Offset(sw / 2f, sw / 2f)
                        val arcSize = Size(d, d)
                        var startAngle = -90f
                        slices.forEachIndexed { idx, slice ->
                            val rawSweep = (slice.millis.toFloat() / total) * 360f
                            val sweep = (rawSweep - gapDeg).coerceAtLeast(2f)
                            drawArc(slicePalette.getOrElse(idx) { colors.purple }, startAngle + gapDeg / 2f, sweep, false, topLeft, arcSize, style = Stroke(sw, cap = StrokeCap.Butt))
                            startAngle += rawSweep
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(formatTotalMillis(totalMillis), style = katonStyle(KatonFonts.Display, 15.sp, colors.ink), textAlign = TextAlign.Center)
                        Spacer(Modifier.height(2.dp))
                        Text("TODAY", style = katonStyle(KatonFonts.Ui, 9.sp, colors.subtle, FontWeight.Bold, letterSpacing = 0.6.sp), textAlign = TextAlign.Center)
                    }
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (slices.isEmpty()) {
                    Text(
                        text = if (usageGranted) "No screen time recorded yet today." else "Enable Usage Access to see real phone time.",
                        style = katonStyle(KatonFonts.Ui, 12.sp, colors.muted, FontWeight.Medium, lineHeight = 16.sp),
                    )
                    if (!usageGranted) {
                        Box(
                            modifier = Modifier
                                .verdiqtBox(colors = colors, background = colors.blue, borderColor = Color(0xFF14131A), cornerRadius = KatonRadius.Control, shadowOffset = if (colors.isDark) 0.dp else 2.dp)
                                .clickable { onRequestUsage() }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("ENABLE ACCESS", style = katonStyle(KatonFonts.Ui, 10.sp, Color.White, FontWeight.Black, letterSpacing = 0.5.sp), textAlign = TextAlign.Center)
                        }
                    }
                } else {
                    slices.forEachIndexed { idx, slice ->
                        val dotCol = slicePalette.getOrElse(idx) { colors.purple }
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(11.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(dotCol)
                                    .border(1.dp, Color(0xFF14131A), RoundedCornerShape(3.dp))
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = slice.label,
                                style = katonStyle(KatonFonts.Ui, 12.sp, colors.ink, FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = formatTotalMillis(slice.millis),
                                style = katonStyle(KatonFonts.Display, 12.sp, colors.ink),
                                textAlign = TextAlign.End,
                            )
                        }
                    }
                }
            }
        }
    }
}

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
    val badgeColors = listOf(colors.pink, colors.blue, colors.purple, colors.orange)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verdiqtBox(colors = colors, background = colors.cardNestedBg)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawLine(colors.borderHairline, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
                }
                .padding(bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "MONITORING APPLICATION (${apps.size})",
                style = katonStyle(KatonFonts.Ui, 11.sp, colors.ink, FontWeight.Black, letterSpacing = 0.6.sp),
            )
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .verdiqtBox(colors = colors, background = colors.orange, borderColor = Color(0xFF14131A), cornerRadius = KatonRadius.Control, shadowOffset = if (colors.isDark) 0.dp else 2.dp)
                    .clickable { onAddApp() }
                    .semantics { contentDescription = "Add app to monitor" },
                contentAlignment = Alignment.Center,
            ) {
                Text("+", style = katonStyle(KatonFonts.Display, 18.sp, colors.onOrange), textAlign = TextAlign.Center)
            }
        }

        if (apps.isEmpty()) {
            Text(
                text = "No apps monitored yet. Tap + to gate one.",
                style = katonStyle(KatonFonts.Ui, 12.sp, colors.muted, FontWeight.Medium),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            )
        } else {
            // Render all apps so scrolling inside the bar always scrolls smoothly through the full list!
            apps.forEachIndexed { idx, row ->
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
        try { drawableToBitmap(packageManager.getApplicationIcon(row.app.packageName)) } catch (_: Exception) { null }
    }
    val ratio = if (row.app.dailyBudgetMinutes > 0) (row.minutesUsedToday.toFloat() / row.app.dailyBudgetMinutes).coerceIn(0f, 1f) else 0f
    val pct = (ratio * 100f).roundToInt()
    val barColor = when { ratio >= 1f -> colors.error; ratio >= 0.7f -> colors.amber; else -> colors.green }
    val pctTextColor = when { ratio >= 1f -> colors.error; ratio >= 0.7f -> colors.amberInk; else -> colors.green }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (showActions) Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.cardBg, RoundedCornerShape(10.dp))
                    .border(1.dp, colors.borderHairline, RoundedCornerShape(10.dp))
                    .padding(10.dp)
                else Modifier
            ),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap.asImageBitmap(),
                    contentDescription = row.app.displayName,
                    modifier = Modifier.size(32.dp).clip(RoundedCornerShape(KatonRadius.Control)).border(1.2.dp, colors.border, RoundedCornerShape(KatonRadius.Control)),
                )
            } else {
                Box(
                    modifier = Modifier.size(32.dp).clip(RoundedCornerShape(KatonRadius.Control)).background(badgeColor).border(1.2.dp, Color(0xFF14131A), RoundedCornerShape(KatonRadius.Control)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(row.app.displayName.take(1).uppercase(), style = katonStyle(KatonFonts.Display, 14.sp, Color.White), textAlign = TextAlign.Center)
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(row.app.displayName, style = katonStyle(KatonFonts.Ui, 13.sp, colors.ink, FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(5.dp))
                Box(modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(colors.trackEmpty).border(0.8.dp, colors.borderHairline, CircleShape)) {
                    if (ratio > 0f) Box(modifier = Modifier.fillMaxHeight().fillMaxWidth(ratio).clip(CircleShape).background(barColor))
                }
            }

            Box(modifier = Modifier.width(44.dp), contentAlignment = Alignment.CenterEnd) {
                Text("$pct%", style = katonStyle(KatonFonts.Display, 13.sp, pctTextColor), textAlign = TextAlign.End, maxLines = 1)
            }
        }

        if (showActions) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${row.minutesUsedToday}m / ${row.app.dailyBudgetMinutes}m", style = katonStyle(KatonFonts.Ui, 11.sp, colors.muted, FontWeight.Medium))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier.height(26.dp).clip(RoundedCornerShape(6.dp)).background(colors.sheetBg, RoundedCornerShape(6.dp)).border(1.dp, colors.border, RoundedCornerShape(6.dp)).clickable { onEditBudget() }.padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("EDIT", style = katonStyle(KatonFonts.Ui, 10.sp, colors.ink, FontWeight.Black), textAlign = TextAlign.Center)
                    }
                    Box(
                        modifier = Modifier.height(26.dp).clip(RoundedCornerShape(6.dp)).background(colors.error, RoundedCornerShape(6.dp)).border(1.dp, Color(0xFF14131A), RoundedCornerShape(6.dp)).clickable { onRemove() }.padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("DEL", style = katonStyle(KatonFonts.Ui, 10.sp, Color.White, FontWeight.Black), textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

private fun formatTotalMillis(millis: Long): String {
    val totalMin = (millis / 60_000L).toInt()
    val h = totalMin / 60
    val m = totalMin % 60
    return if (h > 0) "${h}H ${m}M" else "${m}M"
}

private fun fallbackAppName(pm: PackageManager, pkg: String): String = try {
    val info = pm.getApplicationInfo(pkg, 0)
    pm.getApplicationLabel(info).toString()
} catch (_: Exception) {
    val parts = pkg.split('.')
    when {
        parts.size >= 2 && parts.last() == "android" -> parts[parts.size - 2]
        else -> parts.lastOrNull()?.takeIf { it.isNotBlank() } ?: pkg
    }
}
