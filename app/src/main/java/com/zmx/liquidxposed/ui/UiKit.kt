package com.zmx.liquidxposed.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color

/**
 * 弹性开关：滑块带弹簧回弹（略微过冲），轨道颜色渐变，按下时滑块轻微收缩再弹回。
 */
@Composable
fun Toggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    accent: Color,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val thumbProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.42f, stiffness = 620f),
        label = "toggleThumb"
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) accent else Color(0xFF787880).copy(alpha = 0.35f),
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 600f),
        label = "toggleTrack"
    )
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    val thumbScale by animateFloatAsState(
        targetValue = if (pressed) 0.84f else 1f,
        animationSpec = spring(dampingRatio = 0.32f, stiffness = 520f),
        label = "toggleThumbScale"
    )

    Box(
        modifier
            .width(52.dp)
            .height(32.dp)
            .clip(CircleShape)
            .background(trackColor)
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            }
            .padding(4.dp)
    ) {
        Box(
            Modifier
                .size(24.dp)
                .graphicsLayer {
                    translationX = thumbProgress * 20f.dp.toPx()
                    scaleX = thumbScale
                    scaleY = thumbScale
                }
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

@Composable
fun ToggleRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    accent: Color,
    contentColor: Color,
    subColor: Color,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            BasicText(title, style = TextStyle(color = contentColor, fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
            if (subtitle != null) {
                Spacer(Modifier.height(3.dp))
                BasicText(subtitle, style = TextStyle(color = subColor, fontSize = 12.sp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Toggle(checked, onCheckedChange, accent, enabled)
    }
}

@Composable
fun InfoRow(
    label: String,
    value: String,
    contentColor: Color,
    subColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicText(label, style = TextStyle(color = subColor, fontSize = 14.sp))
        Spacer(Modifier.weight(1f))
        BasicText(value, style = TextStyle(color = contentColor, fontSize = 14.sp, fontWeight = FontWeight.Medium))
    }
}