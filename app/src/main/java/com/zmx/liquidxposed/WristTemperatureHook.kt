package com.zmx.liquidxposed

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.util.Log
import android.view.View
import android.widget.TextView
import io.github.libxposed.api.XposedModule
import java.util.Locale

/**
 * 「手腕温度显示」：OPPO 健康（com.heytap.health）手腕温度页 hook。
 *
 * OPPO 健康 6.13.2 的数据模型：
 *  - WristTemperatureStat.wristTemperature / dayBaseLineWristTemperature 存的是绝对温度（整数，单位 0.01℃）
 *  - UI 只展示 (wristTemperature - dayBaseLine) / 100 的相对变化区间（范围 -0.14 ~ +0.55℃）
 * 因此页面上的「精确温度」被隐藏了。这里在「关于手腕温度」卡片文本末尾追加设备原始采集的
 * 绝对温度（精度 0.01℃）与对应基线，并随着日期/周期切换自动刷新。
 */
internal object WristTemperatureHook {
    private const val TAG = "OppoHealthTool"

    private const val FRAG_BASE = "com.heytap.health.wrist_temperature.ui.WristTemperatureHistoryBaseFragment"
    private const val FRAG_DAY = "com.heytap.health.wrist_temperature.ui.WristTemperatureHistoryDayFragment"
    private const val FRAG_WEEK = "com.heytap.health.wrist_temperature.ui.WristTemperatureHistoryWeekFragment"
    private const val FRAG_MONTH = "com.heytap.health.wrist_temperature.ui.WristTemperatureHistoryMonthFragment"
    private const val FRAG_YEAR = "com.heytap.health.wrist_temperature.ui.WristTemperatureHistoryYearFragment"
    private const val TOP_MARKER = "com.heytap.health.core.widget.charts.components.markerview.TopMarkerView"

    private const val MARKER = "\n\n【精确手腕温度 · 设备原始值】"
    private const val TOOLTIP_MARKER = "\n"
    private const val MAX_DAILY_LINES = 8

    /** 模块 App 通过广播实时推送的开关状态；未收到广播前回退到 remote preferences 的初始值。 */
    @Volatile
    private var liveEnabled: Boolean? = null
    private var receiverRegistered = false
    private var initialEnabled: () -> Boolean = { true }
    private var logFn: (String) -> Unit = {}

