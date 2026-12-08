# 架构设计

## 1. 目标与现状

阅见是以本地导入和离线阅读为核心的 Android 应用。当前采用 Kotlin、XML Views、Material 3、MVVM / 单向状态流、Hilt、Room 和 Preferences DataStore。项目按领域契约、基础设施、设计系统和业务功能分模块；并不是 Compose 或多进程架构。

运行环境、依赖版本以 [`gradle/libs.versions.toml`](../gradle/libs.versions.toml)、[`build-logic`](../build-logic/) 和各模块配置为准；当前项目要求 JDK 17、Android SDK 35，minSdk 26。业务能力和已知边界详见 [功能设计](features.md)。

## 2. 依赖与职责

```text
                        ┌─────────────────────┐
                        │ app: Application / │
                        │ MainActivity / 装配 │
                        └──────────┬──────────┘
                                   │
                 ┌─────────────────┼─────────────────┐
                 ▼                 ▼                 ▼
           feature:home     feature:bookshelf    feature:mine
                 └─────────────────┼─────────────────┘
                                   ▼
                    core:ui / core:designsystem
                                   │
                                   ▼
                    core:domain → core:model / common
                                   ▲
                                   │ 实现契约
                              core:data
                         ┌─────────┼──────────┐
                         ▼         ▼          ▼
                    database   datastore    reader
                         └─────── network* ───┘
```

*示意图表示职责方向，不是精确 Gradle 依赖图。`core:network` 是独立基础设施，`ReaderHttpClient` 面向未来远程能力；当前主阅读链路不依赖远程书源。精确依赖以各模块 `build.gradle.kts` 和约定插件为准。

| 模块 | 责任 | 关键入口 |
| --- | --- | --- |
| `app` | Hilt Application、手机/平板导航壳、系统栏、安全区域、Activity 装配 | [`ReaderApplication`](../app/src/main/kotlin/com/hfcypm/reader/ReaderApplication.kt)、[`MainActivity`](../app/src/main/kotlin/com/hfcypm/reader/MainActivity.kt) |
| `feature:home` | 首页、导入、详情、阅读器 | `HomeFragment`、`BookDetailActivity`、`ReaderActivity` 与对应 ViewModel |
| `feature:bookshelf` | 书架展示、拖动排序、移除与撤销 | `BookshelfFragment`、`BookshelfAdapter`、`BookshelfDragCallback` |
| `feature:mine` | 资料、统计、外观/语言、每日目标 | `MineFragment`、`MineViewModel`、`DailyGoalSheet` |
| `core:domain` | 仓库接口及用例，纯 Kotlin | [`ReaderRepositories.kt`](../core/domain/src/main/kotlin/com/hfcypm/reader/core/domain/repository/ReaderRepositories.kt)、[`ReaderUseCases.kt`](../core/domain/src/main/kotlin/com/hfcypm/reader/core/domain/usecase/ReaderUseCases.kt) |
| `core:model`、`core:common` | 领域模型、结果类型、调度器限定符 | `ReaderModels.kt`、`AppResult.kt` |
| `core:data` | 仓库实现、实体映射、种子数据、Hilt 绑定 | `DefaultLibraryRepository`、`DataModule` |
| `core:database`、`core:datastore` | 图书元数据和偏好持久化 | `ReaderDatabase`、`BookDao`、`ReaderPreferencesDataSource` |
| `core:reader` | 各格式解析、章节模型、正文索引存储 | `LocalBookParser`、`BookContentStore` |
| `core:designsystem`、`core:ui` | 语义主题、自定义导航控件、跨功能 UI 协议 | `ReaderAppearance`、`LiquidGlassTabBar`、`LanguageChangeHost`、`SkinChangeHost` |
| `core:testing` | Fake 仓库和测试样本 | `FakeLibraryRepository` |

约束：功能模块之间不直接依赖；功能模块不直接使用 `data/database/datastore/network` 实现，而通过 domain 契约获取数据。`core:common/model/domain/testing` 为纯 Kotlin 模块。构建约定见 [`build-logic/convention`](../build-logic/convention/)。

## 3. 运行时装配与导航

