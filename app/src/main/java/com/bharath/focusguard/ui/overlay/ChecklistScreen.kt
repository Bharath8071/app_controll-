package com.bharath.focusguard.ui.overlay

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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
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
) {
    val colors = LocalKatonColors.current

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
            // Header row: eyebrow + step badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "BEFORE YOU OPEN",
                    style = katonStyle(KatonFonts.Ui, 10.sp, colors.muted, FontWeight.Black, letterSpacing = 0.9.sp),
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.amber, RoundedCornerShape(6.dp))
                        .border(1.2.dp, Color(0xFF14131A), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "1 / 2",
                        style = katonStyle(KatonFonts.Display, 10.sp, Color(0xFF14131A)),
                        textAlign = TextAlign.Center,
                    )
                }
            }

            // App title + tilted handwritten reminder
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = appName.uppercase(),
                    style = katonStyle(KatonFonts.Display, 26.sp, colors.ink, letterSpacing = (-0.5).sp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "remember your priorities",
                    style = katonStyle(KatonFonts.Hand, 13.sp, colors.orange),
                    modifier = Modifier.rotate(-2.5f),
                )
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
                        text = "Take a breath before opening $appName.",
                        style = katonStyle(KatonFonts.Ui, 13.sp, colors.ink, FontWeight.Bold),
                    )
                    Text(
                        text = "No Notion tasks synced yet — check your connection or Notion setup in Home.",
                        style = katonStyle(KatonFonts.Ui, 11.sp, colors.muted, FontWeight.Medium, lineHeight = 16.sp),
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    tasks.take(3).forEach { task ->
                        VerdiqtTaskRow(colors = colors, task = task, onToggle = onToggle)
                    }
                }
            }

            Spacer(Modifier.height(2.dp))

            // Primary Continue button (quietly disabled for 10s reflection)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .verdiqtBox(
                        colors = colors,
                        background = if (isButtonEnabled) colors.orange else colors.trackEmpty,
                        borderColor = if (isButtonEnabled) (if (colors.isDark) colors.orange else Color(0xFF14131A)) else colors.borderHairline,
                        cornerRadius = KatonRadius.Control,
                        shadowOffset = if (isButtonEnabled && !colors.isDark) 2.dp else 0.dp,
                    )
                    .clickable(enabled = isButtonEnabled) { onContinue() },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "CONTINUE →",
                    style = katonStyle(
                        family = KatonFonts.Display,
                        size = 13.sp,
                        color = if (isButtonEnabled) colors.onOrange else colors.subtle,
                        letterSpacing = 0.6.sp,
                    ),
                    textAlign = TextAlign.Center,
                )
            }

            // Secondary Go Home button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .verdiqtBox(
                        colors = colors,
                        background = colors.cardBg,
                        borderColor = colors.border,
                        cornerRadius = KatonRadius.Control,
                        shadowOffset = 0.dp,
                    )
                    .clickable { onGoHome() },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "GO HOME",
                    style = katonStyle(KatonFonts.Display, 12.sp, colors.muted, letterSpacing = 0.6.sp),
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
    onToggle: (NotionTask, Boolean) -> Unit,
) {
    val badgeBg = when (task.priorityRank) {
        1 -> colors.errorSoft
        2 -> colors.amberSoft
        else -> colors.blueSoft
    }
    val badgeFg = when (task.priorityRank) {
        1 -> colors.error
        2 -> colors.amberInk
        else -> colors.blue
    }
    val badgeText = when (task.priorityRank) {
        1 -> "HIGH"
        2 -> "MED"
        else -> "LOW"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.cardBg, RoundedCornerShape(10.dp))
            .border(1.2.dp, colors.borderHairline, RoundedCornerShape(10.dp))
            .clickable { onToggle(task, !task.isChecked) }
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                color = if (task.isChecked) colors.subtle else colors.ink,
                weight = FontWeight.Bold,
                lineHeight = 18.sp,
            ).copy(
                textDecoration = if (task.isChecked) TextDecoration.LineThrough else TextDecoration.None,
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(badgeBg, RoundedCornerShape(6.dp))
                .border(1.dp, badgeFg.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                .padding(horizontal = 7.dp, vertical = 3.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = badgeText,
                style = katonStyle(KatonFonts.Display, 9.sp, badgeFg),
                textAlign = TextAlign.Center,
            )
        }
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