    fun install(
        module: XposedModule,
        cl: ClassLoader,
        isEnabled: () -> Boolean,
        log: (String) -> Unit
    ) {
        initialEnabled = isEnabled
        logFn = log
        // 周 / 月 / 年视图共用 BaseFragment.y0(long, long)：数据刷新与切换日期时都会调用
        try {
            val base = Class.forName(FRAG_BASE, false, cl)
            val y0 = base.getDeclaredMethod("y0", Long::class.javaPrimitiveType, Long::class.javaPrimitiveType)
            module.hook(y0).intercept { chain ->
                val result = chain.proceed()
                try {
                    val self = chain.thisObject
                    if (self != null) {
                        val stats = fieldValue(self, "K") as? List<*>
                        val tips = fieldValue(self, "y")
                        if (tips != null) {
                            val ctx = contextOfTips(tips)
                            StatusBridge.updateFromStats(stats, ctx)
                            val enabled = resolveEnabled(ctx)
                            applyText(tips, if (enabled) buildBlock(stats, null) else null)
                        }
                    }
                } catch (t: Throwable) {
                    Log.w(TAG, "wrist temperature update (base) failed", t)
                }
                result
            }
            log("hooked $FRAG_BASE.y0")
        } catch (t: Throwable) {
            log("hook $FRAG_BASE.y0 failed: $t")
        }

        // 日视图：e0(long) 负责刷新当天卡片；数据列表在 L，关于卡片在 D
        try {
            val day = Class.forName(FRAG_DAY, false, cl)
            val e0 = day.getDeclaredMethod("e0", Long::class.javaPrimitiveType)
            module.hook(e0).intercept { chain ->
                val result = chain.proceed()
                try {
                    val self = chain.thisObject
                    if (self != null) {
                        val stats = fieldValue(self, "L") as? List<*>
                        val tips = fieldValue(self, "D")
                        val timestamp = chain.getArg(0) as? Long ?: 0L
                        if (tips != null) {
                            val ctx = contextOfTips(tips)
                            StatusBridge.updateFromStats(stats, ctx)
                            val enabled = resolveEnabled(ctx)
                            applyText(tips, if (enabled) buildBlock(stats, dayKey(timestamp)) else null)
                        }
                    }
                } catch (t: Throwable) {
                    Log.w(TAG, "wrist temperature update (day) failed", t)
                }
                result
            }
            log("hooked $FRAG_DAY.e0")
        } catch (t: Throwable) {
            log("hook $FRAG_DAY.e0 failed: $t")
        }

        // 周 / 月 / 年图表：点击每日数据点后，在提示气泡「+0.2℃」下方追加精确温度
        try {
            val topMarker = Class.forName(TOP_MARKER, false, cl)
            val refreshContent = topMarker.declaredMethods.firstOrNull {
                it.name == "refreshContent" && it.parameterTypes.size == 2
            } ?: throw NoSuchMethodException("TopMarkerView.refreshContent(Entry, Highlight)")
            module.hook(refreshContent).intercept { chain ->
                val result = chain.proceed()
                try {
                    val entry = chain.getArg(0)
                    val marker = chain.thisObject
                    if (entry != null && marker != null) {
                        val contentView = fieldValue(marker, "contentView") as? TextView
                        applyTooltip(marker, entry, resolveEnabled(contentView?.context))
                    }
                } catch (t: Throwable) {
                    Log.w(TAG, "wrist temperature tooltip update failed", t)
                }
                result
            }
            log("hooked $TOP_MARKER.refreshContent")
        } catch (t: Throwable) {
            log("hook $TOP_MARKER.refreshContent failed: $t")
        }
    }

    /**
     * 解析当前开关状态：
     *  - 首次被 Hook 调用时在目标进程注册广播接收器，接收模块 App 发来的实时开关广播；
     *  - 注册时系统返回的 sticky 广播可直接拿到模块 App 最近一次状态（即使目标进程是刚启动的）；
     *  - 都没拿到时回退到 remote preferences 的值。
     */
    private fun resolveEnabled(context: Context?): Boolean {
        if (!receiverRegistered) {
            val ctx = context?.applicationContext
            if (ctx != null) {
                synchronized(this) {
                    if (!receiverRegistered) {
                        val initial = try { initialEnabled() } catch (_: Throwable) { true }
                        liveEnabled = initial
                        val receiver = object : BroadcastReceiver() {
                            override fun onReceive(c: Context?, intent: Intent?) {
                                val value = intent?.getBooleanExtra(ModuleState.EXTRA_WRIST_TEMP, initial)
                                    ?: return
                                liveEnabled = value
                                logFn("wrist feature state changed by broadcast: $value")
                            }
                        }
                        try {
                            val filter = IntentFilter(ModuleState.ACTION_STATE_CHANGED)
                            val sticky: Intent? =
                                if (Build.VERSION.SDK_INT >= 33) {
                                    ctx.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
                                } else {
                                    @Suppress("UnspecifiedRegisterReceiverFlag")
                                    ctx.registerReceiver(receiver, filter)
                                }
                            receiverRegistered = true
                            if (sticky != null) {
                                val value = sticky.getBooleanExtra(ModuleState.EXTRA_WRIST_TEMP, initial)
                                liveEnabled = value
                                logFn("wrist feature initial state from sticky broadcast: $value")
                            } else {
                                logFn("wrist feature receiver registered, initial state: $initial")
                            }
                        } catch (t: Throwable) {
                            logFn("wrist feature receiver register failed: $t")
                        }
                    }
                }
            }
        }
        return liveEnabled ?: try { initialEnabled() } catch (_: Throwable) { true }
    }

