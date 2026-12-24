package com.bharath.focusguard.ui.overlay

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bharath.focusguard.data.local.entities.NotionTask
import com.bharath.focusguard.ui.theme.FgColor
import com.bharath.focusguard.ui.theme.KatonColors
import com.bharath.focusguard.ui.theme.KatonFonts
import com.bharath.focusguard.ui.theme.KatonRadius
import com.bharath.focusguard.ui.theme.LocalKatonColors
import com.bharath.focusguard.ui.theme.SketchCheckbox
import com.bharath.focusguard.ui.theme.dotGridBackground
import com.bharath.focusguard.ui.theme.katonStyle
import com.bharath.focusguard.ui.theme.verdiqtBackground
import com.bharath.focusguard.ui.theme.verdiqtBox
import kotlinx.coroutines.delay

// ══════════════════════════════════════════════════════════════════
//  CHECKLIST SCREEN — Verdiqt molded bento Notion task gate (Step 1/2)
// ══════════════════════════════════════════════════════════════════

@Composable
fun ChecklistScreen(
    appName: String,
    tasks: List<NotionTask>,
    onToggle: (NotionTask, Boolean) -> Unit,
    onContinue: () -> Unit,
    onGoHome: () -> Unit = {},
    minutesUsedToday: Int = 0,
    dailyBudgetMinutes: Int = 0,
) {
    val colors = LocalKatonColors.current
    val minutesLeft = (dailyBudgetMinutes - minutesUsedToday).coerceAtLeast(0)
    val usedFormatted = remember(minutesUsedToday) { formatDurationUpper(minutesUsedToday) }
    val budgetFormatted = remember(dailyBudgetMinutes) { formatDurationLower(dailyBudgetMinutes) }
    val leftFormatted = remember(minutesLeft) { formatDurationLower(minutesLeft) }

    // Silent 10-second reflection pause (unlocks quietly without countdown digits)
    var isButtonEnabled by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(10_000L)
        isButtonEnabled = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .verdiqtBackground(colors)
            .systemBarsPadding()
            .pointerInput(Unit) { detectTapGestures { } }
            .padding(horizontal = 18.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .verdiqtBox(
                    colors = colors,
                    background = colors.sheetBg,
                    cornerRadius = KatonRadius.Card,
                )
                .padding(18.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header eyebrow (no app name, no 1/2 badge)
            Text(
                text = "BEFORE YOU OPEN",
                style = katonStyle(KatonFonts.Ui, 10.sp, colors.muted, FontWeight.Black, letterSpacing = 0.9.sp),
            )

            // Option A Hero Usage Time (no progress bar, no "remember your priorities")
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = usedFormatted,
                        style = katonStyle(KatonFonts.Display, 32.sp, colors.ink, letterSpacing = (-0.5).sp),
                        maxLines = 1,
                    )
                    Text(
                        text = "USED TODAY",
                        style = katonStyle(KatonFonts.Display, 14.sp, colors.orange, letterSpacing = 0.4.sp),
                        modifier = Modifier.padding(bottom = 4.dp),
                        maxLines = 1,
                    )
                }
                if (dailyBudgetMinutes > 0) {
                    Text(
                        text = "of $budgetFormatted daily budget · $leftFormatted left",
                        style = katonStyle(KatonFonts.Ui, 12.sp, colors.muted, FontWeight.Medium),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Section divider + label
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.borderHairline)
            )

            Text(
                text = "YOUR TOP TASKS",
                style = katonStyle(KatonFonts.Ui, 11.sp, colors.ink, FontWeight.Black, letterSpacing = 0.7.sp),
            )

            // Task list or clean reflection fallback
            if (tasks.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verdiqtBox(
                            colors = colors,
                            background = colors.cardBg,
                            borderColor = colors.borderHairline,
                            cornerRadius = 10.dp,
                            shadowOffset = 0.dp,
                        )
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Take a breath before continuing.",
                        style = katonStyle(KatonFonts.Ui, 13.sp, colors.ink, FontWeight.Bold),
                    )
                    Text(
                        text = "No Notion tasks synced yet — check your connection or Notion setup in Home.",
                        style = katonStyle(KatonFonts.Ui, 11.sp, colors.muted, FontWeight.Medium, lineHeight = 16.sp),
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    tasks.take(3).forEachIndexed { index, task ->
                        key(task.notionPageId) {
                            VerdiqtTaskRow(
                                colors = colors,
                                task = task,
                                index = index,
                                onToggle = onToggle,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(2.dp))

            // Swapped buttons:
            // 1. Primary bright orange GO HOME button first
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .verdiqtBox(
                        colors = colors,
                        background = colors.orange,
                        borderColor = if (colors.isDark) colors.orange else Color(0xFF14131A),
                        cornerRadius = KatonRadius.Control,
                        shadowOffset = if (colors.isDark) 0.dp else 2.dp,
                    )
                    .clickable { onGoHome() },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "GO HOME",
                    style = katonStyle(KatonFonts.Display, 13.sp, colors.onOrange, letterSpacing = 0.6.sp),
                    textAlign = TextAlign.Center,
                )
            }

            // 2. Secondary Continue button below (quietly unlocks after 10s reflection)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .verdiqtBox(
                        colors = colors,
                        background = if (isButtonEnabled) colors.cardBg else colors.trackEmpty,
                        borderColor = if (isButtonEnabled) colors.border else colors.borderHairline,
                        cornerRadius = KatonRadius.Control,
                        shadowOffset = 0.dp,
                    )
                    .clickable(enabled = isButtonEnabled) { onContinue() },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "CONTINUE →",
                    style = katonStyle(
                        family = KatonFonts.Display,
                        size = 12.sp,
                        color = if (isButtonEnabled) colors.ink else colors.subtle,
                        letterSpacing = 0.6.sp,
                    ),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun VerdiqtTaskRow(
    colors: KatonColors,
    task: NotionTask,
    index: Int,
    onToggle: (NotionTask, Boolean) -> Unit,
) {
    // 1. Staggered slide-up + fade-in entrance (1 -> 2 -> 3), then calm & still
    val enterProgress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index * 110L)
        enterProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        )
    }

    // 2. Smooth press-bounce + animated strike-through sweep + soft dim/tint on check
    val checkBounce = remember { Animatable(1f) }
    var initialized by remember { mutableStateOf(false) }
    LaunchedEffect(task.isChecked) {
        if (!initialized) {
            initialized = true
        } else {
            checkBounce.snapTo(0.96f)
            checkBounce.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
        }
    }

    val strikeProgress by animateFloatAsState(
        targetValue = if (task.isChecked) 1f else 0f,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "strikeSweep",
    )
    val rowBg by animateColorAsState(
        targetValue = if (task.isChecked) colors.trackEmpty else colors.cardBg,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "taskRowBg",
    )
    val rowBorder by animateColorAsState(
        targetValue = if (task.isChecked) colors.borderHairline else colors.border.copy(alpha = 0.45f),
        animationSpec = tween(durationMillis = 260),
        label = "taskRowBorder",
    )
    val titleColor by animateColorAsState(
        targetValue = if (task.isChecked) colors.subtle else colors.ink,
        animationSpec = tween(durationMillis = 260),
        label = "taskTitleColor",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = enterProgress.value
                translationY = (1f - enterProgress.value) * 26f
                scaleX = checkBounce.value
                scaleY = checkBounce.value
            }
            .clip(RoundedCornerShape(10.dp))
            .background(rowBg, RoundedCornerShape(10.dp))
            .border(1.2.dp, rowBorder, RoundedCornerShape(10.dp))
            .clickable { onToggle(task, !task.isChecked) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SketchCheckbox(
            checked = task.isChecked,
            onCheckedChange = { onToggle(task, it) },
            size = 22.dp,
        )

        Text(
            text = task.title,
            style = katonStyle(
                family = KatonFonts.Ui,
                size = 13.sp,
                color = titleColor,
                weight = FontWeight.Bold,
                lineHeight = 18.sp,
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .drawWithContent {
                    drawContent()
                    if (strikeProgress > 0f) {
                        val y = size.height * 0.52f
                        drawLine(
                            color = colors.subtle,
                            start = Offset(0f, y),
                            end = Offset(size.width * strikeProgress, y),
                            strokeWidth = 1.8.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                },
        )
    }
}

private fun formatDurationUpper(minutes: Int): String {
    val m = minutes.coerceAtLeast(0)
    val h = m / 60
    val rem = m % 60
    return when {
        h > 0 && rem > 0 -> "${h}H ${rem}M"
        h > 0 -> "${h}H"
        else -> "${rem}M"
    }
}

private fun formatDurationLower(minutes: Int): String {
    val m = minutes.coerceAtLeast(0)
    val h = m / 60
    val rem = m % 60
    return when {
        h > 0 && rem > 0 -> "${h}h ${rem}m"
        h > 0 -> "${h}h"
        else -> "${rem}m"
    }
}

// ══════════════════════════════════════════════════════════════════
//  OVERLAY SCAFFOLD — kept for other overlay screens that use it
// ══════════════════════════════════════════════════════════════════

@Composable
fun OverlayScaffold(
    fieldColor: Color = FgColor.BgDot,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(fieldColor)
            .dotGridBackground()
            .windowInsetsPadding(WindowInsets.systemBars)
            .pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
            content = content,
        )
    }
}
