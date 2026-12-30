package com.zmx.liquidxposed.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object AccentPalette {
    /** 自动取色（Monet）生成的默认强调色 */
    val MONET = Color(0xFF4E7BD9)
}

/**
 * 统一的界面主题快照：由 AppRoot 计算，分发给各页面与卡片。
 */
data class GlassTheme(
    val isLight: Boolean,
    val contentColor: Color,
    val subColor: Color,
    val accent: Color,
    val surfaceColor: Color,
    val cornerRadius: Dp = 26.dp,
    val lightProgress: Float = if (isLight) 1f else 0f
)