# 阅见 · Android Reader

一个按 [`hfcypm/android-play`](https://github.com/hfcypm/android-play) 架构规范搭建的原生 Android 阅读器工程。当前版本包含 **首页 / 我的** 两个主页面、离线书架、收藏、阅读统计、昵称、外观模式和每日目标。

## 技术栈

- Kotlin 2.1 · JDK 17 · Gradle 8.13 · AGP 8.9 · SDK 35（minSdk 26）
- XML Views + Material 3（不使用 Compose）
- Hilt + Kotlin Symbol Processing（KSP）
- 页面通过 XML 资源 ID 获取 View，保持与 AGP 生成代码解耦
- MVVM / 单向数据流：`StateFlow<UiState>` + `repeatOnLifecycle`
- Room（书架）+ Preferences DataStore（偏好与资料）
- OkHttp + Jsoup（为后续远程书源和正文净化预留）

## 模块架构

```text
app                        # Application、MainActivity、导航壳、签名与全局装配
build-logic/convention     # 7 个约定插件，统一 SDK / JDK / ViewBinding / Hilt / Room
core/
  common                   # 纯 Kotlin：结果类型、调度器限定符
  model                    # 纯 Kotlin：Book、Profile、Settings、MainTab
  domain                   # 纯 Kotlin：Repository 契约 + UseCase（零 Android 依赖）
  testing                  # JVM 测试规则与 Fake 仓库
  datastore                # DataStore 偏好与资料持久化
  database                 # Room 书架、DAO、数据库版本与 Schema
  network                  # OkHttp 客户端与 HTTPS 请求边界
  reader                   # 文章 HTML -> 纯文本净化，后续接入原生阅读页
  data                     # Domain 仓库实现、种子书目、Hilt 绑定
  designsystem             # 阅读器主题、明暗色、语义色与矢量图标
  ui                       # 跨 Feature 复用的 UI 基础能力
feature/
  home                     # 首页：继续阅读、分类、书单、收藏、详情 BottomSheet
  mine                     # 我的：统计、昵称、主题、每日目标
```

### 依赖规则

1. **Feature 之间互不依赖**；页面跳转与全局导航由 `app` 壳统一负责。
2. **Feature 只能依赖 `core:domain` 抽象**，不直接依赖 data / database / network / datastore。
3. `core:common`、`core:model`、`core:domain`、`core:testing` 是纯 Kotlin JVM 模块。
4. 版本统一维护在 `gradle/libs.versions.toml`；各模块不能私自配置 Maven 仓库。

## 构建与验证

环境要求：JDK 17、Android SDK 35。SDK 路径通过 `ANDROID_HOME` 或本地 `local.properties` 提供。

```bash
# 校验 build-logic 自定义插件
./gradlew :build-logic:convention:validatePlugins

# JVM 单测 + Robolectric 页面冒烟测试
./gradlew testDebugUnitTest

# Android Lint
./gradlew :app:lintDebug

# Debug APK + 插桩测试 APK
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest

# 安装
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

APK 输出：`app/build/outputs/apk/debug/app-debug.apk`。

## CI

`.github/workflows/ci.yml` 在 `main`、`arena/**` 推送及针对 `main` 的 PR 上运行：

- 自定义 Gradle 插件校验
- 全量 JVM 单测和 Robolectric 首页/我的导航冒烟测试
- Android Lint
- Debug APK 与 AndroidTest APK 构建
- 上传 APK、测试报告和 Lint 报告

签名使用仓库内的 **内测专用固定 Debug 证书**，保证不同 Runner 构建的 APK 可互相覆盖安装。它不用于应用商店发布；正式上架前请替换为私有上传密钥，不要复用该证书。

## 后续扩展

按现有约定新增模块即可：例如 `feature:reader`（阅读页）依赖 `core:domain` / `core:reader`，在 `settings.gradle.kts` 注册，并在 `app` 中装配。远程书源、搜索、阅读历史可在对应基础设施模块中实现，不需要改变首页/我的对 Domain 的依赖方式。
