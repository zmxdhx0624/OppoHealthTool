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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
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
import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.runtimeShaderEffect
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
    lightProgress: Float = if (isLightTheme) 1f else 0f,
    content: @Composable RowScope.() -> Unit
) {
    val light = lightProgress.coerceIn(0f, 1f)
    val containerColor = lerpColor(Color.White.copy(0.04f), Color.Black.copy(0.045f), light)
    val darkDockColor = Color(0xFF242424).copy(0.72f)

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
        val isDragging = remember { mutableStateOf(false) }
        val latestOnTabSelected by rememberUpdatedState(onTabSelected)
        val dampedDragAnimation = remember(animationScope) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = selectedTabIndex().toFloat(),
                valueRange = 0f..(tabsCount - 1).toFloat(),
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 78f / 56f,
                onDragStarted = {
                    isDragging.value = true
                },
                onDragStopped = {
                    isDragging.value = false
                    val targetIndex = targetValue.fastRoundToInt().fastCoerceIn(0, tabsCount - 1)
                    if (currentIndex != targetIndex) {
                        currentIndex = targetIndex
                    } else {
                        animateToValue(targetIndex.toFloat())
                    }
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
                    // 实时拖动：水滴滑到哪个标签就立即切换页面并触发震动
                    val nearest = targetValue.fastRoundToInt().fastCoerceIn(0, tabsCount - 1)
                    if (nearest != currentIndex) {
                        currentIndex = nearest
                        latestOnTabSelected(nearest)
                    }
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
                    if (!isDragging.value) {
                        dampedDragAnimation.animateToValue(index.toFloat())
                    }
                    latestOnTabSelected(index)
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
                        isDragging.value = true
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
                            strongDispersionLens(
                                refractionHeight = 9f.dp.toPx(),
                                refractionAmount = 11f.dp.toPx(),
                                chromaticAberration = 4f
                            )
                        },
                        shadow = {
                            if (light > 0.01f) {
                                Shadow.Default.copy(
                                    radius = 16f.dp,
                                    offset = DpOffset(0f.dp, 6f.dp),
                                    alpha = 0.16f * light
                                )
                            } else null
                        },
                        highlight = {
                            Highlight.Default.copy(alpha = 1f)
                        },
                        onDrawSurface = {
                            val corner = CornerRadius(size.height / 2f)
                            drawRoundRect(
                                color = lerpColor(darkDockColor, containerColor, light),
                                cornerRadius = corner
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
                            strongDispersionLens(
                                refractionHeight = 7f.dp.toPx(),
                                refractionAmount = 8f.dp.toPx(),
                                chromaticAberration = 4f
                            )
                        },
                        shadow = null,
                        highlight = {
                            Highlight.Default.copy(alpha = 1f)
                        },
                        onDrawSurface = {
                            val progress = dampedDragAnimation.pressProgress
                            val corner = CornerRadius(size.height / 2f)
                            drawRoundRect(
                                color = lerpColor(
                                    Color.Black.copy(0.22f + 0.08f * progress),
                                    Color(0xFF1C1C1E).copy(0.10f + 0.05f * progress),
                                    light
                                ),
                                cornerRadius = corner
                            )
                            drawRoundRect(
                                color = lerpColor(
                                    Color.White.copy(0.55f + 0.15f * progress),
                                    Color(0xFF1C1C1E).copy(0.38f + 0.12f * progress),
                                    light
                                ),
                                cornerRadius = corner,
                                style = Stroke(width = 1f.dp.toPx())
                            )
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



/** 胶囊形液态玻璃折射 + 色散（色散强度可调），色散作用在整个折射区域内而非仅边缘。 */
private fun BackdropEffectScope.strongDispersionLens(
    refractionHeight: Float,
    refractionAmount: Float,
    chromaticAberration: Float
) {
    if (!isRuntimeShaderSupportedCompat()) return
    if (padding > 0f) padding = (padding - refractionHeight).coerceAtLeast(0f)
    val radius = size.minDimension / 2f
    val shader = _StrongDispersionShader
    runtimeShaderEffect(
        key = "StrongDispersionLens",
        shaderString = shader,
        uniformShaderName = "content"
    ) {
        setFloatUniform("size", size.width, size.height)
        setFloatUniform("offset", -padding, -padding)
        setFloatUniform("cornerRadii", floatArrayOf(radius, radius, radius, radius))
        setFloatUniform("refractionHeight", refractionHeight)
        setFloatUniform("refractionAmount", -refractionAmount)
        setFloatUniform("depthEffect", 1f)
        setFloatUniform("chromaticAberration", chromaticAberration)
    }
}

private fun BackdropEffectScope.isRuntimeShaderSupportedCompat(): Boolean {
    return try {
        Class.forName("com.kyant.backdrop.PlatformKt")
            .getMethod("isRuntimeShaderSupported")
            .invoke(null) as Boolean
    } catch (_: Throwable) {
        false
    }
}

private const val _StrongDispersionShader = """
uniform shader content;

uniform float2 size;
uniform float2 offset;
uniform float4 cornerRadii;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float depthEffect;
uniform float chromaticAberration;


float radiusAt(float2 centeredCoord, float4 radii) {
    if (centeredCoord.x >= 0.0) {
        if (centeredCoord.y <= 0.0) return radii.y;
        else return radii.z;
    } else {
        if (centeredCoord.y <= 0.0) return radii.x;
        else return radii.w;
    }
}

float sdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    float outside = length(max(cornerCoord, 0.0)) - radius;
    float inside = min(max(cornerCoord.x, cornerCoord.y), 0.0);
    return outside + inside;
}

float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {
        return sign(coord) * normalize(max(cornerCoord, 0.0));
    } else {
        float gradX = step(cornerCoord.y, cornerCoord.x);
        return sign(coord) * float2(gradX, 1.0 - gradX);
    }
}

float circleMap(float x) {
    return 1.0 - sqrt(1.0 - x * x);
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = (coord + offset) - halfSize;
    float radius = radiusAt(centeredCoord, cornerRadii);
    
    float sd = sdRoundedRect(centeredCoord, halfSize, radius);
    if (-sd >= refractionHeight) {
        return content.eval(coord);
    }
    sd = min(sd, 0.0);
    
    float d = circleMap(1.0 - -sd / refractionHeight) * refractionAmount;
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 grad = normalize(gradSdRoundedRect(centeredCoord, halfSize, gradRadius) + depthEffect * normalize(centeredCoord));
    
    float2 refractedCoord = coord + d * grad;
    float dispersionIntensity = chromaticAberration * ((centeredCoord.x * centeredCoord.y) / (halfSize.x * halfSize.y));
    float2 dispersedCoord = d * grad * dispersionIntensity;
    
    half4 color = half4(0.0);
    
    half4 red = content.eval(refractedCoord + dispersedCoord);
    color.r += red.r / 3.5;
    color.a += red.a / 7.0;
    
    half4 orange = content.eval(refractedCoord + dispersedCoord * (2.0 / 3.0));
    color.r += orange.r / 3.5;
    color.g += orange.g / 7.0;
    color.a += orange.a / 7.0;
    
    half4 yellow = content.eval(refractedCoord + dispersedCoord * (1.0 / 3.0));
    color.r += yellow.r / 3.5;
    color.g += yellow.g / 3.5;
    color.a += yellow.a / 7.0;
    
    half4 green = content.eval(refractedCoord);
    color.g += green.g / 3.5;
    color.a += green.a / 7.0;
    
    half4 cyan = content.eval(refractedCoord - dispersedCoord * (1.0 / 3.0));
    color.g += cyan.g / 3.5;
    color.b += cyan.b / 3.0;
    color.a += cyan.a / 7.0;
    
    half4 blue = content.eval(refractedCoord - dispersedCoord * (2.0 / 3.0));
    color.b += blue.b / 3.0;
    color.a += blue.a / 7.0;
    
    half4 purple = content.eval(refractedCoord - dispersedCoord);
    color.r += purple.r / 7.0;
    color.b += purple.b / 3.0;
    color.a += purple.a / 7.0;
    
    return color;
}
"""
