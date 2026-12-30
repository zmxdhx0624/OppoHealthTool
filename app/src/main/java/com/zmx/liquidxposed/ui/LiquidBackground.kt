package com.zmx.liquidxposed.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/**
 * 纯色背景，作为底栏与玻璃卡片的 backdrop 折射源。
 * 浅色为纯白，深色在“纯黑背景”开启时为 OLED 纯黑。
 */
@Composable
fun LiquidBackground(modifier: Modifier = Modifier, color: Color) {
    Canvas(modifier) {
        drawRect(color)
    }
}
