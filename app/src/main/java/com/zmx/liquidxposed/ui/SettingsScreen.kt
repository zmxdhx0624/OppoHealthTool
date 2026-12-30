package com.zmx.liquidxposed.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.zmx.liquidxposed.UpdateChecker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import com.kyant.backdrop.Backdrop

@Composable
fun SettingsScreen(
    backdrop: Backdrop,
    theme: GlassTheme,
    verboseLog: Boolean,
    demoHook: Boolean,
    themeMode: Int,
    onVerboseLog: (Boolean) -> Unit,
    onDemoHook: (Boolean) -> Unit,
    onThemeMode: (Int) -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 120.dp)
    ) {
        Spacer(Modifier.height(28.dp))
        BasicText("设置", style = TextStyle(color = theme.contentColor, fontSize = 30.sp, fontWeight = FontWeight.Bold))
        Spacer(Modifier.height(4.dp))
        BasicText("LSPosed 注入相关设置", style = TextStyle(color = theme.subColor, fontSize = 14.sp))

        Spacer(Modifier.height(22.dp))
        GlassCard(theme) {
            Column {
                BasicText("背景切换", style = TextStyle(color = theme.subColor, fontSize = 12.sp, fontWeight = FontWeight.Medium))
                Spacer(Modifier.height(14.dp))
                val options = listOf("自动切换", "浅色模式", "深色模式")
                val selectedIndex = themeMode.coerceIn(0, 2)
                val haptics = LocalHapticFeedback.current
                val density = LocalDensity.current
                var dragOffsetPx by remember { mutableStateOf<Float?>(null) }
                val latestSelected by rememberUpdatedState(selectedIndex)
                val latestOnThemeMode by rememberUpdatedState(onThemeMode)
                BoxWithConstraints(
                    Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val pointerId = down.id
                                val startX = down.position.x
                                val startY = down.position.y
                                val width = size.width.toFloat()
                                val segment = width / options.size
                                val touchSlop = viewConfiguration.touchSlop
                                var dragging = false
                                fun selectAt(x: Float, followFinger: Boolean) {
                                    val clamped = x.coerceIn(0f, width - 0.01f)
                                    val index = (clamped / segment).toInt().coerceIn(0, options.lastIndex)
                                    if (followFinger) {
                                        dragOffsetPx = (clamped - segment / 2f).coerceIn(0f, width - segment)
                                    }
                                    if (index != latestSelected) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        latestOnThemeMode(index)
                                    }
                                }
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                    if (!change.pressed) {
                                        if (!dragging) {
                                            selectAt(change.position.x, false)
                                        }
                                        change.consume()
                                        break
                                    }
                                    val dx = change.position.x - startX
                                    val dy = change.position.y - startY
                                    if (!dragging && abs(dx) > touchSlop && abs(dx) > abs(dy)) {
                                        dragging = true
                                    }
                                    if (dragging) {
                                        change.consume()
                                        selectAt(change.position.x, true)
                                    } else if (abs(dy) > touchSlop) {
                                        break
                                    }
                                }
                                dragOffsetPx = null
                            }
                        }
                        .graphicsLayer {
                            shape = RoundedCornerShape(16.dp)
                            clip = true
                        }
                        .drawBackdrop(
                            backdrop = backdrop,
                            shape = { RoundedCornerShape(16.dp) },
                            effects = {
                                blur(6f.dp.toPx())
                                lens(
                                    refractionHeight = 10f.dp.toPx(),
                                    refractionAmount = 12f.dp.toPx(),
                                    depthEffect = true,
                                    chromaticAberration = true
                                )
                            },
                            shadow = null,
                            highlight = {
                                Highlight.Default.copy(alpha = 0.4f + 0.25f * theme.lightProgress)
                            },
                            onDrawSurface = {
                                drawRoundRect(
                                    color = lerpColor(Color.White.copy(0.07f), Color(0xFFDBDBDB).copy(0.88f), theme.lightProgress),
                                    cornerRadius = CornerRadius(16f.dp.toPx())
                                )
                            }
                        )
                ) {
                    val segmentWidth = maxWidth / options.size
                    val restingOffset by animateDpAsState(
                        targetValue = segmentWidth * selectedIndex,
                        animationSpec = spring(dampingRatio = 0.82f, stiffness = 500f),
                        label = "themeSegment"
                    )
                    val indicatorOffset = dragOffsetPx?.let { with(density) { it.toDp() } } ?: restingOffset
                    Box(
                        Modifier
                            .offset(x = indicatorOffset)
                            .width(segmentWidth)
                            .fillMaxHeight()
                            .padding(3.dp)
                            .graphicsLayer {
                                shape = RoundedCornerShape(13.dp)
                                clip = true
                            }
                            .drawBackdrop(
                                backdrop = backdrop,
                                shape = { RoundedCornerShape(13.dp) },
                                effects = {
                                    blur(4f.dp.toPx())
                                    lens(
                                        refractionHeight = 8f.dp.toPx(),
                                        refractionAmount = 10f.dp.toPx(),
                                        depthEffect = true,
                                        chromaticAberration = true
                                    )
                                },
                                shadow = null,
                                highlight = {
                                    Highlight.Default.copy(alpha = 0.65f + 0.25f * theme.lightProgress)
                                },
                                onDrawSurface = {
                                    drawRoundRect(
                                        color = lerpColor(Color.White.copy(0.16f), Color.White.copy(0.62f), theme.lightProgress),
                                        cornerRadius = CornerRadius(13f.dp.toPx())
                                    )
                                }
                            )
                    )
                    Row(
                        Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        options.forEachIndexed { index, title ->
                            Box(
                                Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.Center
                            ) {
                                BasicText(
                                    title,
                                    style = TextStyle(
                                        color = if (index == selectedIndex) theme.contentColor else theme.subColor,
                                        fontSize = 13.sp,
                                        fontWeight = if (index == selectedIndex) FontWeight.SemiBold else FontWeight.Normal,
                                        textAlign = TextAlign.Center
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        GlassCard(theme) {
            Column {
                BasicText("注入功能", style = TextStyle(color = theme.subColor, fontSize = 12.sp, fontWeight = FontWeight.Medium))
                Spacer(Modifier.height(14.dp))
                ToggleRow(
                    title = "调试日志",
                    subtitle = "在目标进程中输出模块加载与 hook 日志",
                    checked = verboseLog,
                    onCheckedChange = onVerboseLog,
                    accent = theme.accent,
                    contentColor = theme.contentColor,
                    subColor = theme.subColor
                )
                Spacer(Modifier.height(16.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(if (theme.isLight) Color(0x1F000000) else Color(0x1FFFFFFF))
                )
                Spacer(Modifier.height(16.dp))
                ToggleRow(
                    title = "示例 Hook",
                    subtitle = "拦截示例方法并在返回值后追加标记，演示 API 102 用法",
                    checked = demoHook,
                    onCheckedChange = onDemoHook,
                    accent = theme.accent,
                    contentColor = theme.contentColor,
                    subColor = theme.subColor
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        val uriHandler = LocalUriHandler.current
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val sourceInteraction = remember { MutableInteractionSource() }
        val updateInteraction = remember { MutableInteractionSource() }
        var checkingUpdate by remember { mutableStateOf(false) }
        var updateDialog by remember { mutableStateOf<UpdateDialog?>(null) }
        updateDialog?.let { dialog ->
            UpdateAlertDialog(
                theme = theme,
                title = dialog.title,
                message = dialog.message,
                hasUpdate = dialog.url != null,
                onDismiss = { updateDialog = null },
                onConfirm = {
                    val url = dialog.url
                    updateDialog = null
                    if (url != null) uriHandler.openUri(url)
                }
            )
        }
        GlassCard(theme) {
            Column {
                BasicText("关于", style = TextStyle(color = theme.subColor, fontSize = 12.sp, fontWeight = FontWeight.Medium))
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = sourceInteraction,
                            indication = null
                        ) { uriHandler.openUri("https://github.com/zmxdhx0624/OppoHealthTool") },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        BasicText("GitHub 源码", style = TextStyle(color = theme.contentColor, fontSize = 16.sp, fontWeight = FontWeight.Medium))
                        Spacer(Modifier.height(2.dp))
                        BasicText("github.com/zmxdhx0624/OppoHealthTool", style = TextStyle(color = theme.subColor, fontSize = 12.sp))
                    }
                    BasicText("↗", style = TextStyle(color = theme.subColor, fontSize = 18.sp))
                }
                Spacer(Modifier.height(16.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(if (theme.isLight) Color(0x1F000000) else Color(0x1FFFFFFF))
                )
                Spacer(Modifier.height(16.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    BasicText("版本", style = TextStyle(color = theme.contentColor, fontSize = 16.sp, fontWeight = FontWeight.Medium))
                    BasicText("1.0.5", style = TextStyle(color = theme.subColor, fontSize = 14.sp))
                }
                Spacer(Modifier.height(16.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(if (theme.isLight) Color(0x1F000000) else Color(0x1FFFFFFF))
                )
                Spacer(Modifier.height(16.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = updateInteraction,
                            indication = null
                        ) {
                            if (!checkingUpdate) {
                                checkingUpdate = true
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) { UpdateChecker.fetchLatest() }
                                    checkingUpdate = false
                                    val current = try {
                                        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.5"
                                    } catch (_: Throwable) { "1.0.5" }
                                    result.onSuccess { info ->
                                        if (UpdateChecker.isNewer(info.version, current)) {
                                            updateDialog = UpdateDialog(
                                                title = "发现新版本 ${info.version}",
                                                message = info.body.ifBlank { "有新版本可用" }.take(500),
                                                url = info.htmlUrl
                                            )
                                        } else {
                                            updateDialog = UpdateDialog("检查更新", "当前已是最新版本 $current", null)
                                        }
                                    }.onFailure {
                                        updateDialog = UpdateDialog("检查更新", "检查失败，请检查网络后重试", null)
                                    }
                                }
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        BasicText("检查更新", style = TextStyle(color = theme.contentColor, fontSize = 16.sp, fontWeight = FontWeight.Medium))
                        Spacer(Modifier.height(2.dp))
                        BasicText("当前版本 1.0.5", style = TextStyle(color = theme.subColor, fontSize = 12.sp))
                    }
                    BasicText(if (checkingUpdate) "检查中…" else "检查", style = TextStyle(color = theme.subColor, fontSize = 14.sp))
                }
            }
        }
    }
}


private data class UpdateDialog(
    val title: String,
    val message: String,
    val url: String?
)


@Composable
private fun UpdateAlertDialog(
    theme: GlassTheme,
    title: String,
    message: String,
    hasUpdate: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val shape = RoundedCornerShape(30.dp)
    val dividerColor = if (theme.isLight) Color(0x1A000000) else Color(0x1FFFFFFF)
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
                    .padding(top = 26.dp),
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
                        if (hasUpdate) "↓" else "✓",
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
                Spacer(Modifier.height(22.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(0.5.dp)
                        .background(dividerColor)
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hasUpdate) {
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { onDismiss() },
                            contentAlignment = Alignment.Center
                        ) {
                            BasicText(
                                "稍后",
                                style = TextStyle(
                                    color = theme.subColor,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                        }
                        Box(
                            Modifier
                                .width(0.5.dp)
                                .height(24.dp)
                                .background(dividerColor)
                        )
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { onConfirm() },
                            contentAlignment = Alignment.Center
                        ) {
                            BasicText(
                                "前往下载",
                                style = TextStyle(
                                    color = theme.accent,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    } else {
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { onDismiss() },
                            contentAlignment = Alignment.Center
                        ) {
                            BasicText(
                                "好的",
                                style = TextStyle(
                                    color = theme.accent,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
