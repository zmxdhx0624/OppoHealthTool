package com.zmx.liquidxposed.ui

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop

@Composable
fun HomeScreen(
    backdrop: Backdrop,
    theme: GlassTheme,
    activated: Boolean
) {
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
        GlassCard(theme) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                BasicText("模块信息", style = TextStyle(color = theme.subColor, fontSize = 12.sp, fontWeight = FontWeight.Medium))
                InfoRow("框架 API", "102", theme.contentColor, theme.subColor)
                InfoRow("模块版本", "1.0.10", theme.contentColor, theme.subColor)
                InfoRow("作用域", "OPPO 健康 / ColorOS 时钟", theme.contentColor, theme.subColor)
                InfoRow("热重载", "支持", theme.contentColor, theme.subColor)
            }
        }

        Spacer(Modifier.height(28.dp))
    }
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
    Box(
        Modifier
            .fillMaxWidth()
            .height(200.dp)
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
                if (activated) "版本：1.0.10 · API 102"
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
