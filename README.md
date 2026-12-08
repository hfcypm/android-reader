# 阅见 · Android Reader

一个按 [`hfcypm/android-play`](https://github.com/hfcypm/android-play) 架构规范搭建的原生 Android 阅读器工程。当前版本包含 **首页 / 书架 / 我的** 三个主页面、本地电子书导入、离线书架、拖动排序、原生阅读器、收藏、阅读统计、昵称、外观模式和每日目标。

## 技术栈

- Kotlin 2.1 · JDK 17 · Gradle 8.13 · AGP 8.9 · SDK 35（minSdk 26）
- XML Views + Material 3（不使用 Compose）
- Hilt + Kotlin Symbol Processing（KSP）
- 页面通过 XML 资源 ID 获取 View，保持与 AGP 生成代码解耦
- MVVM / 单向数据流：`StateFlow<UiState>` + `repeatOnLifecycle`
- Room（书架）+ Preferences DataStore（偏好与资料）
- OkHttp + Jsoup（HTML/EPUB 解析与后续远程书源）
- Storage Access Framework + PDFBox-Android（系统文件选择与本地文档导入）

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
  reader                   # TXT/EPUB/PDF/MOBI/FB2/HTML/DOCX/RTF 解析、章节索引与正文存储
  data                     # Domain 仓库实现、种子书目、Hilt 绑定
  designsystem             # 阅读器主题、明暗色、语义色与矢量图标
  ui                       # 跨 Feature 复用的 UI 基础能力
feature/
  home                     # 首页、本地导入、书籍详情、目录与沉浸式阅读器
  bookshelf                # 三列书架卡片、长按拖动排序与移出书架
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

## 本地导入与阅读

首页提供本地导入入口，通过 Android 系统文件选择器读取文档，不需要存储权限，也不依赖网络。导入过程中展示复制、解析、建立索引等阶段进度；解析完成后可选择加入书架，并进入书籍详情。

当前解析支持：

- TXT（UTF-8/UTF-16 BOM、GB18030 回退与章节识别）
- EPUB（OPF 元数据、Spine 顺序与章节标题）
- PDF（按页提取文本，扫描件会给出明确提示）
- MOBI/PRC/AZW/AZW3（无 DRM 的 PalmDOC 内容；HUFF/CDIC 压缩会提示转换）
- FB2、HTML/XHTML、Markdown、DOCX、ODT、RTF

原始文件复制到应用私有目录，规范化章节以 JSON 索引保存；Room 只保存书架元数据。阅读器支持目录跳转、阅读进度、章节前后切换、字号调节、纸张/护眼/夜间背景和沉浸式控制栏。

书架采用三列卡片布局，展示阅读进度与章节位置；长按图书可拖动排序，拖至底部删除区或使用编辑态删除按钮即可移出书架，顺序通过 Room 持久化。阅读器提供仿真卷页、覆盖、滑动、滚动和无动画五种翻页模式，其中仿真模式以曲面网格模拟纸张绕圆柱卷起，呈现正反面、圆柱明暗、卷边高光、柔和投影与双向翻页；点击页面中央可隐藏/恢复标题栏和底部栏，实现沉浸阅读。主页 Tab 切换参照 [`hfcypm/android-play`](https://github.com/hfcypm/android-play) 的导航壳：配置化 Tab、懒加载 Fragment、`show/hide` 事务保留各页状态，并适配其 Liquid Glass 弹簧液滴底栏、实时背景折射、触摸拖动与明暗色主题。内置示例书目提供导读正文，导入书籍则展示完整解析内容。

## 后续扩展

按现有约定新增模块即可。远程书源、搜索、阅读历史可在对应基础设施模块中实现，不需要改变首页/我的对 Domain 的依赖方式。


“我的”页面支持跟随系统、简体中文和 English 切换，以及经典与六套节日主题，以及森绿、海蓝、暖棕配色。配色与系统／浅色／深色外观模式独立，阅读器正文背景仍可单独设置；书籍正文及导入文件元数据不会被翻译。