1. `ReaderApplication` 标注 `@HiltAndroidApp`，启动后在 IO 协程调用 `seedIfEmpty()`；种子写入有数据库事务保护，仅在表为空时发生。
2. `MainActivity` 注入 `SettingsRepository`，收集外观模式并映射到 `AppCompatDelegate`；设置布局、系统栏 insets、导航和返回键。
3. `MainTab` 定义首页、书架、我的三个稳定 route。壳按需创建 Fragment，通过 `show/hide` 保留已有实例，保存当前 Tab 到实例状态。手机使用液态玻璃底栏，`sw600dp` 使用侧边导航。
4. 首页内打开详情/阅读；书架通过回调交由 `MainActivity` 打开详情，避免书架模块依赖首页模块。详情和阅读使用 book ID Intent 传参；可选章节索引由阅读页处理。

### 跨页面外观与语言

- 外观明暗模式来自 DataStore；皮肤由 `ReaderAppearance` 使用应用私有 `SharedPreferences` 持久化；应用语言由 AppCompat 的 per-app locale 管理。三者是不同状态源，不能误认为都在 `ReaderSettings`。
- 主界面实现 `LanguageChangeHost` / `SkinChangeHost`。语言和皮肤切换可在主窗口内刷新导航与 Fragment 视图，并尝试利用截图叠层淡出过渡；保留 Fragment 实例和选中 Tab，并尝试恢复部分滚动位置（主要针对根 `NestedScrollView`，不保证所有列表位置）。窗口未测量或截图失败时可以无叠层刷新。
- 书籍详情和阅读 Activity 在创建时应用当前皮肤；阅读正文另有独立纸张背景设置。完整行为与局限见 [功能设计](features.md)。

## 4. 数据与状态流

```text
用户操作 → View / Activity / Fragment
        → ViewModel（viewModelScope、StateFlow<UiState>）
        → UseCase 或 Repository 接口
        → Hilt 注入的 core:data 实现
        → Room / DataStore / 私有文件 / 解析器
        → Flow 发射新值 → ViewModel → STARTED 状态的 UI 收集并渲染
```

- Domain 用例封装基本校验与操作，部分简单设置在 ViewModel 直接调用仓库接口，不要求所有操作都经过 UseCase。
- `LibraryRepository`、`ProfileRepository`、`SettingsRepository` 由 `DataModule` 绑定默认实现；Room 和 dispatcher 由 Hilt 提供。输入解析和文件 I/O 在 IO dispatcher 上执行。
- `HomeViewModel`、`BookshelfViewModel`、`MineViewModel` 使用 `stateIn(WhileSubscribed(5_000))`；页面通过 `repeatOnLifecycle(STARTED)` 或 `launchAndRepeatOnStarted` 收集。阅读页由 `ReaderViewModel` 聚合图书、章节、阅读设置并维护状态。
- 大正文单独存文件，Room 保存元数据和进度，避免每次查书架都加载正文。它们之间不是跨文件/数据库的原子事务，异常处理细节见 [数据与导入设计](data-import.md)。

## 5. 质量、测试与构建

- 使用 Hilt、Fake 仓库及协程测试覆盖 ViewModel/用例；Robolectric 覆盖部分页面、自定义控件与主题切换；解析器和分页分别有测试。`app/src/androidTest` 也有仪器测试代码。
- CI 在 `main`、`arena/**` 推送和指向 `main` 的 PR 执行约定插件校验、`testDebugUnitTest`、Lint、Debug APK 与 AndroidTest APK **构建**，并上传报告和 APK；工作流并未因此自动等同于在真机运行仪器测试。
- 本地依次运行 `./gradlew testDebugUnitTest`、`./gradlew :app:lintDebug`、`./gradlew :app:assembleDebug :app:assembleDebugAndroidTest`。需要 JDK 17 与 Android SDK 35。
- Debug/当前内部发行使用仓库内固定调试证书，正式分发需更换私有上传密钥。

## 6. 修改约束与风险

- 扩展数据来源时先修改 domain 契约和 Fake，再实现 data；避免让 Feature 直接访问 Room 或另一个 Feature。
- Room schema 版本为 3，已注册 1→2、2→3 迁移；变更字段须同步 migration、schema 和升级测试，不要静默破坏用户数据。
- 状态流中的 UI 状态、Room 和文件系统更新时序不同；长任务取消、界面销毁、异常清理都应测试。
- 当前不是云同步、多设备进度或完整阅读统计系统；这些属于扩展方向，不能从已有字段推断已实现。
