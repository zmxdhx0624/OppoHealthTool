package com.zmx.liquidxposed.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop

@Composable
fun HomeScreen(
    backdrop: Backdrop,
    theme: GlassTheme,
    activated: Boolean,
    sleepKnown: Boolean,
    sleeping: Boolean,
    wristCurrent: Int,
    wristBase: Int,
    wristDate: Int
) {
    val wristDiff = if (wristCurrent > 0 && wristBase > 0) wristCurrent - wristBase else null
    val wristDetail = when {
        wristCurrent <= 0 -> "暂无数据"
        wristBase > 0 -> String.format(java.util.Locale.CHINA, "基线 %.2f℃", wristBase / 100f)
        else -> "暂无基线"
    }
    val wristDiffText = when {
        wristDiff == null -> ""
        wristDiff > 0 -> String.format(java.util.Locale.CHINA, "较基线上升 %.2f℃", wristDiff / 100f)
        wristDiff < 0 -> String.format(java.util.Locale.CHINA, "较基线下降 %.2f℃", -wristDiff / 100f)
        else -> "与基线持平"
    }
    val wristDetailColor = when {
        wristDiff == null || wristDiff == 0 -> theme.subColor
        wristDiff > 0 -> Color(0xFFFF9F0A)
        else -> Color(0xFF0A84FF)
    }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 120.dp)
    ) {
        Spacer(Modifier.height(28.dp))
        BasicText("OppoHealthTool", style = TextStyle(color = theme.contentColor, fontSize = 30.sp, fontWeight = FontWeight.Bold))
        Spacer(Modifier.height(4.dp))
        BasicText("LSPosed API 102", style = TextStyle(color = theme.subColor, fontSize = 14.sp))

        Spacer(Modifier.height(22.dp))
        WorkingCard(theme, activated)

        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Tilt3DContainer(
                modifier = Modifier.weight(1f).height(132.dp),
                shape = RoundedCornerShape(theme.cornerRadius),
                isLight = theme.isLight
            ) {
                StatusCard(
                    theme = theme,
                    modifier = Modifier.fillMaxSize(),
                    title = "睡眠状态",
                    value = when {
                        !sleepKnown -> "未知"
                        sleeping -> "睡眠中"
                        else -> "清醒"
                    },
                    detail = when {
                        !sleepKnown -> "等待同步"
                        sleeping -> "正在监测睡眠"
                        else -> "当前未入睡"
                    },
                    accent = if (sleeping) theme.accent else theme.subColor
                )
            }
            Tilt3DContainer(
                modifier = Modifier.weight(1f).height(132.dp),
                shape = RoundedCornerShape(theme.cornerRadius),
                isLight = theme.isLight
            ) {
                StatusCard(
                    theme = theme,
                    modifier = Modifier.fillMaxSize(),
                    title = "手腕温度",
                    value = if (wristCurrent > 0) String.format(java.util.Locale.CHINA, "%.2f℃", wristCurrent / 100f)
                    else "--℃",
                    detail = wristDetail,
                    detailColor = theme.subColor,
                    footnote = wristDiffText,
                    footnoteColor = wristDetailColor,
                    caption = if (wristCurrent > 0) formatWristDate(wristDate) else "",
                    accent = theme.accent
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        GlassCard(theme) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                BasicText("模块信息", style = TextStyle(color = theme.subColor, fontSize = 12.sp, fontWeight = FontWeight.Medium))
                InfoRow("框架 API", "102", theme.contentColor, theme.subColor)
                InfoRow("模块版本", "1.1.2", theme.contentColor, theme.subColor)
                InfoRow("作用域", "OPPO 健康 / ColorOS 时钟", theme.contentColor, theme.subColor)
                InfoRow("热重载", "支持", theme.contentColor, theme.subColor)
            }
        }

        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun Tilt3DContainer(
    modifier: Modifier,
    shape: Shape,
    isLight: Boolean,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit
) {
    var tiltX by remember { mutableFloatStateOf(0f) }
    var tiltY by remember { mutableFloatStateOf(0f) }
    var pressed by remember { mutableStateOf(false) }
    val animatedTiltX by animateFloatAsState(
        targetValue = tiltX,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 520f),
        label = "tiltX"
    )
    val animatedTiltY by animateFloatAsState(
        targetValue = tiltY,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 520f),
        label = "tiltY"
    )
    val pressAmount by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = tween(180),
        label = "sheen"
    )
    val cardScale by animateFloatAsState(
        targetValue = if (pressed) 1.035f else 1f,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 560f),
        label = "tiltScale"
    )
    val cardElevation by animateFloatAsState(
        targetValue = if (pressed) 22f else 0f,
        animationSpec = tween(180),
        label = "tiltElevation"
    )
    Box(
        modifier
            .graphicsLayer {
                rotationX = animatedTiltX
                rotationY = animatedTiltY
                scaleX = cardScale
                scaleY = cardScale
                cameraDistance = 8.5f * density
                transformOrigin = TransformOrigin.Center
                this.shape = shape
                shadowElevation = cardElevation * density
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val position = event.changes.firstOrNull()?.position
                        when (event.type) {
                            PointerEventType.Press -> {
                                pressed = true
                                if (position != null && size.width > 0 && size.height > 0) {
                                    val nx = ((position.x / size.width) * 2f - 1f).coerceIn(-1f, 1f)
                                    val ny = ((position.y / size.height) * 2f - 1f).coerceIn(-1f, 1f)
                                    tiltY = nx * 15f
                                    tiltX = -ny * 15f
                                }
                            }
                            PointerEventType.Move -> {
                                if (pressed && position != null && size.width > 0 && size.height > 0) {
                                    val nx = ((position.x / size.width) * 2f - 1f).coerceIn(-1f, 1f)
                                    val ny = ((position.y / size.height) * 2f - 1f).coerceIn(-1f, 1f)
                                    tiltY = nx * 15f
                                    tiltX = -ny * 15f
                                }
                            }
                            PointerEventType.Release -> {
                                pressed = false
                                tiltX = 0f
                                tiltY = 0f
                            }
                            else -> {
                                if (event.type != PointerEventType.Press && event.changes.none { it.pressed }) {
                                    pressed = false
                                    tiltX = 0f
                                    tiltY = 0f
                                }
                            }
                        }
                    }
                }
            }
    ) {
        content()
        Canvas(
            Modifier
                .matchParentSize()
                .clip(shape)
        ) {
            if (pressAmount <= 0.001f) return@Canvas
            val nx = (animatedTiltY / 15f).coerceIn(-1f, 1f)
            val ny = (animatedTiltX / 15f).coerceIn(-1f, 1f)
            val cx = size.width * (0.5f + nx * 0.40f)
            val cy = size.height * (0.5f - ny * 0.40f)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (if (isLight) 0.72f else 0.36f) * pressAmount),
                        Color.White.copy(alpha = (if (isLight) 0.22f else 0.10f) * pressAmount),
                        Color.White.copy(alpha = 0f)
                    ),
                    center = Offset(cx, cy),
                    radius = size.maxDimension * 0.86f
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (if (isLight) 0.55f else 0.26f) * pressAmount),
                        Color.White.copy(alpha = 0f)
                    ),
                    center = Offset(cx, cy),
                    radius = size.maxDimension * 0.34f
                )
            )
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.Black.copy(alpha = (if (isLight) 0.16f else 0.46f) * pressAmount)
                    ),
                    start = Offset(cx, cy),
                    end = Offset(size.width * 1.32f, size.height * 1.32f)
                )
            )
            drawRoundRect(
                color = Color.White.copy(alpha = (if (isLight) 0.55f else 0.28f) * pressAmount),
                cornerRadius = CornerRadius(26.dp.toPx()),
                style = Stroke(width = 1.5.dp.toPx())
            )
        }
    }
}