    private fun contextOfTips(tips: Any): Context? = try {
        val inner = fieldValue(tips, "mDefaultTopTips")
        val content = inner?.javaClass?.getMethod("getContent")?.invoke(inner) as? TextView
        content?.context
    } catch (_: Throwable) {
        null
    }

    /** 在点击数据点的提示气泡里追加「34.95℃（基线 34.80℃）」；关闭开关时自动还原为原样。 */
    private fun applyTooltip(marker: Any, entry: Any, enabled: Boolean) {
        // 区分图表类型：只有手腕温度周/月/年图表（格式化器 lambda 持有的 fragment 是手腕温度页）才处理
        val formatter = fieldValue(marker, "markerViewValueFormatter") ?: return
        val fragment = fieldValue(formatter, "b") ?: return
        val fragmentName = fragment.javaClass.name
        if (fragmentName != FRAG_WEEK && fragmentName != FRAG_MONTH && fragmentName != FRAG_YEAR) return

        val contentView = fieldValue(marker, "contentView") as? TextView ?: return
        val current = contentView.text?.toString() ?: return
        val base = current.substringBefore(TOOLTIP_MARKER)
        val stats = fieldValue(fragment, "K") as? List<*>
        StatusBridge.updateFromStats(stats, contentView.context)
        val block = if (enabled) buildTooltipBlock(entry, stats) else null
        val next = if (block == null) base else base + TOOLTIP_MARKER + block
        if (next != current) {
            contentView.setSingleLine(block == null)
            contentView.setText(next)
            // TopMarkerView.refreshContent 的第一段 proceed() 已经在设置原文本后 measure/layout 过一次，
            // 这里改完文本必须重新测量布局，否则新增的一行会被旧的提示框高度裁掉看不见。
            remeasureMarker(marker)
        }
    }

    private fun remeasureMarker(marker: Any) {
        val view = marker as? View ?: return
        val spec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        view.measure(spec, spec)
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
    }

    private fun buildTooltipBlock(entry: Any, stats: List<*>?): String? {
        if (stats.isNullOrEmpty()) return null
        val data: Any = try {
            entry.javaClass.getMethod("getData").invoke(entry)
        } catch (_: Throwable) {
            null
        } ?: return null

        // 年视图 Entry.data 直接是 WristTemperatureStat；周/月视图是 TimeStampedData（带原始毫秒时间戳）
        val date: Int? = if (data.javaClass.name.endsWith("WristTemperatureStat")) {
            callInt(data, "getDate")
        } else {
            val timestamp = callLong(data, "getTimestamp") ?: 0L
            if (timestamp > 0L) dayKey(timestamp) else null
        }
        if (date == null) return null

        var stat: Any? = null
        for (item in stats) {
            if (item != null && callInt(item, "getDate") == date) {
                stat = item
                break
            }
        }
        if (stat == null) return null
        val wrist = callInt(stat, "getWristTemperature") ?: return null
        val base = callInt(stat, "getDayBaseLineWristTemperature") ?: return null
        if (wrist !in 1..10000 || base !in 1..10000) return null
        return String.format(Locale.CHINA, "%.2f℃（基线 %.2f℃）", wrist / 100f, base / 100f)
    }

    private data class Entry(val date: Int, val wrist: Int, val base: Int)

