# OppoHealthTool

一款基于 **LSPosed（libxposed）API 102** 的 Android 模块，界面采用 **Kyant0 / AndroidLiquidGlass** 的液态玻璃底栏（首页 / 功能 / 设置）。支持为 OPPO 健康「手腕温度」页面补全精确温度与基线值，并在检测到睡眠状态 / 联动免打扰后，按设定时长在 ColorOS 时钟中自动创建闹钟。

> 本项目与 OPPO / 一加 / ColorOS 官方无关，仅用于个人学习、研究与设备数据可视化。

## 功能

- **手腕温度精确显示**（作用域 `com.heytap.health`，适配 OPPO 健康 6.13.4）：
  - 在「手腕温度」的「关于手腕温度」卡片末尾追加实际绝对温度区间、每日精确温度与对应基线（精度 0.01℃）。
  - 在周 / 月 / 年图表点击数据点后的提示气泡中追加该日精确温度与基线值。
  - 支持在「功能」页开关，配置通过显式 sticky 广播实时生效。
- **定时唤醒**：单个总开关，开启后展开选择检测方案（默认方案一 · 睡眠状态；方案二 · 联动免打扰 / 睡眠模式），按设定时长通过 ColorOS 时钟创建闹钟。
- **自动检测鼾声**：单个总开关，开启后展开选择检测方案（默认方案一 · 睡眠状态；方案二 · 联动免打扰），检测到入睡后自动开启 OPPO 健康「手机监测鼾声」。
- **闹钟时长选择器**：iOS 风格双列滚轮（0–23 小时 / 0–59 分钟），默认收起为一行小条，点击展开，滑动带震动反馈。
- **主页激活状态检测**：通过 libxposed `service` 通道判断模块是否在 LSPosed 管理器中勾选启用；未启用时主页卡片显示「未激活」，启用后显示绿色「工作中」。
- **液态玻璃界面**：悬浮胶囊底栏（毛玻璃模糊与选中水滴）、Monet 蓝强调色、浅色纯白 / 深色 OLED 纯黑配色、顶部渐进模糊、卡片投影、切页横向滑动动画、按钮与开关震动反馈。

## 截图

欢迎通过 Issue 或 PR 补充截图。

## 技术栈

- Xposed API：`io.github.libxposed:api:102.0.0`（`compileOnly`）、`io.github.libxposed:service:102.0.0`（激活状态/框架服务）
- 液态玻璃 UI：`io.github.kyant0:backdrop:2.0.2` + `io.github.kyant0:shapes:1.2.1`
- Jetpack / Compose Multiplatform：`activity-compose:1.13.0`、`foundation/ui/ui-graphics:1.13.0`
- 构建：AGP 9.5.3 + Kotlin Compose 插件 2.5.0 + Gradle 9.9.3 + JDK 17/21
- `compileSdk = 37.2`，`minSdk = 29`，`targetSdk = 36`

## 目录结构

```
app/src/main/
├── AndroidManifest.xml
├── java/com/zmx/liquidxposed/
│   ├── XposedEntry.kt            # LSPosed API 102 模块入口
│   ├── WristTemperatureHook.kt   # 手腕温度页面 / 图表提示框 Hook
│   ├── SleepWakeHook.kt          # 睡眠状态 / 睡眠模式联动免打扰 Hook
│   ├── ClockAlarmBridge.kt       # 跨进程调用时钟 Provider 创建闹钟
│   ├── ClockAlarmHook.kt         # 时钟进程 Hook，写入并调度闹钟
│   ├── ModuleState.kt            # 模块 App → 目标进程的开关状态广播通道
│   ├── ModuleActivation.kt       # libxposed service 激活状态
│   ├── App.kt                    # 注册 XposedServiceHelper 监听
│   ├── AppPrefs.kt               # 本地配置键
│   ├── DemoTarget.kt             # 自带的无副作用示例 Hook 目标
│   ├── MainActivity.kt
│   └── ui/
│       ├── AppRoot.kt            # 主题 + backdrop + 三页切换 + 底栏
│       ├── HomeScreen.kt         # 首页（工作中状态卡、模块信息）
│       ├── FeatureScreen.kt      # 功能页（功能开关、定时唤醒模式、时长选择器）
│       ├── SettingsScreen.kt     # 设置页（调试日志、示例 Hook）
│       ├── GlassCard.kt / LiquidBackground.kt / Theme.kt / UiKit.kt / TabIcons.kt
│       └── liquid/               # 移植自上游 AndroidLiquidGlass 的底栏组件
└── resources/META-INF/xposed/
    ├── java_init.list            # com.zmx.liquidxposed.XposedEntry
    ├── module.prop               # minApiVersion=102 targetApiVersion=102
    └── scope.list                # com.heytap.health / com.coloros.alarmclock
```

## 构建

环境要求：JDK 17+（推荐 JDK 21）、Android SDK（compileSdk 37.2 / build-tools 37.0.0）、Gradle 9.9.3。

1. 克隆仓库并创建 `local.properties`（或设置 `ANDROID_HOME`）：
   ```properties
   sdk.dir=/path/to/Android/Sdk
   ```
2. 如需签名发布包，在仓库根目录创建 `keystore.properties`（未提供时 `assembleRelease` 产物为未签名 APK）：
   ```properties
   storeFile=your-release.jks
   storePassword=******
   keyAlias=your-alias
   keyPassword=******
   ```
3. 构建：
   ```bash
   gradle assembleRelease
   # 或
   ./gradlew assembleRelease
   ```
   产物位于 `app/build/outputs/apk/release/app-release.apk`。

## 安装与使用

1. 安装 APK（需要已安装并启用 LSPosed，支持 libxposed API 102）。
2. 在 LSPosed 管理器中启用 **OppoHealthTool**，作用域勾选「OPPO 健康」（`com.heytap.health`）和「时钟」（`com.coloros.alarmclock`）。
3. 打开 OPPO 健康的「手腕温度」页面即可看到精确温度；可在模块「功能」页开关「手腕温度显示」「定时唤醒」「定时唤醒方案2」，开关实时生效。
4. 「定时唤醒方案2」需要在 OPPO 健康中打开 睡眠 → 作息习惯与提醒 → 联动手机免打扰；更新模块后若时钟进程未重启，请先强行停止一次「时钟」再测试。
5. 若需排查注入日志，在模块「设置」页开启「调试日志」，然后用 `adb logcat -s OppoHealthTool` 查看。

## 说明与限制

- 手腕温度与睡眠 Hook 针对 **OPPO 健康 6.13.2**、闹钟 Hook 针对 **ColorOS 时钟 14.4.2** 的类名/字段实现，其他版本可能失效，欢迎提交 Issue 适配。
- 关闭「手腕温度显示」后，已打开的页面需要退出重进（或重新点击图表）才会刷新为原始界面。
- 模块包名保持 `com.zmx.liquidxposed`，与早期版本可直接覆盖升级。
- 仓库不包含签名密钥、`local.properties` 及构建产物。

## 开源协议

本项目基于 [Apache License 2.0](LICENSE) 开源。

底栏组件与部分界面效果移植自 [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)（Apache-2.0），详见 [NOTICE](NOTICE)。
