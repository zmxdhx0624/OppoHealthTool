package com.zmx.liquidxposed

import android.content.Context
import android.content.SharedPreferences

/**
 * 本地配置存储：模块自身界面用，与注入到目标进程的 remote preferences 相互独立。
 */
object AppPrefs {
    private const val NAME = "liquidxposed"

    fun get(context: Context): SharedPreferences =
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    const val KEY_THEME_MODE = "theme_mode" // 0=跟随系统 1=浅色 2=深色
    const val KEY_ACCENT = "accent" // blue / cyan / green / orange / sakura / purple
    const val KEY_MONET_ENABLED = "monet_enabled"
    const val KEY_COLOR_STYLE = "color_style" // tonalspot / vibrant / expressive / neutral
    const val KEY_COLOR_STANDARD = "color_standard" // spec2025 / spec2021
    const val KEY_PURE_BLACK = "pure_black"
    const val KEY_PROGRESSIVE_BLUR = "progressive_blur"
    const val KEY_SHOW_LABELS = "show_labels"
    const val KEY_FLOATING_BAR = "floating_bar"
    const val KEY_SHOW_STATUS_CARD = "show_status_card"

    const val KEY_VERBOSE_LOG = "feature_verbose_log"
    const val KEY_DEMO_HOOK = "feature_demo_hook"
    const val KEY_AUTO_UPDATE = "feature_auto_update"
    const val KEY_WRIST_TEMP = "feature_wrist_temp"
    const val KEY_WAKE_ENABLED = "feature_wake_enabled"
    const val KEY_SLEEP_MODE_ALARM = "feature_sleep_mode_alarm"
    const val KEY_WAKE_MINUTES = "feature_wake_minutes"
    const val KEY_WAKE_SCHEME = "feature_wake_scheme"
    const val KEY_SNORE_ENABLED = "feature_snore_enabled"
    const val KEY_SNORE_SCHEME = "feature_snore_scheme"
    const val KEY_SNORE_SLEEP_MODE = "feature_snore_sleep_mode"
    const val KEY_STATUS_SLEEP_KNOWN = "status_sleep_known"
    const val KEY_STATUS_SLEEPING = "status_sleeping"
    const val KEY_STATUS_WRIST = "status_wrist_temp"
    const val KEY_STATUS_WRIST_BASE = "status_wrist_base"
    const val KEY_STATUS_WRIST_DATE = "status_wrist_date"
    const val KEY_STATUS_UPDATED_AT = "status_updated_at"
    const val DEFAULT_WAKE_MINUTES = 450 // 7 小时 30 分钟
}
