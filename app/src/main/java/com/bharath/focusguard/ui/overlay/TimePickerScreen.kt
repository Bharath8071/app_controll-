package com.bharath.focusguard.ui.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bharath.focusguard.ui.theme.KatonColors
import com.bharath.focusguard.ui.theme.KatonFonts
import com.bharath.focusguard.ui.theme.KatonRadius
import com.bharath.focusguard.ui.theme.LocalKatonColors
import com.bharath.focusguard.ui.theme.katonStyle
import com.bharath.focusguard.ui.theme.verdiqtBackground
import com.bharath.focusguard.ui.theme.verdiqtBox
import kotlinx.coroutines.delay

// ══════════════════════════════════════════════════════════════════
//  TIME PICKER SCREEN — Verdiqt molded bento selector (Step 2/2)
// ══════════════════════════════════════════════════════════════════

@Composable
fun TimePickerScreen(
    appName: String,
    minutesLeft: Int,
    onPicked: (Int) -> Unit,
    onGoHome: () -> Unit = {},
) {
    val colors = LocalKatonColors.current
    val presets = listOf(5, 10, 20)
    val effectiveBudget = minutesLeft.coerceAtLeast(1)
    var selected by remember { mutableIntStateOf(presets.firstOrNull { it <= effectiveBudget } ?: effectiveBudget) }

    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            now = System.currentTimeMillis()
        }
    }
    val previewTime = remember(now, selected) {
        android.text.format.DateFormat.getTimeFormat(context)
            .format(java.util.Date(now + selected * 60_000L))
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
                .verdiqtBox(
                    colors = colors,
                    background = colors.sheetBg,
                    cornerRadius = KatonRadius.Card,
                )
                .padding(18.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "HOW LONG DO YOU NEED?",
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
                        text = "2 / 2",
                        style = katonStyle(KatonFonts.Display, 10.sp, Color(0xFF14131A)),
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = appName.uppercase(),
                    style = katonStyle(KatonFonts.Display, 24.sp, colors.ink, letterSpacing = (-0.5).sp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "pick intentionally",
                    style = katonStyle(KatonFonts.Hand, 13.sp, colors.orange),
                    modifier = Modifier.rotate(-2.5f),
                )
            }

            // Preset chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presets.forEach { preset ->
                    val avail = preset <= effectiveBudget
                    val isSelected = selected == preset
                    PresetChip(
                        colors = colors,
                        label = "${preset}M",
                        selected = isSelected,
                        enabled = avail,
                        modifier = Modifier.weight(1f),
                        onClick = { if (avail) selected = preset },
                    )
                }
            }

            if (presets.any { it > effectiveBudget }) {
                Text(
                    text = "Some presets exceed today's remaining budget (${effectiveBudget}m left).",
                    style = katonStyle(KatonFonts.Ui, 11.sp, colors.muted, FontWeight.Medium),
                )
            }

            // Molded fine-tune stepper
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.cardBg, RoundedCornerShape(12.dp))
                    .border(1.2.dp, colors.border, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StepperButton(
                    colors = colors,
                    label = "−",
                    enabled = selected > 1,
                    onClick = { selected = (selected - 1).coerceAtLeast(1) },
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$selected",
                        style = katonStyle(KatonFonts.Display, 32.sp, colors.ink),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "MINUTES",
                        style = katonStyle(KatonFonts.Ui, 10.sp, colors.muted, FontWeight.Black, letterSpacing = 0.8.sp),
                        textAlign = TextAlign.Center,
                    )
                }
                StepperButton(
                    colors = colors,
                    label = "+",
                    enabled = selected < effectiveBudget,
                    onClick = { selected = (selected + 1).coerceAtMost(effectiveBudget) },
                )
            }

            // Live unlock-until preview banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(KatonRadius.Control))
                    .background(colors.blueSoft, RoundedCornerShape(KatonRadius.Control))
                    .border(1.2.dp, colors.blue, RoundedCornerShape(KatonRadius.Control))
                    .padding(vertical = 10.dp, horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "OPEN UNTIL $previewTime",
                    style = katonStyle(KatonFonts.Display, 13.sp, colors.blue, letterSpacing = 0.5.sp),
                    textAlign = TextAlign.Center,
                )
            }

            // Primary Start button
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
                    .clickable { onPicked(selected.coerceIn(1, effectiveBudget)) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "START SESSION →",
                    style = katonStyle(KatonFonts.Display, 13.sp, colors.onOrange, letterSpacing = 0.6.sp),
                    textAlign = TextAlign.Center,
                )
            }

            // Go Home button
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
private fun PresetChip(
    colors: KatonColors,
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = when {
        selected -> colors.orange
        !enabled -> colors.trackEmpty
        else -> colors.cardBg
    }
    val fg = when {
        selected -> colors.onOrange
        !enabled -> colors.subtle
        else -> colors.ink
    }
    Box(
        modifier = modifier
            .height(42.dp)
            .verdiqtBox(
                colors = colors,
                background = bg,
                borderColor = if (selected && colors.isDark) colors.orange else if (enabled) colors.border else colors.borderHairline,
                cornerRadius = KatonRadius.Control,
                shadowOffset = if (selected && !colors.isDark) 2.dp else 0.dp,
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = katonStyle(KatonFonts.Display, 13.sp, fg),
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
private fun StepperButton(
    colors: KatonColors,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(if (enabled) colors.sheetBg else colors.trackEmpty, CircleShape)
            .border(1.5.dp, if (enabled) colors.border else colors.borderHairline, CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = katonStyle(KatonFonts.Display, 20.sp, if (enabled) colors.ink else colors.subtle),
            textAlign = TextAlign.Center,
        )
    }
}
