# 阅读器详细设计

## 1. 职责与入口

阅读器位于 `feature:home`，不是独立 Feature 模块。`BookDetailActivity` 和首页通过 Intent 传入 `EXTRA_BOOK_ID`；目录入口可额外传入 `EXTRA_CHAPTER_INDEX`。`ReaderActivity` 控制界面、翻页和生命周期，`ReaderViewModel` 负责状态、位置与设置；持久化和格式解析由 domain / data / reader 模块处理。

```text
ReaderActivity → ReaderViewModel → ObserveBook / LoadBookChapters / UpdateReadingProgress
     │                                       ↓
     │                               LibraryRepository → Room + 正文 JSON
     ├→ ReaderPaginator / ReaderPageRenderer → PageTurnView / PageCurlRenderer
     └→ 滚动容器 + TextView                 SettingsRepository → DataStore
```

`ReaderUiState` 包含图书、章节列表、当前章节索引、加载/错误、字号、背景及翻页模式。ViewModel 分别收集图书和设置并异步请求章节；根据已保存的章节初始化，结果到达时限制索引范围。Activity 在 STARTED 状态收集并渲染，待章节可用后消费外部指定章节。

## 2. 章节与布局

- 章节统一表示为 `BookChapter(index, title, content)`，不需要 UI 理解 EPUB/PDF 等原格式。数据层优先加载已保存索引，必要时从复制的原书重新解析；缺失/失败向 UI 返回错误。
- 滚动模式显示当前章节的完整文本，由滚动容器报告章内比例；其余四种模式使用自定义 `PageTurnView`。
- `ReaderPaginator` 依据视口宽高、字号、屏幕密度、内边距和首屏章节标题高度，以 `StaticLayout` 按可显示行切分当前章节，生成页索引与页总数。空内容使用占位文案。
- 分页与滚动正文在宽屏上将内容列限制为约 640dp 并居中；窗口尺寸、章节、字号或正文主题改变时重新生成页；同章重排时尽量按原页比例映射到新页。滚动与分页互切时使用最近章内比例，避免每次回到章首，但不保证字符级准确。
- 同一章节目录列表支持当前项高亮并定位；选择某章后进入该章。分页模式的有效拖动或点击在章尾/章首可请求相邻章，前进进入下一章首页、后退进入上一章末页；章节按钮和进度拖动的目标为章首。

## 3. 翻页交互

| 模式 | 组件 / 行为 |
| --- | --- |
| 仿真 `SIMULATION` | `PageTurnView` 与 `PageCurlRenderer` 按手势位移和纸张角点绘制网格卷页、纸面明暗及投影；提前缓存相邻页，揭露页不在绘制时做模糊 |
| 覆盖 `COVER` | 下一页覆盖/揭开式切换 |
| 滑动 `SLIDE` | 页面横向滑动 |
| 滚动 `SCROLL` | 不分页，使用垂直滚动正文 |
| 无动画 `NONE` | 分页但直接切换 |

分页视图处理触摸滑动、左右区域点击、中心点击和动画；中央点击切换阅读控件。控件在交互结束后按计划隐藏；字体、主题或翻页设置面板打开时暂停自动隐藏，关闭后恢复计时。翻页选项可横向滚动以适应窄屏或较长译文。阅读页支持字号、三种背景和模式切换；其正文主题与全局明暗及皮肤分别存储。

## 4. 进度算法及恢复

假设当前章索引 `i`（从零开始）、章节数 `n`、章内比例 `f ∈ [0,1]`：

```text
整书百分比 = round((i + f) / n × 100)，限制到 0–100
```

分页模式 `f = pageIndex / (pageCount - 1)`，单页为 0；滚动模式按滚动距离与可滚动高度之比计算，无可滚动距离时为 1。各章节权重相同，不按字数或阅读时长加权。切章会触发保存，Activity `onStop` 再保存当前内存位置；写入图书的 `progress` 和 `lastReadChapter`。

恢复时以记录的章节和整书百分比推算章内比例，再映射到当前布局下的页或滚动位置；整数百分比、单页和不同章节长度会造成近似偏差。进度滑块选择后按章节数量计算目标章节，跳转该章**首页**，不是精确跳转对应字符。因此不能将其用作精确书签，也不应把 `progress=100` 当作真实计时证据。

## 5. 配置与 UI 状态

| 设置 | 默认值 | 更新方式 |
| --- | --- | --- |
| 字号 | 18sp，限制 15–28 | 设置面板滑块/操作 → `SettingsRepository` → DataStore → 重新渲染 |
| 纸张背景 | `PAPER` | 纸张、护眼、夜间；DataStore 持久化 |
| 翻页模式 | `SIMULATION` | 五选一，DataStore 持久化 |

每项设置由 Flow 回流到页面；阅读背景与应用 skin、系统深浅模式不绑定。窗口尺寸、系统字号、复杂脚本及主题切换均可能影响分页或文本布局，应在真实设备上验证。

## 6. 异常、限制与测试

- 图书不存在、正文索引和原件不可恢复、解析失败等通过数据层错误进入阅读器错误状态；正常章节内容为空使用占位文案。
- 大章节会整体建立文本布局，复杂文档及大文件可能带来内存和响应时间压力；当前不是流式分页或按需章节解析架构。
- 有分页、手势、ViewModel 和目录 adapter 等自动测试，如 `ReaderPaginatorTest`、`PageTurnViewTest`、`ChapterAdapterTest`；它们不能替代各设备的视觉、触控和性能验证。
- 推荐回归矩阵：五种模式 × 三种背景，首/末章双向切换、目录高亮、滑块边界、单页/空章、字号和旋转后位置、重新启动恢复、中英及大字体。录制或真机观察皮肤与语言切换过渡，避免仅凭 Robolectric 断言无闪屏。
