package com.zmx.liquidxposed.ui.liquid

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastFirstOrNull
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

@Composable
fun LiquidBottomTabs(
    selectedTabIndex: () -> Int,
    onTabSelected: (index: Int) -> Unit,
    backdrop: Backdrop,
    tabsCount: Int,
    modifier: Modifier = Modifier,
    isLightTheme: Boolean = !isSystemInDarkTheme(),
    content: @Composable RowScope.() -> Unit
) {
    val containerColor =
        if (isLightTheme) Color.Black.copy(0.045f)
        else Color.White.copy(0.04f)

    BoxWithConstraints(
        modifier,
        contentAlignment = Alignment.CenterStart
    ) {
        val density = LocalDensity.current
        val tabWidth = with(density) {
            (constraints.maxWidth.toFloat() - 8f.dp.toPx()) / tabsCount
        }

        val offsetAnimation = remember { Animatable(0f) }
        val panelOffset by remember(density) {
            derivedStateOf {
                val fraction = (offsetAnimation.value / constraints.maxWidth).fastCoerceIn(-1f, 1f)
                with(density) {
                    4f.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction))
                }
            }
        }

        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val animationScope = rememberCoroutineScope()
        var currentIndex by remember(selectedTabIndex) {
            mutableIntStateOf(selectedTabIndex())
        }
        val dampedDragAnimation = remember(animationScope) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = selectedTabIndex().toFloat(),
                valueRange = 0f..(tabsCount - 1).toFloat(),
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 78f / 56f,
                onDragStarted = {},
                onDragStopped = {
                    val targetIndex = targetValue.fastRoundToInt().fastCoerceIn(0, tabsCount - 1)
                    currentIndex = targetIndex
                    animateToValue(targetIndex.toFloat())
                    animationScope.launch {
                        offsetAnimation.animateTo(
                            0f,
                            spring(1f, 300f, 0.5f)
                        )
                    }
                },
                onDrag = { _, dragAmount ->
                    updateValue(
                        (targetValue + dragAmount.x / tabWidth * if (isLtr) 1f else -1f)
                            .fastCoerceIn(0f, (tabsCount - 1).toFloat())
                    )
                    animationScope.launch {
                        offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x)
                    }
                }
            )
        }
        LaunchedEffect(selectedTabIndex) {
            snapshotFlow { selectedTabIndex() }
                .collectLatest { index ->
                    currentIndex = index
                }
        }
        LaunchedEffect(dampedDragAnimation) {
            snapshotFlow { currentIndex }
                .drop(1)
                .collectLatest { index ->
                    dampedDragAnimation.animateToValue(index.toFloat())
                    onTabSelected(index)
                }
        }

        // 整条底栏都可以长按：长按任意位置 → 胶囊先移动到该位置 → 再跟随手指拖动
        Box(
            Modifier
                .fillMaxWidth()
                .height(64.dp)
                .pointerInput(tabWidth, tabsCount, isLtr) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        val pointerId = down.id
                        val start = down.position
                        val barHeight = size.height.toFloat()

                        // 手指 x 坐标 → 胶囊中心对准手指所需的连续索引值（0..tabsCount-1）
                        fun indexAt(x: Float): Float {
                            val localX = if (isLtr) x else size.width - x
                            return ((localX - 4.dp.toPx()) / tabWidth - 0.5f)
                                .fastCoerceIn(0f, (tabsCount - 1).toFloat())
                        }

                        // 按下即开始：胶囊直接移动到手指位置并按下，无需长按等待
                        dampedDragAnimation.startDragAt(indexAt(start.x))

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.fastFirstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed || change.changedToUpIgnoreConsumed()) {
                                change.consume()
                                break
                            }
                            val dragAmount = change.positionChange()
                            change.consume()
                            if (dragAmount != Offset.Zero) {
                                dampedDragAnimation.dragBy(dragAmount)
                            }
                        }
                        dampedDragAnimation.finishDrag()
                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            // 1. 玻璃底座：只画模糊背景，不承载图标，避免图标被模糊
            Box(
                Modifier
                    .graphicsLayer {
                        translationX = panelOffset
                        // 按压放大与胶囊裁剪放在同一层：模糊、底色、高光全部先裁成胶囊再缩放
                        val progress = dampedDragAnimation.pressProgress
                        val scale = lerp(1f, 1f + 16f.dp.toPx() / size.width, progress)
                        scaleX = scale
                        scaleY = scale
                        shape = Capsule()
                        clip = true
                    }
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { Capsule() },
                        effects = {
                            blur(4f.dp.toPx())
                            lens(12f.dp.toPx(), 12f.dp.toPx())
                        },
                        shadow = {
                            if (isLightTheme) {
                                Shadow.Default.copy(
                                    radius = 16f.dp,
                                    offset = DpOffset(0f.dp, 6f.dp),
                                    alpha = 0.16f
                                )
                            } else null
                        },
                        highlight = {
                            Highlight.Default.copy(alpha = 0.55f)
                        },
                        onDrawSurface = {
                            drawRoundRect(
                                color = if (isLightTheme) containerColor else Color(0xFF242424),
                                cornerRadius = CornerRadius(size.height / 2f)
                            )
                        }
                    )
                    .height(64f.dp)
                    .fillMaxWidth()
                    .padding(4f.dp)
            )

            // 2. 选中水滴：只叠加淡色胶囊高光，不再重复采样背景做模糊，避免矩形模糊块
            Box(
                Modifier
                    .padding(horizontal = 4f.dp)
                    .graphicsLayer {
                        translationX =
                            if (isLtr) dampedDragAnimation.value * tabWidth + panelOffset
                            else size.width - (dampedDragAnimation.value + 1f) * tabWidth + panelOffset
                        scaleX = dampedDragAnimation.scaleX
                        scaleY = dampedDragAnimation.scaleY
                        val velocity = dampedDragAnimation.velocity / 10f
                        scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                        scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                        shape = Capsule()
                        clip = true
                    }
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { Capsule() },
                        effects = {
                            blur(3f.dp.toPx())
                            lens(9f.dp.toPx(), 9f.dp.toPx())
                        },
                        shadow = null,
                        highlight = {
                            Highlight.Default.copy(alpha = if (isLightTheme) 0.65f else 0.50f)
                        },
                        onDrawSurface = {
                            val progress = dampedDragAnimation.pressProgress
                            val corner = CornerRadius(size.height / 2f)
                            if (isLightTheme) {
                                // 浅色白底：淡墨色液态玻璃表面 + 柔和深色描边，保证选中水滴清晰可见
                                drawRoundRect(
                                    color = Color(0xFF1C1C1E).copy(0.03f + 0.025f * progress),
                                    cornerRadius = corner
                                )
                                drawRoundRect(
                                    color = Color(0xFF1C1C1E).copy(0.16f + 0.08f * progress),
                                    cornerRadius = corner,
                                    style = Stroke(width = 1f.dp.toPx())
                                )
                            } else {
                                drawRoundRect(
                                    color = Color.White.copy(0.03f + 0.03f * progress),
                                    cornerRadius = corner
                                )
                                drawRoundRect(
                                    color = Color.White.copy(0.22f + 0.12f * progress),
                                    cornerRadius = corner,
                                    style = Stroke(width = 1f.dp.toPx())
                                )
                            }
                        }
                    )
                    .height(56f.dp)
                    .fillMaxWidth(1f / tabsCount)
            )

            // 3. 图标与文字：始终画在最上层，保持清晰
            CompositionLocalProvider(
                LocalLiquidBottomTabScale provides {
                    lerp(1f, 1.2f, dampedDragAnimation.pressProgress)
                }
            ) {
                Row(
                    Modifier
                        .graphicsLayer {
                            translationX = panelOffset
                        }
                        .height(64f.dp)
                        .fillMaxWidth()
                        .padding(4f.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = content
                )
            }
        }
    }
}
