package com.zmx.liquidxposed.ui

import android.content.Context
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object AccentPalette {
    val FALLBACK = Color(0xFF4E7BD9)

    fun monet(context: Context, isLight: Boolean): Color {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return FALLBACK
        val accentRes = if (isLight) {
            android.R.color.system_accent1_600
        } else {
            android.R.color.system_accent1_300
        }
        return try {
            Color(context.getColor(accentRes))
        } catch (_: Throwable) {
            FALLBACK
        }
    }
}

data class GlassTheme(
    val isLight: Boolean,
    val contentColor: Color,
    val subColor: Color,
    val accent: Color,
    val surfaceColor: Color,
    val cornerRadius: Dp = 26.dp,
    val lightProgress: Float = if (isLight) 1f else 0f
)
