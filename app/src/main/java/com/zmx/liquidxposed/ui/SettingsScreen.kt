package com.zmx.liquidxposed.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop

@Composable
fun SettingsScreen(
    backdrop: Backdrop,
    theme: GlassTheme,
    verboseLog: Boolean,
    demoHook: Boolean,
    onVerboseLog: (Boolean) -> Unit,
    onDemoHook: (Boolean) -> Unit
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
        val sourceInteraction = remember { MutableInteractionSource() }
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
                    BasicText("1.0.4", style = TextStyle(color = theme.subColor, fontSize = 14.sp))
                }
            }
        }
    }
}
