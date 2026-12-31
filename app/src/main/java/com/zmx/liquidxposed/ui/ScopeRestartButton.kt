package com.zmx.liquidxposed.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import com.zmx.liquidxposed.ScopeRestart
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ScopeRestartButton(
    backdrop: Backdrop,
    theme: GlassTheme,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val rotation = remember { Animatable(0f) }
    var pressed by remember { mutableStateOf(false) }
    var running by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = 620f),
        label = "restartPressScale"
    )
    val light = theme.lightProgress.coerceIn(0f, 1f)
    val surfaceColor = lerp(Color(0xFF242424).copy(0.72f), Color.Black.copy(0.045f), light)
    val iconColor = theme.contentColor
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier
            .size(46.dp)
            .graphicsLayer {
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
                    lens(
                        refractionHeight = 8f.dp.toPx(),
                        refractionAmount = 10f.dp.toPx(),
                        depthEffect = true,
                        chromaticAberration = true
                    )
                },
                shadow = {
                    if (light > 0.01f) {
                        Shadow.Default.copy(
                            radius = 14f.dp,
                            offset = DpOffset(0f.dp, 5f.dp),
                            alpha = 0.16f * light
                        )
                    } else {
                        Shadow.Default.copy(
                            radius = 12f.dp,
                            offset = DpOffset(0f.dp, 4f.dp),
                            alpha = 0.32f
                        )
                    }
                },
                highlight = {
                    Highlight.Default.copy(alpha = 1f)
                },
                onDrawSurface = {
                    val corner = CornerRadius(size.height / 2f)
                    drawRoundRect(color = surfaceColor, cornerRadius = corner)
                    drawRoundRect(
                        color = if (theme.isLight) Color.White.copy(0.55f) else Color.White.copy(0.18f),
                        cornerRadius = corner,
                        style = Stroke(width = 1f.dp.toPx())
                    )
                }
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    try {
                        waitForUpOrCancellation()
                    } finally {
                        pressed = false
                    }
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                if (running) return@clickable
                running = true
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                scope.launch {
                    rotation.snapTo(0f)
                    rotation.animateTo(360f, tween(520, easing = FastOutSlowInEasing))
                    ScopeRestart.restartAll(context)
                    done = true
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    delay(900)
                    done = false
                    running = false
                    rotation.snapTo(0f)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            Modifier
                .size(22.dp)
                .graphicsLayer { rotationZ = if (done) 0f else rotation.value }
        ) {
            val w = size.width
            val h = size.height
            val stroke = Stroke(width = w * 0.095f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            if (done) {
                val path = Path().apply {
                    moveTo(w * 0.18f, h * 0.54f)
                    lineTo(w * 0.42f, h * 0.78f)
                    lineTo(w * 0.84f, h * 0.26f)
                }
                drawPath(path, color = iconColor, style = stroke)
            } else {
                val radius = w * 0.34f
                val center = Offset(w * 0.5f, h * 0.5f)
                drawArc(
                    color = iconColor,
                    startAngle = -48f,
                    sweepAngle = 292f,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f),
                    style = stroke
                )
                val tipX = center.x + radius * 0.74f
                val tipY = center.y - radius * 0.70f
                drawLine(
                    color = iconColor,
                    start = Offset(tipX, tipY),
                    end = Offset(tipX - w * 0.02f, tipY + h * 0.24f),
                    strokeWidth = stroke.width,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = iconColor,
                    start = Offset(tipX, tipY),
                    end = Offset(tipX + w * 0.22f, tipY + h * 0.04f),
                    strokeWidth = stroke.width,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}
