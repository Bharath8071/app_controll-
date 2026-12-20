package com.bharath.focusguard.ui.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ══════════════════════════════════════════════════════════════════
//  VERDIQT MOLDED COMPONENTS (replaces legacy sketch components)
// ══════════════════════════════════════════════════════════════════

/** Clean molded rounded border matching Verdiqt Light/Dark styling. */
fun Modifier.sketchBorder(
    color: Color = FgColor.Ink,
    strokeWidth: Dp = 1.5.dp,
    cornerRadius: Dp = KatonRadius.Card,
    alpha: Float = 1f,
): Modifier = drawBehind {
    val sw = strokeWidth.toPx()
    val cr = cornerRadius.toPx().coerceAtLeast(0f)
    drawRoundRect(
        color = color.copy(alpha = alpha),
        topLeft = Offset(sw / 2f, sw / 2f),
        size = Size((size.width - sw).coerceAtLeast(0f), (size.height - sw).coerceAtLeast(0f)),
        cornerRadius = CornerRadius(cr, cr),
        style = Stroke(width = sw),
    )
}

/** Verdiqt studio dotted background reacting live to Light/Dark & mascot damage. */
fun Modifier.dotGridBackground(
    dotColor: Color = Color.Unspecified,
    spacing: Dp = 14.dp,
    radius: Dp = 1.dp,
): Modifier = drawBehind {
    val c = KatonThemeState.colors
    val resolvedDot = if (dotColor != Color.Unspecified) dotColor else c.dotColor
    val sp = spacing.toPx()
    val r = radius.toPx()
    val cols = (size.width / sp).toInt() + 1
    val rows = (size.height / sp).toInt() + 1
    for (row in 0..rows) {
        for (col in 0..cols) {
            drawCircle(resolvedDot, r, Offset(col * sp, row * sp))
        }
    }
}

fun DrawScope.drawHatch(
    color1: Color,
    color2: Color = color1.copy(alpha = 0.75f),
    stripeWidth: Float = 8f,
) {
    drawRect(color1)
    var x = -size.height
    while (x < size.width) {
        drawLine(color2, Offset(x, 0f), Offset(x + size.height, size.height), strokeWidth = stripeWidth * 0.4f)
        x += stripeWidth
    }
}

/** Molded Verdiqt card (zero rotation; crisp border + hard offset shadow in Light mode). */
@Composable
fun SketchCard(
    modifier: Modifier = Modifier,
    bgColor: Color = FgColor.Paper,
    borderColor: Color = FgColor.Line,
    cornerRadius: Dp = KatonRadius.Card,
    rotateDeg: Float = 0f,
    elevation: Dp = 3.dp,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = KatonThemeState.colors
    Box(
        modifier = modifier.verdiqtBox(
            colors = c,
            background = bgColor,
            borderColor = borderColor,
            cornerRadius = cornerRadius,
            shadowOffset = if (c.isDark) 0.dp else elevation,
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content,
        )
    }
}

/** Clean minimal accent strip replacing legacy washi tape. */
@Composable
fun WashiTape(
    modifier: Modifier = Modifier,
    width: Dp = 56.dp,
    height: Dp = 6.dp,
    rotateDeg: Float = 0f,
    color1: Color = FgColor.Lock,
    color2: Color = FgColor.Yellow,
) {
    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .clip(CircleShape)
            .background(color1)
            .border(1.dp, FgColor.Ink, CircleShape),
    )
}

