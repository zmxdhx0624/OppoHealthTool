package com.zmx.liquidxposed.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
fun UpdateAlertDialog(
    theme: GlassTheme,
    title: String,
    message: String,
    hasUpdate: Boolean,
    isError: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val shape = RoundedCornerShape(30.dp)
    val topColor = theme.surfaceColor.copy(alpha = 0.98f)
    val bottomColor = lerpColor(
        theme.surfaceColor,
        theme.accent,
        if (theme.isLight) 0.06f else 0.12f
    ).copy(alpha = 0.98f)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .dropShadow(shape) {
                        radius = 30.dp.toPx()
                        offset = Offset(0f, 12.dp.toPx())
                        color = Color.Black
                        alpha = if (theme.isLight) 0.18f else 0.45f
                    }
                    .clip(shape)
                    .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
                    .border(
                        1.dp,
                        if (theme.isLight) Color.White.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.12f),
                        shape
                    )
                    .padding(top = 26.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier
                        .size(58.dp)
                        .clip(RoundedCornerShape(50))
                        .background(theme.accent.copy(alpha = if (theme.isLight) 0.14f else 0.24f)),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText(
                        when {
                            hasUpdate -> "↓"
                            isError -> "!"
                            else -> "✓"
                        },
                        style = TextStyle(
                            color = theme.accent,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Spacer(Modifier.height(14.dp))
                BasicText(
                    title,
                    style = TextStyle(
                        color = theme.contentColor,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                )
                Spacer(Modifier.height(8.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 200.dp)
                        .padding(horizontal = 24.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    BasicText(
                        message,
                        modifier = Modifier.fillMaxWidth(),
                        style = TextStyle(
                            color = theme.subColor,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            textAlign = TextAlign.Center
                        )
                    )
                }
                Spacer(Modifier.height(20.dp))
                if (hasUpdate) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UpdatePillButton(
                            text = "稍后",
                            contentColor = theme.contentColor,
                            containerColor = if (theme.isLight) Color(0x12000000) else Color(0x1FFFFFFF),
                            modifier = Modifier.weight(1f)
                        ) { onDismiss() }
                        UpdatePillButton(
                            text = "前往下载",
                            contentColor = Color.White,
                            containerColor = theme.accent,
                            bold = true,
                            modifier = Modifier.weight(1f)
                        ) { onConfirm() }
                    }
                } else {
                    UpdatePillButton(
                        text = "好的",
                        contentColor = Color.White,
                        containerColor = theme.accent,
                        bold = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                    ) { onDismiss() }
                }
            }
        }
    }
}

@Composable
private fun UpdatePillButton(
    text: String,
    contentColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier,
    bold: Boolean = false,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
        label = "updateButtonScale"
    )
    val haptics = LocalHapticFeedback.current
    val pressedColor = lerpColor(
        containerColor,
        if (containerColor.luminance() > 0.5f) Color.Black else Color.White,
        0.12f
    )
    Box(
        modifier
            .height(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(50))
            .background(if (pressed) pressedColor else containerColor)
            .clickable(
                interactionSource = interaction,
                indication = null
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        BasicText(
            text,
            style = TextStyle(
                color = contentColor,
                fontSize = 16.sp,
                fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Medium
            )
        )
    }
}
