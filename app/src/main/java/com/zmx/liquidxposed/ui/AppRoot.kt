package com.zmx.liquidxposed.ui

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawPlainBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.runtimeShaderEffect
import com.zmx.liquidxposed.AppPrefs
import com.zmx.liquidxposed.ModuleActivation
import com.zmx.liquidxposed.ModuleState
import com.zmx.liquidxposed.UpdateChecker
import com.zmx.liquidxposed.UpdateInfo
import com.zmx.liquidxposed.ui.liquid.LiquidBottomTab
import com.zmx.liquidxposed.ui.liquid.LiquidBottomTabs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun AppRoot() {
    val context = LocalContext.current
    val prefs = remember { AppPrefs.get(context) }

    var verboseLog by remember { mutableStateOf(prefs.getBoolean(AppPrefs.KEY_VERBOSE_LOG, false)) }
    var demoHook by remember { mutableStateOf(prefs.getBoolean(AppPrefs.KEY_DEMO_HOOK, false)) }
    var autoUpdate by remember { mutableStateOf(prefs.getBoolean(AppPrefs.KEY_AUTO_UPDATE, true)) }
    var wristTemp by remember { mutableStateOf(prefs.getBoolean(AppPrefs.KEY_WRIST_TEMP, true)) }
    val hasWakeScheme = prefs.contains(AppPrefs.KEY_WAKE_SCHEME)
    val legacyWakeEnabled = prefs.getBoolean(AppPrefs.KEY_WAKE_ENABLED, true)
    val legacySleepModeAlarm = prefs.getBoolean(AppPrefs.KEY_SLEEP_MODE_ALARM, false)
    val hasSnoreScheme = prefs.contains(AppPrefs.KEY_SNORE_SCHEME)
    val legacySnoreEnabled = prefs.getBoolean(AppPrefs.KEY_SNORE_ENABLED, false)
    val legacySnoreSleepMode = prefs.getBoolean(AppPrefs.KEY_SNORE_SLEEP_MODE, false)
    var wakeEnabled by remember { mutableStateOf(if (hasWakeScheme) legacyWakeEnabled else (legacyWakeEnabled || legacySleepModeAlarm)) }
    var wakeScheme by remember { mutableStateOf(if (hasWakeScheme) prefs.getInt(AppPrefs.KEY_WAKE_SCHEME, 0) else if (legacySleepModeAlarm) 1 else 0) }
    var wakeMinutes by remember { mutableStateOf(prefs.getInt(AppPrefs.KEY_WAKE_MINUTES, AppPrefs.DEFAULT_WAKE_MINUTES)) }
    var snoreEnabled by remember { mutableStateOf(if (hasSnoreScheme) legacySnoreEnabled else (legacySnoreEnabled || legacySnoreSleepMode)) }
    var snoreScheme by remember { mutableStateOf(if (hasSnoreScheme) prefs.getInt(AppPrefs.KEY_SNORE_SCHEME, 0) else if (legacySnoreSleepMode) 1 else 0) }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var sleepKnown by remember { mutableStateOf(prefs.getBoolean(AppPrefs.KEY_STATUS_SLEEP_KNOWN, false)) }
    var sleeping by remember { mutableStateOf(prefs.getBoolean(AppPrefs.KEY_STATUS_SLEEPING, false)) }
    var wristCurrent by remember { mutableIntStateOf(prefs.getInt(AppPrefs.KEY_STATUS_WRIST, 0)) }
    var wristBase by remember { mutableIntStateOf(prefs.getInt(AppPrefs.KEY_STATUS_WRIST_BASE, 0)) }
    var wristDate by remember { mutableIntStateOf(prefs.getInt(AppPrefs.KEY_STATUS_WRIST_DATE, 0)) }
    val activated by ModuleActivation.activated.collectAsState()

    var themeMode by remember { mutableStateOf(prefs.getInt(AppPrefs.KEY_THEME_MODE, 0)) }
    val systemDark = isSystemInDarkTheme()
    val targetLight = when (themeMode) {
        1 -> true
        2 -> false
        else -> !systemDark
    }
    val lightProgress by animateFloatAsState(
        targetValue = if (targetLight) 1f else 0f,
        animationSpec = tween(480, easing = FastOutSlowInEasing),
        label = "themeProgress"
    )
    val isLight = lightProgress >= 0.5f
    val appContext = context.applicationContext
    var wallpaperVersion by remember { mutableIntStateOf(0) }
    DisposableEffect(appContext) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                if (intent?.action == Intent.ACTION_WALLPAPER_CHANGED) {
                    wallpaperVersion++
                }
            }
        }
        val filter = IntentFilter(Intent.ACTION_WALLPAPER_CHANGED)
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                appContext.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                appContext.registerReceiver(receiver, filter)
            }
        } catch (_: Throwable) {
        }
        onDispose {
            try {
                appContext.unregisterReceiver(receiver)
            } catch (_: Throwable) {
            }
        }
    }
    DisposableEffect(appContext) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                if (intent?.action != ModuleState.ACTION_STATUS_CHANGED) return
                sleepKnown = intent.getBooleanExtra(ModuleState.EXTRA_SLEEP_KNOWN, sleepKnown)
                sleeping = intent.getBooleanExtra(ModuleState.EXTRA_SLEEPING, sleeping)
                wristCurrent = intent.getIntExtra(ModuleState.EXTRA_WRIST_CURRENT, wristCurrent)
                wristBase = intent.getIntExtra(ModuleState.EXTRA_WRIST_BASE, wristBase)
                wristDate = intent.getIntExtra(ModuleState.EXTRA_WRIST_DATE, wristDate)
                prefs.edit()
                    .putBoolean(AppPrefs.KEY_STATUS_SLEEP_KNOWN, sleepKnown)
                    .putBoolean(AppPrefs.KEY_STATUS_SLEEPING, sleeping)
                    .putInt(AppPrefs.KEY_STATUS_WRIST, wristCurrent)
                    .putInt(AppPrefs.KEY_STATUS_WRIST_BASE, wristBase)
                    .putInt(AppPrefs.KEY_STATUS_WRIST_DATE, wristDate)
                    .putLong(AppPrefs.KEY_STATUS_UPDATED_AT, intent.getLongExtra(ModuleState.EXTRA_UPDATED_AT, 0L))
                    .apply()
            }
        }
        val filter = IntentFilter(ModuleState.ACTION_STATUS_CHANGED)
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                appContext.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                appContext.registerReceiver(receiver, filter)
            }
        } catch (_: Throwable) {
        }
        onDispose {
            try {
                appContext.unregisterReceiver(receiver)
            } catch (_: Throwable) {
            }
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumed by remember { mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    var resumeTick by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    resumed = true
                    resumeTick++
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> resumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(selected, resumed, resumeTick) {
        if (selected == 0 && resumed) {
            repeat(3) {
                ModuleState.requestStatus(context)
                if (it < 2) delay(700)
            }
            while (true) {
                delay(3000)
                ModuleState.requestStatus(context)
            }
        }
    }
    val accent = remember(isLight, wallpaperVersion) {
        AccentPalette.monet(context, isLight)
    }
    val contentColor = lerp(Color(0xFFF2F2F7), Color(0xFF1C1C1E), lightProgress)
    val subColor = lerp(Color(0xFFAEAEB2), Color(0xFF3A3A3C), lightProgress)
    val backgroundColor = lerp(Color(0xFF000000), Color(0xFFFFFFFF), lightProgress)
    val surfaceColor = lerp(Color(0xFF242424), Color(0xFFFFFFFF), lightProgress)
    val theme = GlassTheme(
        isLight = isLight,
        contentColor = contentColor,
        subColor = subColor,
        accent = accent,
        surfaceColor = surfaceColor,
        cornerRadius = 26.dp,
        lightProgress = lightProgress
    )

    fun persist(key: String, value: Any) {
        prefs.edit().apply {
            when (value) {
                is Int -> putInt(key, value)
                is Boolean -> putBoolean(key, value)
                is String -> putString(key, value)
            }
        }.commit()
        if (key == AppPrefs.KEY_WRIST_TEMP || key == AppPrefs.KEY_WAKE_ENABLED ||
            key == AppPrefs.KEY_SLEEP_MODE_ALARM || key == AppPrefs.KEY_WAKE_MINUTES ||
            key == AppPrefs.KEY_WAKE_SCHEME || key == AppPrefs.KEY_SNORE_ENABLED ||
            key == AppPrefs.KEY_SNORE_SLEEP_MODE || key == AppPrefs.KEY_SNORE_SCHEME
        ) {
            ModuleState.broadcastState(
                context,
                wristTemp = prefs.getBoolean(AppPrefs.KEY_WRIST_TEMP, true),
                wakeEnabled = wakeEnabled && wakeScheme == 0,
                sleepModeAlarm = wakeEnabled && wakeScheme == 1,
                wakeMinutes = prefs.getInt(AppPrefs.KEY_WAKE_MINUTES, AppPrefs.DEFAULT_WAKE_MINUTES),
                snoreEnabled = snoreEnabled && snoreScheme == 0,
                snoreSleepMode = snoreEnabled && snoreScheme == 1
            )
        }
    }

    fun setWakeConfig(enabled: Boolean, scheme: Int) {
        wakeEnabled = enabled
        wakeScheme = scheme
        prefs.edit()
            .putBoolean(AppPrefs.KEY_WAKE_ENABLED, enabled)
            .putInt(AppPrefs.KEY_WAKE_SCHEME, scheme)
            .putBoolean(AppPrefs.KEY_SLEEP_MODE_ALARM, enabled && scheme == 1)
            .commit()
        ModuleState.broadcastState(
            context,
            wristTemp = prefs.getBoolean(AppPrefs.KEY_WRIST_TEMP, true),
            wakeEnabled = enabled && scheme == 0,
            sleepModeAlarm = enabled && scheme == 1,
            wakeMinutes = prefs.getInt(AppPrefs.KEY_WAKE_MINUTES, AppPrefs.DEFAULT_WAKE_MINUTES),
            snoreEnabled = snoreEnabled && snoreScheme == 0,
            snoreSleepMode = snoreEnabled && snoreScheme == 1
        )
        ModuleState.requestStatus(context)
    }

    fun setSnoreConfig(enabled: Boolean, scheme: Int) {
        snoreEnabled = enabled
        snoreScheme = scheme
        prefs.edit()
            .putBoolean(AppPrefs.KEY_SNORE_ENABLED, enabled)
            .putInt(AppPrefs.KEY_SNORE_SCHEME, scheme)
            .putBoolean(AppPrefs.KEY_SNORE_SLEEP_MODE, enabled && scheme == 1)
            .commit()
        ModuleState.broadcastState(
            context,
            wristTemp = prefs.getBoolean(AppPrefs.KEY_WRIST_TEMP, true),
            wakeEnabled = wakeEnabled && wakeScheme == 0,
            sleepModeAlarm = wakeEnabled && wakeScheme == 1,
            wakeMinutes = prefs.getInt(AppPrefs.KEY_WAKE_MINUTES, AppPrefs.DEFAULT_WAKE_MINUTES),
            snoreEnabled = enabled && scheme == 0,
            snoreSleepMode = enabled && scheme == 1
        )
        ModuleState.requestStatus(context)
    }

    // 进入界面时同步一次最新配置，确保目标进程拿到的是当前值
    LaunchedEffect(Unit) {
        ModuleState.broadcastState(
            context,
            wristTemp,
            wakeEnabled = wakeEnabled && wakeScheme == 0,
            sleepModeAlarm = wakeEnabled && wakeScheme == 1,
            wakeMinutes = wakeMinutes,
            snoreEnabled = snoreEnabled && snoreScheme == 0,
            snoreSleepMode = snoreEnabled && snoreScheme == 1
        )
    }

    val backdrop = rememberLayerBackdrop()
    val pageBackdrop = rememberLayerBackdrop()
    val barBackdrop = rememberCombinedBackdrop(backdrop, pageBackdrop)

    val view = LocalView.current
    val haptics = LocalHapticFeedback.current
    val uriHandler = LocalUriHandler.current
    var startupUpdate by remember { mutableStateOf<UpdateInfo?>(null) }
    var startupCheckRequest by remember { mutableIntStateOf(0) }
    var startupCheckFailed by remember { mutableStateOf(false) }
    LaunchedEffect(autoUpdate, startupCheckRequest) {
        if (!autoUpdate) return@LaunchedEffect
        startupCheckFailed = false
        if (!isNetworkAvailable(context)) {
            startupCheckFailed = true
            return@LaunchedEffect
        }
        val currentVersion = try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.1.2"
        } catch (_: Throwable) { "1.1.2" }
        val result = withContext(Dispatchers.IO) { UpdateChecker.fetchLatest() }
        result.onSuccess { info ->
            if (UpdateChecker.isNewer(info.version, currentVersion)) {
                startupUpdate = info
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        }.onFailure {
            startupCheckFailed = true
        }
    }
    RetryOnNetworkChange(
        active = autoUpdate && startupCheckFailed && startupUpdate == null
    ) {
        startupCheckRequest++
    }
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = isLight
                isAppearanceLightNavigationBars = isLight
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        LiquidBackground(
            Modifier
                .layerBackdrop(backdrop)
                .fillMaxSize(),
            color = backgroundColor
        )

        Box(
            Modifier
                .fillMaxSize()
                .layerBackdrop(pageBackdrop)
                .statusBarsPadding()
        ) {
            // 底栏切页：横向丝滑过渡，快速连续点击时直接重定向到最终页，始终停在完整页面不会卡在中间
            AnimatedContent(
                targetState = selected,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    val forward = targetState > initialState
                    (
                        slideInHorizontally(
                            animationSpec = tween(340, easing = FastOutSlowInEasing)
                        ) { width -> if (forward) width else -width } +
                            fadeIn(tween(200, easing = FastOutSlowInEasing))
                    ) togetherWith (
                        slideOutHorizontally(
                            animationSpec = tween(340, easing = FastOutSlowInEasing)
                        ) { width -> if (forward) -width else width } +
                            fadeOut(tween(200, easing = FastOutSlowInEasing))
                    )
                },
                label = "pageSlide"
            ) { page ->
                when (page) {
                    0 -> HomeScreen(
                        backdrop = backdrop,
                        theme = theme,
                        activated = activated,
                        sleepKnown = sleepKnown,
                        sleeping = sleeping,
                        wristCurrent = wristCurrent,
                        wristBase = wristBase,
                        wristDate = wristDate
                    )
                    1 -> FeatureScreen(
                        backdrop = backdrop,
                        theme = theme,
                        wristTemp = wristTemp,
                        onWristTemp = { v -> wristTemp = v; persist(AppPrefs.KEY_WRIST_TEMP, v) },
                        wakeEnabled = wakeEnabled,
                        wakeScheme = wakeScheme,
                        wakeMinutes = wakeMinutes,
                        snoreEnabled = snoreEnabled,
                        snoreScheme = snoreScheme,
                        onWakeEnabled = { v -> setWakeConfig(enabled = v, scheme = wakeScheme) },
                        onWakeScheme = { v -> setWakeConfig(enabled = wakeEnabled, scheme = v) },
                        onWakeMinutes = { v -> wakeMinutes = v; persist(AppPrefs.KEY_WAKE_MINUTES, v) },
                        onSnoreEnabled = { v -> setSnoreConfig(enabled = v, scheme = snoreScheme) },
                        onSnoreScheme = { v -> setSnoreConfig(enabled = snoreEnabled, scheme = v) }
                    )
                    else -> SettingsScreen(
                        backdrop = backdrop,
                        theme = theme,
                        verboseLog = verboseLog,
                        demoHook = demoHook,
                        autoUpdate = autoUpdate,
                        themeMode = themeMode,
                        onVerboseLog = { v -> verboseLog = v; persist(AppPrefs.KEY_VERBOSE_LOG, v) },
                        onDemoHook = { v -> demoHook = v; persist(AppPrefs.KEY_DEMO_HOOK, v) },
                        onAutoUpdate = { v -> autoUpdate = v; persist(AppPrefs.KEY_AUTO_UPDATE, v) },
                        onThemeMode = { v -> themeMode = v; persist(AppPrefs.KEY_THEME_MODE, v) }
                    )
                }
            }
        }

        // 顶部：从状态栏边缘渐进模糊（只模糊，不叠加泛白色调）
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .drawPlainBackdrop(
                    backdrop = barBackdrop,
                    shape = { RectangleShape },
                    effects = {
                        blur(6.dp.toPx())
                        runtimeShaderEffect("AlphaMaskTop", TOP_BLUR_SHADER, "content") {
                            setFloatUniform("size", size.width, size.height)
                        }
                    }
                )
                .height(150.dp)
        )

        ScopeRestartButton(
            backdrop = barBackdrop,
            theme = theme,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 12.dp, end = 20.dp)
        )

        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 30.dp)
        ) {
            LiquidBottomTabs(
                selectedTabIndex = { selected },
                onTabSelected = { index ->
                    if (index != selected) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selected = index
                    }
                },
                backdrop = barBackdrop,
                tabsCount = 3,
                isLightTheme = isLight,
                lightProgress = lightProgress,
                modifier = Modifier.fillMaxWidth()
            ) {
                LiquidBottomTab({ selected = 0 }, isSelected = selected == 0) {
                    val c = if (selected == 0) accent else contentColor
                    TabGlyph(TabKind.HOME, c)
                    BasicText("首页", style = TextStyle(color = c, fontSize = 12.sp))
                }
                LiquidBottomTab({ selected = 1 }, isSelected = selected == 1) {
                    val c = if (selected == 1) accent else contentColor
                    TabGlyph(TabKind.FEATURE, c)
                    BasicText("功能", style = TextStyle(color = c, fontSize = 12.sp))
                }
                LiquidBottomTab({ selected = 2 }, isSelected = selected == 2) {
                    val c = if (selected == 2) accent else contentColor
                    TabGlyph(TabKind.SETTINGS, c)
                    BasicText("设置", style = TextStyle(color = c, fontSize = 12.sp))
                }
            }
        }
    }
    startupUpdate?.let { info ->
        UpdateAlertDialog(
            theme = theme,
            title = "发现新版本 ${info.version}",
            message = info.body.ifBlank { "有新版本可用" }.take(500),
            hasUpdate = true,
            onDismiss = { startupUpdate = null },
            onConfirm = {
                startupUpdate = null
                uriHandler.openUri(info.htmlUrl)
            }
        )
    }
}

private const val TOP_BLUR_SHADER = """
uniform shader content;

uniform float2 size;

half4 main(float2 coord) {
    float blurAlpha = 1.0 - smoothstep(0.0, size.y * 0.78, coord.y);
    return content.eval(coord) * blurAlpha;
}
"""