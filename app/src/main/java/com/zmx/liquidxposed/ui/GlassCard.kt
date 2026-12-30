package com.zmx.liquidxposed.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 通用卡片：无描边，仅靠表面色与柔和投影分层。
 * 浅色模式：纯白卡面 + 双层黑色投影（大范围柔和 + 贴边收紧），在白底上形成悬浮感。
 * 深色模式：灰色卡面（#1C1C1E）对比 OLED 纯黑，叠加低透明度白色微光投影。
 */
@Composable
fun GlassCard(
    theme: GlassTheme,
    modifier: Modifier = Modifier,
    contentPadding: Dp = 18.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(theme.cornerRadius)
    val base = modifier
        .dropShadow(shape) {
            if (theme.isLight) {
                radius = 26.dp.toPx()
                spread = 0.dp.toPx()
                offset = Offset(0f, 9.dp.toPx())
                color = Color.Black
                alpha = 0.10f
            } else {
                radius = 26.dp.toPx()
                spread = 0.dp.toPx()
                offset = Offset(0f, 1.dp.toPx())
                color = Color.White
                alpha = 0.07f
            }
        }
        .then(
            if (theme.isLight) {
                Modifier.dropShadow(shape) {
                    radius = 6.dp.toPx()
                    spread = 0.dp.toPx()
                    offset = Offset(0f, 2.dp.toPx())
                    color = Color.Black
                    alpha = 0.05f
                }
            } else {
                Modifier
            }
        )
    Box(
        base
            .background(theme.surfaceColor, shape)
            .padding(contentPadding),
        content = content
    )
}