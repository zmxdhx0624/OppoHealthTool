package com.zmx.liquidxposed.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

enum class TabKind { HOME, FEATURE, SETTINGS }

/**
 * 用 Canvas 手绘的极简线性图标，颜色随主题，可被底栏的 ColorFilter.tint 整体着色。
 */
@Composable
fun TabGlyph(kind: TabKind, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(26.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.085f, cap = StrokeCap.Round)

        fun line(x0: Float, y0: Float, x1: Float, y1: Float) {
            drawLine(color, Offset(w * x0, h * y0), Offset(w * x1, h * y1), stroke.width, stroke.cap)
        }

        when (kind) {
            TabKind.HOME -> {
                // 屋顶
                line(0.16f, 0.44f, 0.5f, 0.12f)
                line(0.5f, 0.12f, 0.84f, 0.44f)
                // 墙体（U 形）
                line(0.28f, 0.38f, 0.28f, 0.84f)
                line(0.28f, 0.84f, 0.72f, 0.84f)
                line(0.72f, 0.84f, 0.72f, 0.38f)
            }

            TabKind.FEATURE -> {
                val g = 0.14f
                val cell = 0.31f
                val r = w * 0.08f
                for (row in 0..1) {
                    for (col in 0..1) {
                        val x = w * (0.12f + col * (cell + g))
                        val y = h * (0.12f + row * (cell + g))
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(x, y),
                            size = Size(w * cell, h * cell),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(r),
                            style = stroke
                        )
                    }
                }
            }

            TabKind.SETTINGS -> {
                // 三根滑杆
                fun slider(y: Float, knobX: Float) {
                    line(0.10f, y, 0.90f, y)
                    drawCircle(color, radius = w * 0.115f, center = Offset(w * knobX, h * y))
                }
                slider(0.28f, 0.68f)
                slider(0.50f, 0.38f)
                slider(0.72f, 0.60f)
            }
        }
    }
}
