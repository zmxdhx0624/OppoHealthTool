package com.zmx.liquidxposed.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlin.math.abs

@Composable
fun FeatureScreen(
    backdrop: Backdrop,
    theme: GlassTheme,
    wristTemp: Boolean,
    onWristTemp: (Boolean) -> Unit,
    wakeEnabled: Boolean,
    sleepModeAlarm: Boolean,
    wakeMinutes: Int,
    onWakeEnabled: (Boolean) -> Unit,
    onSleepModeAlarm: (Boolean) -> Unit,
    onWakeMinutes: (Int) -> Unit
) {
    val hours = (wakeMinutes / 60).coerceIn(0, 23)
    val minutes = (wakeMinutes % 60).coerceIn(0, 59)
    val hourValues = (0..23).toList()
    val minuteValues = (0..59).toList()
    val showDuration = wakeEnabled || sleepModeAlarm
    val dividerColor = if (theme.isLight) Color(0x1F000000) else Color(0x1FFFFFFF)
    val selectorColor = if (theme.isLight) Color(0x0F000000) else Color(0x1FFFFFFF)
    var pickerExpanded by rememberSaveable { mutableStateOf(false) }

    // 两个定时功能都关闭时，下次重新开启回到默认的收起状态
    LaunchedEffect(showDuration) {
        if (!showDuration) pickerExpanded = false
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 120.dp)
    ) {
        Spacer(Modifier.height(28.dp))
        BasicText("功能", style = TextStyle(color = theme.contentColor, fontSize = 30.sp, fontWeight = FontWeight.Bold))
        Spacer(Modifier.height(4.dp))
        BasicText("控制注入到目标进程的行为", style = TextStyle(color = theme.subColor, fontSize = 14.sp))

        Spacer(Modifier.height(22.dp))
        GlassCard(theme) {
            Column {
                BasicText("功能开关", style = TextStyle(color = theme.subColor, fontSize = 12.sp, fontWeight = FontWeight.Medium))
                Spacer(Modifier.height(14.dp))
                ToggleRow(
                    title = "手腕温度显示",
                    subtitle = "在 OPPO 健康「手腕温度」图表提示中显示精确温度（绝对值与基线）",
                    checked = wristTemp,
                    onCheckedChange = onWristTemp,
                    accent = theme.accent,
                    contentColor = theme.contentColor,
                    subColor = theme.subColor
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        GlassCard(theme) {
            Column {
                BasicText("睡眠", style = TextStyle(color = theme.subColor, fontSize = 12.sp, fontWeight = FontWeight.Medium))
                Spacer(Modifier.height(14.dp))

                // 定时唤醒：睡眠状态触发；开启定时睡眠闹钟后自动关闭并禁用
                Column(Modifier.alpha(if (sleepModeAlarm) 0.42f else 1f)) {
                    ToggleRow(
                        title = "定时唤醒",
                        subtitle = "依据睡眠状态：检测到入睡后，按设定时长创建唤醒闹钟",
                        checked = wakeEnabled,
                        onCheckedChange = onWakeEnabled,
                        accent = theme.accent,
                        contentColor = theme.contentColor,
                        subColor = theme.subColor,
                        enabled = !sleepModeAlarm
                    )
                }

                Spacer(Modifier.height(14.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(dividerColor))
                Spacer(Modifier.height(14.dp))

                ToggleRow(
                    title = "定时唤醒方案2",
                    subtitle = "判断方式：联动免打扰（打开「睡眠-作息习惯与提醒-联动手机免打扰」后生效）",
                    checked = sleepModeAlarm,
                    onCheckedChange = onSleepModeAlarm,
                    accent = theme.accent,
                    contentColor = theme.contentColor,
                    subColor = theme.subColor
                )

                // 两个定时闹钟都关闭时隐藏时长选择器，展开/收起带过渡动画
                AnimatedVisibility(
                    visible = showDuration,
                    enter = expandVertically(
                        animationSpec = tween(320, easing = FastOutSlowInEasing),
                        expandFrom = Alignment.Top
                    ) + fadeIn(tween(220, easing = FastOutSlowInEasing)),
                    exit = shrinkVertically(
                        animationSpec = tween(260, easing = FastOutSlowInEasing),
                        shrinkTowards = Alignment.Top
                    ) + fadeOut(tween(140, easing = FastOutSlowInEasing))
                ) {
                    Column {
                        Spacer(Modifier.height(14.dp))
                        Box(Modifier.fillMaxWidth().height(1.dp).background(dividerColor))
                        Spacer(Modifier.height(14.dp))

                        BasicText(
                            "闹钟时长",
                            style = TextStyle(color = theme.contentColor, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        )
                        Spacer(Modifier.height(8.dp))

                        // 默认收起成一行小计时条，点击后才展开滚轮，避免上下滑动页面时误触
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(selectorColor)
                                .clickable { pickerExpanded = !pickerExpanded }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BasicText(
                                "${hours} 小时 ${minutes} 分钟",
                                style = TextStyle(
                                    color = theme.contentColor,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                )
                            )
                            Spacer(Modifier.weight(1f))
                            BasicText(
                                if (pickerExpanded) "收起" else "展开",
                                style = TextStyle(color = theme.subColor, fontSize = 13.sp)
                            )
                        }

                        AnimatedVisibility(
                            visible = pickerExpanded,
                            enter = expandVertically(
                                animationSpec = tween(280, easing = FastOutSlowInEasing),
                                expandFrom = Alignment.Top
                            ) + fadeIn(tween(180, easing = FastOutSlowInEasing)),
                            exit = shrinkVertically(
                                animationSpec = tween(220, easing = FastOutSlowInEasing),
                                shrinkTowards = Alignment.Top
                            ) + fadeOut(tween(120, easing = FastOutSlowInEasing))
                        ) {
                            Column {
                                Spacer(Modifier.height(6.dp))
                                IosTimePicker(
                                    hourValues = hourValues,
                                    minuteValues = minuteValues,
                                    hourIndex = hours,
                                    minuteIndex = minutes,
                                    isLight = theme.isLight,
                                    contentColor = theme.contentColor,
                                    onHourSelected = { idx -> onWakeMinutes(maxOf(1, hourValues[idx] * 60 + minutes)) },
                                    onMinuteSelected = { idx -> onWakeMinutes(maxOf(1, hours * 60 + minuteValues[idx])) }
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(28.dp))
    }
}

/**
 * iOS 风格时间选择器：双列滚轮 + 贯穿双列的圆角选中条，数字和单位分离，滚动带景深渐隐。
 */
@Composable
private fun IosTimePicker(
    hourValues: List<Int>,
    minuteValues: List<Int>,
    hourIndex: Int,
    minuteIndex: Int,
    isLight: Boolean,
    contentColor: Color,
    onHourSelected: (Int) -> Unit,
    onMinuteSelected: (Int) -> Unit
) {
    val itemHeight = 44.dp
    val visibleRows = 5
    val pickerHeight = itemHeight * visibleRows
    val selectionColor = if (isLight) Color(0x0F000000) else Color(0x1FFFFFFF)
    val selectionShape = RoundedCornerShape(14.dp)

    // 滚轮滑到首尾后继续拖动时，吃掉剩余滚动，避免带动整个页面上下滑动
    val consumeOverscroll = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                return if (available.y != 0f) Offset(0f, available.y) else Offset.Zero
            }
        }
    }
    Box(Modifier.fillMaxWidth().nestedScroll(consumeOverscroll), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .width(292.dp)
                .height(pickerHeight),
            contentAlignment = Alignment.Center
        ) {
            // 贯穿双列的 iOS 风格选中背景
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(selectionShape)
                    .background(selectionColor)
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                WheelColumn(
                    modifier = Modifier.weight(1f),
                    values = hourValues,
                    initialIndex = hourIndex,
                    unit = "小时",
                    itemHeight = itemHeight,
                    visibleRows = visibleRows,
                    contentColor = contentColor,
                    onSelected = onHourSelected
                )
                Spacer(Modifier.width(10.dp))
                WheelColumn(
                    modifier = Modifier.weight(1f),
                    values = minuteValues,
                    initialIndex = minuteIndex,
                    unit = "分钟",
                    itemHeight = itemHeight,
                    visibleRows = visibleRows,
                    contentColor = contentColor,
                    onSelected = onMinuteSelected
                )
            }
        }
    }
}

@Composable
private fun WheelColumn(
    modifier: Modifier,
    values: List<Int>,
    initialIndex: Int,
    unit: String,
    itemHeight: Dp,
    visibleRows: Int,
    contentColor: Color,
    onSelected: (Int) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val pagerHeight = itemHeight * visibleRows
    val currentOnSelected by rememberUpdatedState(onSelected)
    val state = rememberPagerState(
        initialPage = initialIndex.coerceIn(values.indices),
        pageCount = { values.size }
    )

    // 滑动跨过每一项时给出轻微震动反馈；首次进入不震动
    LaunchedEffect(state) {
        snapshotFlow { state.currentPage }
            .distinctUntilChanged()
            .drop(1)
            .collect { page ->
                val idx = page.coerceIn(values.indices)
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                currentOnSelected(idx)
            }
    }

    // 松手后带惯性滑行，可连续滚过多项，再平顺吸附到选中项
    val flingBehavior = PagerDefaults.flingBehavior(
        state = state,
        pagerSnapDistance = PagerSnapDistance.atMost(values.size),
        decayAnimationSpec = remember {
            exponentialDecay<Float>(frictionMultiplier = 0.55f)
        },
        snapAnimationSpec = spring(
            dampingRatio = 0.86f,
            stiffness = 260f,
            visibilityThreshold = 0.5f
        ),
        snapPositionalThreshold = 0.35f
    )

    Box(
        modifier = modifier.height(pagerHeight),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VerticalPager(
            state = state,
            flingBehavior = flingBehavior,
            modifier = Modifier
                .weight(1f)
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    // 上下渐隐，模拟 iOS 滚轮的纵深
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.15f to Color.Black,
                            0.85f to Color.Black,
                            1f to Color.Transparent
                        ),
                        blendMode = BlendMode.DstIn
                    )
                },
            pageSize = PageSize.Fixed(itemHeight),
            contentPadding = PaddingValues(vertical = itemHeight * (visibleRows / 2))
        ) { page ->
            val signed = (state.currentPage - page) + state.currentPageOffsetFraction
            val offset = abs(signed).coerceIn(0f, 2f)
            val selected = offset < 0.5f
            Box(
                Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                BasicText(
                    values[page].toString().padStart(2, '0'),
                    modifier = Modifier.graphicsLayer {
                        alpha = (1f - offset * 0.48f).coerceIn(0.16f, 1f)
                        val scale = (1f - offset * 0.10f).coerceIn(0.80f, 1f)
                        scaleX = scale
                        scaleY = scale
                        rotationX = (-signed * 18f).coerceIn(-36f, 36f)
                        cameraDistance = 12f * density
                    },
                    style = TextStyle(
                        color = contentColor,
                        fontSize = 25.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        fontFeatureSettings = "tnum"
                    )
                )
            }
        }
            BasicText(
                unit,
                modifier = Modifier.width(36.dp),
                style = TextStyle(
                    color = contentColor.copy(alpha = 0.62f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            )
        }
    }
}
