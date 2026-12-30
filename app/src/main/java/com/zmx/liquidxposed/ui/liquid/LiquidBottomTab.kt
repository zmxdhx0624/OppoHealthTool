package com.zmx.liquidxposed.ui.liquid

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.kyant.shapes.Capsule

internal val LocalLiquidBottomTabScale =
    staticCompositionLocalOf { { 1f } }

/**
 * 底栏标签：点击 / 长按拖动统一由 LiquidBottomTabs 的整条底栏手势处理，这里只负责布局与按压缩放。
 */
@Composable
fun RowScope.LiquidBottomTab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isSelected: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val scaleProvider = LocalLiquidBottomTabScale.current
    val scale by animateFloatAsState(
        targetValue = if (isSelected) scaleProvider() else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 420f),
        label = "tabScale"
    )
    Column(
        modifier
            .clip(Capsule())
            .fillMaxHeight()
            .weight(1f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        verticalArrangement = Arrangement.spacedBy(2f.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content
    )
}