/** Molded tactile Verdiqt button with dead-centered Tektur/Onest label. */
@Composable
fun SketchButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    text: String = "",
    fillColor: Color = FgColor.Lock,
    textColor: Color = KatonThemeState.colors.onOrange,
    hatched: Boolean = false,
    hatchColor1: Color = fillColor,
    hatchColor2: Color = fillColor.copy(alpha = 0.72f),
    cornerRadius: Dp = KatonRadius.Control,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit = {
        Text(
            text = text.uppercase(),
            style = katonStyle(
                family = KatonFonts.Display,
                size = 13.sp,
                color = if (enabled) textColor else FgColor.Slate,
                letterSpacing = 0.5.sp,
            ),
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    },
) {
    val c = KatonThemeState.colors
    val scale by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.98f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy),
        label = "btnScale",
    )
    Box(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .verdiqtBox(
                colors = c,
                background = if (enabled) fillColor else c.trackEmpty,
                borderColor = if (enabled) (if (c.isDark) fillColor else Color(0xFF14131A)) else c.borderHairline,
                cornerRadius = cornerRadius,
                shadowOffset = if (enabled && !c.isDark) 2.dp else 0.dp,
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/** Crisp molded checkbox with animated check path. */
@Composable
fun SketchCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    checkColor: Color = FgColor.Paper,
    boxColor: Color = FgColor.Ink,
) {
    val c = KatonThemeState.colors
    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "checkProgress",
    )
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(6.dp))
            .background(if (checked) c.orange else c.cardBg, RoundedCornerShape(6.dp))
            .border(1.5.dp, if (checked) Color(0xFF14131A) else boxColor, RoundedCornerShape(6.dp))
            .pointerInput(checked) { detectTapGestures { onCheckedChange(!checked) } },
        contentAlignment = Alignment.Center,
    ) {
        if (progress > 0f) {
            Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                val w = this.size.width
                val h = this.size.height
                val p = Path().apply {
                    moveTo(w * 0.1f, h * 0.52f)
                    lineTo(w * 0.4f, h * 0.84f)
                    lineTo(w * 0.92f, h * 0.18f)
                }
                drawPath(
                    p,
                    if (c.isDark) Color(0xFF14131A) else checkColor,
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
        }
    }
}

@Composable
fun RingProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    trackColor: Color = FgColor.Line,
    fillColor: Color = FgColor.Lock,
    strokeWidth: Dp = 10.dp,
    label: @Composable () -> Unit = {},
) {
    val animProg by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "ringProg",
    )
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val sw = strokeWidth.toPx()
            val d = minOf(size.width, size.height) - sw
            val tl = Offset((size.width - d) / 2f, (size.height - d) / 2f)
            val sz = Size(d, d)
            drawArc(trackColor, -90f, 360f, false, tl, sz, style = Stroke(sw, cap = StrokeCap.Butt))
            drawArc(fillColor, -90f, 360f * animProg, false, tl, sz, style = Stroke(sw, cap = StrokeCap.Butt))
        }
        label()
    }
}

@Composable
fun TallyMarks(
    count: Int,
    modifier: Modifier = Modifier,
    inkColor: Color = FgColor.Ink,
    slashColor: Color = FgColor.Red,
    groupSize: Int = 5,
) {
    val groups = count / groupSize
    val rem = count % groupSize
    Canvas(modifier = modifier) {
        val lineH = size.height * 0.75f
        val topY = (size.height - lineH) / 2f
        val botY = topY + lineH
        val spacing = size.width / ((groups + 1).coerceAtLeast(1) * groupSize.toFloat())
        val lineW = size.width * 0.045f
        var x = spacing * 0.6f
        repeat(groups) {
            repeat(4) { i ->
                drawLine(inkColor, Offset(x + i * spacing, topY), Offset(x + i * spacing, botY), strokeWidth = lineW, cap = StrokeCap.Round)
            }
            drawLine(slashColor, Offset(x - spacing * 0.3f, botY + size.height * 0.05f), Offset(x + 4 * spacing, topY - size.height * 0.05f), strokeWidth = lineW * 1.1f, cap = StrokeCap.Round)
            x += 5 * spacing
        }
        repeat(rem) { i ->
            drawLine(inkColor, Offset(x + i * spacing, topY), Offset(x + i * spacing, botY), strokeWidth = lineW, cap = StrokeCap.Round)
        }
    }
}

@Composable
fun MetaLabel(text: String, modifier: Modifier = Modifier, color: Color = FgColor.Slate) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        style = katonStyle(KatonFonts.Ui, 10.sp, color, FontWeight.Black, letterSpacing = 0.8.sp),
    )
}

@Composable
fun TideLine(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = FgColor.Green,
    trackColor: Color = KatonThemeState.colors.trackEmpty,
    height: Dp = 7.dp,
) {
    val animProg by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(500, easing = FastOutSlowInEasing),
        label = "tide",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(trackColor)
            .border(0.8.dp, KatonThemeState.colors.borderHairline, CircleShape),
    ) {
        if (animProg > 0f) {
            Box(
                modifier = Modifier
                    .height(height)
                    .fillMaxWidth(animProg)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

@Composable
fun PillTag(
    text: String,
    bgColor: Color = FgColor.Yellow,
    textColor: Color = Color(0xFF14131A),
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor, RoundedCornerShape(6.dp))
            .border(1.dp, Color(0xFF14131A), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = katonStyle(KatonFonts.Display, 10.sp, textColor),
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}
