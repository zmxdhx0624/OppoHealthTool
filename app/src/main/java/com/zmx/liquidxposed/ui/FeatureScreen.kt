package com.zmx.liquidxposed.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop

@Composable
fun FeatureScreen(
    backdrop: Backdrop,
    theme: GlassTheme,
    wristTemp: Boolean,
    onWristTemp: (Boolean) -> Unit
) {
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

        Spacer(Modifier.height(28.dp))
    }
}