    private fun buildBlock(stats: List<*>?, filterDate: Int?): String? {
        if (stats.isNullOrEmpty()) return null
        val entries = ArrayList<Entry>()
        for (item in stats) {
            if (item == null) continue
            val date = callInt(item, "getDate") ?: continue
            if (filterDate != null && date != filterDate) continue
            val wrist = callInt(item, "getWristTemperature") ?: continue
            val base = callInt(item, "getDayBaseLineWristTemperature") ?: continue
            // 过滤无数据/无效值（与 ok0.a.c 的判断保持一致）
            if (wrist !in 1..10000 || base !in 1..10000) continue
            entries.add(Entry(date, wrist, base))
        }
        if (entries.isEmpty()) return null
        entries.sortBy { it.date }

        val minWrist = entries.minOf { it.wrist } / 100f
        val maxWrist = entries.maxOf { it.wrist } / 100f
        val minBase = entries.minOf { it.base } / 100f
        val maxBase = entries.maxOf { it.base } / 100f
        val sb = StringBuilder()

        if (entries.size == 1) {
            val e = entries[0]
            sb.append(String.format(Locale.CHINA, "%s %.2f℃（基线 %.2f℃，%+.2f℃）",
                formatDate(e.date), e.wrist / 100f, e.base / 100f, (e.wrist - e.base) / 100f))
            return sb.toString()
        }

        sb.append(String.format(Locale.CHINA, "绝对值 %.2f ~ %.2f℃（基线 %.2f ~ %.2f℃）",
            minWrist, maxWrist, minBase, maxBase))

        if (entries.size <= MAX_DAILY_LINES) {
            for (e in entries) {
                sb.append('\n').append(String.format(Locale.CHINA, "%s %.2f℃（基线 %.2f℃，%+.2f℃）",
                    formatDate(e.date), e.wrist / 100f, e.base / 100f, (e.wrist - e.base) / 100f))
            }
        } else {
            val last = entries[entries.size - 1]
            sb.append('\n').append(String.format(Locale.CHINA, "共 %d 天有数据 · 最近 %s：%.2f℃（基线 %.2f℃，%+.2f℃）",
                entries.size, formatDate(last.date), last.wrist / 100f, last.base / 100f, (last.wrist - last.base) / 100f))
        }
        return sb.toString()
    }

    private fun formatDate(date: Int): String {
        if (date in 19000101..29991231) {
            val month = (date / 100) % 100
            val day = date % 100
            return String.format(Locale.CHINA, "%d月%d日", month, day)
        }
        return date.toString()
    }

    private fun dayKey(timestamp: Long): Int? {
        if (timestamp <= 0L) return null
        val calendar = java.util.Calendar.getInstance()
        calendar.timeInMillis = timestamp
        return calendar.get(java.util.Calendar.YEAR) * 10000 +
            (calendar.get(java.util.Calendar.MONTH) + 1) * 100 +
            calendar.get(java.util.Calendar.DAY_OF_MONTH)
    }

    /** 把精确温度区块追加到「关于手腕温度」卡片文案末尾（可重复调用，自动替换旧区块）。 */
    private fun applyText(tips: Any, block: String?) {
        val inner = fieldValue(tips, "mDefaultTopTips") ?: return
        val content = inner.javaClass.getMethod("getContent").invoke(inner) as? TextView ?: return
        val current = content.text?.toString() ?: return
        val baseText = current.substringBefore(MARKER)
        val next = if (block == null) baseText else baseText + MARKER + "\n" + block
        if (next != current) {
            tips.javaClass.getMethod("setTipsText", CharSequence::class.java).invoke(tips, next)
        }
    }

    private fun callInt(obj: Any, method: String): Int? = try {
        obj.javaClass.getMethod(method).invoke(obj) as? Int
    } catch (_: Throwable) {
        null
    }

    private fun callLong(obj: Any, method: String): Long? = try {
        (obj.javaClass.getMethod(method).invoke(obj) as? Number)?.toLong()
    } catch (_: Throwable) {
        null
    }

    private fun fieldValue(obj: Any, name: String): Any? {
        var clazz: Class<*>? = obj.javaClass
        while (clazz != null) {
            try {
                val field = clazz.getDeclaredField(name)
                field.isAccessible = true
                return field.get(obj)
            } catch (_: NoSuchFieldException) {
                clazz = clazz.superclass
            } catch (_: Throwable) {
                return null
            }
        }
        return null
    }
}