@Composable
private fun StatusCard(
    theme: GlassTheme,
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    detail: String,
    accent: Color,
    detailColor: Color? = null,
    footnote: String = "",
    footnoteColor: Color? = null,
    caption: String = ""
) {
    GlassCard(
        theme = theme,
        modifier = modifier,
        contentPadding = 16.dp
    ) {
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(RoundedCornerShape(50))
                        .background(accent)
                )
                Spacer(Modifier.size(7.dp))
                BasicText(
                    title,
                    style = TextStyle(
                        color = theme.subColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
                if (caption.isNotBlank()) {
                    Spacer(Modifier.weight(1f))
                    BasicText(
                        caption,
                        style = TextStyle(
                            color = theme.subColor.copy(alpha = 0.72f),
                            fontSize = 10.sp
                        ),
                        maxLines = 1
                    )
                }
            }
            Column {
                BasicText(
                    value,
                    style = TextStyle(
                        color = theme.contentColor,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Spacer(Modifier.height(4.dp))
                BasicText(
                    detail,
                    style = TextStyle(
                        color = detailColor ?: theme.subColor,
                        fontSize = 11.sp,
                        fontWeight = if (detailColor != null) FontWeight.SemiBold else FontWeight.Normal
                    ),
                    maxLines = 1
                )
                if (footnote.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    BasicText(
                        footnote,
                        style = TextStyle(
                            color = footnoteColor ?: theme.subColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private fun formatWristDate(date: Int): String {
    if (date in 19000101..29991231) {
        return String.format(java.util.Locale.CHINA, "%d月%d日", (date / 100) % 100, date % 100)
    }
    return ""
}

@Composable
private fun WorkingCard(theme: GlassTheme, activated: Boolean) {
    val shape = RoundedCornerShape(26.dp)
    val accent = theme.accent
    val light = theme.isLight
    val gradientColors = if (activated) {
        if (light) {
            listOf(
                lerpColor(accent, Color.White, 0.84f),
                lerpColor(accent, Color.White, 0.64f)
            )
        } else {
            listOf(
                lerpColor(accent, Color.Black, 0.58f),
                lerpColor(accent, Color.Black, 0.26f)
            )
        }
    } else {
        if (light) {
            listOf(Color(0xFFF3F3F8), Color(0xFFE5E5EE))
        } else {
            listOf(Color(0xFF2C2C2E), Color(0xFF3A3A3C))
        }
    }
    val statusColor = when {
        activated && light -> accent
        activated -> lerpColor(accent, Color.White, 0.38f)
        light -> Color(0xFFFF9F0A)
        else -> Color(0xFFFFB340)
    }
    val titleColor = when {
        activated && light -> lerpColor(accent, Color.Black, 0.55f)
        activated -> Color.White
        light -> Color(0xFF1C1C1E)
        else -> Color.White
    }
    val subtitleColor = titleColor.copy(alpha = 0.68f)
    val badgeTextColor = when {
        activated && light -> Color.White
        activated -> lerpColor(accent, Color.Black, 0.68f)
        else -> Color(0xFF2B1A00)
    }
    Tilt3DContainer(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp),
        shape = shape,
        isLight = light
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(shape)
                .background(Brush.linearGradient(colors = gradientColors))
                .padding(20.dp)
        ) {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .clip(RoundedCornerShape(50))
                    .background(statusColor)
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            ) {
                BasicText(
                    if (activated) "LSPosed" else "未激活",
                    style = TextStyle(color = badgeTextColor, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                )
            }

            Column(Modifier.align(Alignment.BottomStart)) {
                BasicText(
                    if (activated) "工作中" else "未激活",
                    style = TextStyle(color = titleColor, fontSize = 38.sp, fontWeight = FontWeight.Bold)
                )
                Spacer(Modifier.height(4.dp))
                BasicText(
                    if (activated) "版本：1.1.2 · API 102"
                    else "请在 LSPosed 管理器中勾选启用本模块",
                    style = TextStyle(color = subtitleColor, fontSize = 13.sp)
                )
            }

            StatusRing(
                modifier = Modifier.align(Alignment.CenterEnd).size(128.dp),
                activated = activated,
                color = statusColor
            )
        }
    }
}

@Composable
private fun StatusRing(modifier: Modifier = Modifier, activated: Boolean, color: Color) {
    Canvas(modifier) {
        val strokeWidth = 9.dp.toPx()
        val radius = (size.minDimension - strokeWidth) / 2f
        drawCircle(
            color = color,
            radius = radius,
            center = Offset(size.width / 2f, size.height / 2f),
            style = Stroke(width = strokeWidth)
        )
        if (activated) {
            val path = Path().apply {
                moveTo(size.width * 0.30f, size.height * 0.52f)
                lineTo(size.width * 0.44f, size.height * 0.67f)
                lineTo(size.width * 0.72f, size.height * 0.36f)
            }
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        } else {
            // 感叹号
            drawLine(
                color = color,
                start = Offset(size.width * 0.50f, size.height * 0.28f),
                end = Offset(size.width * 0.50f, size.height * 0.60f),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = color,
                radius = strokeWidth * 0.62f,
                center = Offset(size.width * 0.50f, size.height * 0.74f)
            )
        }
    }
}
