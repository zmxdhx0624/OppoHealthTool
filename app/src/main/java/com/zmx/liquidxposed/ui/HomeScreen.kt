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
    theme: GlassTheme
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
        WorkingCard(theme)

        Spacer(Modifier.height(14.dp))
        GlassCard(theme) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                BasicText("模块信息", style = TextStyle(color = theme.subColor, fontSize = 12.sp, fontWeight = FontWeight.Medium))
                InfoRow("框架 API", "102", theme.contentColor, theme.subColor)
                InfoRow("模块版本", "1.0.0", theme.contentColor, theme.subColor)
                InfoRow("作用域", "com.heytap.health（OPPO 健康）", theme.contentColor, theme.subColor)
                InfoRow("热重载", "支持", theme.contentColor, theme.subColor)
            }
        }

        Spacer(Modifier.height(14.dp))
        GlassCard(theme) {
            Column {
                BasicText("使用说明", style = TextStyle(color = theme.subColor, fontSize = 12.sp, fontWeight = FontWeight.Medium))
                Spacer(Modifier.height(8.dp))
                BasicText(
                    "无需应用内总开关：在 LSPosed 管理器中启用本模块并勾选作用域「OPPO 健康」后模块即自动工作",
                    style = TextStyle(color = theme.contentColor, fontSize = 13.sp, lineHeight = 19.sp)
                )
            }
        }

        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun WorkingCard(theme: GlassTheme) {
    val shape = RoundedCornerShape(26.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .height(200.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF1B3823), Color(0xFF2B5E37))
                )
            )
            .padding(20.dp)
    ) {
        Box(
            Modifier
                .align(Alignment.TopStart)
                .clip(RoundedCornerShape(50))
                .background(Color(0xFF3BD672))
                .padding(horizontal = 10.dp, vertical = 3.dp)
        ) {
            BasicText("LSPosed", style = TextStyle(color = Color(0xFF0B2A14), fontSize = 11.sp, fontWeight = FontWeight.SemiBold))
        }

        Column(Modifier.align(Alignment.BottomStart)) {
            BasicText("工作中", style = TextStyle(color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Bold))
            Spacer(Modifier.height(4.dp))
            BasicText("版本：1.0.0 · API 102", style = TextStyle(color = Color(0xB3FFFFFF), fontSize = 13.sp))
        }

        CheckRing(Modifier.align(Alignment.CenterEnd).size(128.dp))
    }
}

@Composable
private fun CheckRing(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val strokeWidth = 9.dp.toPx()
        val green = Color(0xFF3BD672)
        val radius = (size.minDimension - strokeWidth) / 2f
        drawCircle(
            color = green,
            radius = radius,
            center = Offset(size.width / 2f, size.height / 2f),
            style = Stroke(width = strokeWidth)
        )
        val path = Path().apply {
            moveTo(size.width * 0.30f, size.height * 0.52f)
            lineTo(size.width * 0.44f, size.height * 0.67f)
            lineTo(size.width * 0.72f, size.height * 0.36f)
        }
        drawPath(
            path = path,
            color = green,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
