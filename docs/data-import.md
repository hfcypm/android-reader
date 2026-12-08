# 数据与本地导入详细设计

## 1. 数据边界

| 对象 | 所在位置 | 主要字段 / 作用 |
| --- | --- | --- |
| `Book` | `core:model` | `id`、标题、作者、简介、分类、封面色、进度、收藏、格式、路径、章节数、字数、上次章节和书架排序 |
| `BookEntity` | Room 的 `books` 表 | 上述元数据及 `sortOrder` / `shelfOrder`；`id` 是主键，当前数据库版本 3 |
| `BookChapter` | 规范化章节 JSON | `index`、`title`、`content`，序列化后交给阅读器 |
| `ReaderSettings` / `ReaderProfile` | Preferences DataStore | 应用明暗、字号、页面主题、翻页模式、昵称、签名、每日目标 |
| `ReaderSkin` | `reader_appearance` SharedPreferences | 存储枚举名称；未知值回退经典 |
| 应用语言 | AppCompat per-app locales | 跟随系统/指定语言；不在上面的 DataStore 中 |

`BookDao.observeBooks()` 只返回 `isInBookshelf = 1`，排序为 `shelfOrder ASC, importedAt DESC, sortOrder ASC`。`observeBook(id)` 可以读取未入架的详情。`isLocal` 依据 `localPath` 是否为空；`isFinished` 为进度 ≥100。

## 2. 本地文件布局

```text
<filesDir>/imports/<local_UUID>/source.<extension>  # 复制的原文件
<filesDir>/book_content/<bookId>.json               # ChapterEnvelope(chapters)
<filesDir>/book_content/<bookId>.json.tmp           # 写入时的临时文件
应用私有数据库 reader.db                             # books 元数据
Preferences DataStore: reader_preferences          # 偏好/资料
```

`BookContentStore.save` 先写临时文件，再尝试重命名；失败时复制覆盖并删除临时文件。读取时容忍未知 JSON 字段，读取/解码失败或章节为空返回 null。文件与 Room 的写入没有统一事务；此策略提升写入完整性但不提供跨存储原子性。

DataStore 中的主要键为 `theme_mode`、`daily_goal`、`nickname`、`motto`、`reader_font_size`、`reader_page_theme`、`reader_page_mode`。默认字号 18 并限制为 15–28；默认目标 30；背景默认纸张、翻页默认仿真。`ThemeMode` 默认 SYSTEM；页面主题和翻页模式解析失败有默认回退，`theme_mode` 当前直接 `valueOf`，无效枚举值是需要关注的兼容风险。

## 3. 导入时序

```text
HomeFragment / OpenDocument → HomeViewModel.importBook(uri, 展示名)
  → ImportBookUseCase → DefaultLibraryRepository.importBook（IO）
  → 查询 provider 展示名 / MIME，检查扩展名
  → 复制输入流到 imports/<id>/source.*，发射进度
  → LocalBookParser 按扩展名解析 → ParsedBook / BookChapter[]
  → BookContentStore.save(id, chapters)
  → BookDao.upsert(未入架 BookEntity)
  → Success(Book) → UI 预览 → 加入书架或显式丢弃
```

- 文件名没有扩展名时尝试从 MIME 推断；选择器允许通用 MIME，但仓库仍会验证格式。访问使用系统文档 URI 和 `ContentResolver`，原始数据复制至应用私有目录，后续阅读以复制件为基础。
- 进度阶段：准备 3%、复制大致 5–40%、解析映射为 42–85%、建立索引 90%、成功 100%；provider 未提供大小时复制百分比是粗略估算。
- 字数由规范化章节内容统计；`ParsedBook.totalMinutes = max(wordCount / 350, 1)`，是估值。封面色由标题生成，不保证存在原书封面图。
- 导入结果先写 `isInBookshelf=false`，不出现在普通书架列表；添加书架时事务内计算末尾排序并更新入架标志。
- `discardImport` 只删除未入架记录，并清理正文及其复制目录；普通移出书架只更新标志。重新加入可复用内容。
- 解析错误、其他异常以及协程取消会清理已复制文件、目录和索引；取消异常继续抛出。复制/索引/数据库并非单一原子事务，进程被强制终止等极端情况不能保证自动回收所有孤儿文件。

## 4. 格式与限制

| 格式/扩展名 | 当前解析方向 | 边界 |
| --- | --- | --- |
| TXT/TEXT/LOG | 解码并识别章节 | 文本编码和章节识别存在启发式规则 |
| Markdown | 标题拆章、简化链接/图片 | 不追求 Markdown 原始版式 |
| EPUB | 读取 container、OPF 元数据、manifest/spine、抽取正文 | 无可读章节时报错，DRM 内容不保证支持 |
| PDF | PDFBox 分页提取文字 | 加密文档和无可提取文字的扫描件报错；没有 OCR |
| MOBI/PRC/AZW/AZW3 | 解析支持的 PalmDOC 内容 | HUFF/CDIC 和其他不支持的压缩返回明确错误；不承诺 DRM |
| FB2、HTML/XHTML、DOCX、ODT、RTF | 解析相应正文并规范化为章节 | 原样式/复杂媒体不保证完整保留 |

具体编码、标签、解析和测试应以 [`LocalBookParser.kt`](../core/reader/src/main/kotlin/com/hfcypm/reader/core/reader/LocalBookParser.kt)、`BookTextUtils.kt` 和 `core/reader/src/test` 为准。

## 5. 读取、恢复与迁移

1. 根据书 ID 查 Room；不存在返回 `BOOK_NOT_FOUND`。
2. 优先加载章节 JSON；缺失或损坏且原始本地文件存在时尝试重新解析并写入索引；失败则返回 `CONTENT_MISSING`。
3. 非本地内置图书生成包含摘要的单章导读。
4. 阅读器更新进度和章节；Room 保存整书百分比及 `lastReadChapter`，不保存页码或字符 offset。
5. Room 注册 `1→2` 增加本地导入相关字段，`2→3` 增加 `shelfOrder` 并从 `sortOrder` 初始化。

## 6. 安全及演进关注点

- 私有目录提供 Android 沙箱隔离，不等于加密、DRM 解密或云备份。删除应用/清除数据可能导致本地数据丢失，备份行为取决于 Android 系统配置。
- 导入并解析外部文件属于不可信输入边界；修改压缩包/XML/PDF 解析时应考虑大文件、资源消耗和恶意内容，新增格式要补损坏和边界测试。
- `ReaderHttpClient` 是未来远程能力的最小 HTTP 封装，允许 HTTPS 和 loopback 测试地址；当前无完整远程书源、安全策略或登录。
- 若需要强一致性、断点恢复、去重、进度跨设备同步或实际阅读时长，应设计额外的数据模型与迁移，不要直接复用估算字段。
