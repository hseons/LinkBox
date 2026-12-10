# LinkBox 构建与测试记录

## 1. 构建环境（本次实际使用）

| 项 | 值 |
| --- | --- |
| 主机 | Android 手机上的 Ubuntu 24.04（proot），aarch64 |
| JDK | OpenJDK 17.0.21（需要带 jlink/jmods 的完整 JDK；JRE 精简版会在 `compileDebugJavaWithJavac` 阶段因 `jlink` 缺失失败） |
| Gradle | 8.7（`/opt/gradle/gradle-8.7`） |
| AGP / Kotlin | 8.5.2 / 1.9.24，KSP 1.9.24-1.0.20 |
| Android SDK | platforms;android-34、build-tools;34.0.0 |
| aapt2 | Termux aarch64 aapt2 2.20-android-16.0.0_r4，经 `android.aapt2FromMavenOverride` 覆盖 |

> 说明：Google 官方 build-tools 只提供 x86_64 的 `aapt2`，在 aarch64 主机上会报
> `Exec format error`。本项目通过 `gradle.properties` 的
> `android.aapt2FromMavenOverride` 指向 arm64 版本解决，标准 x86_64 开发机不需要这一行。

## 2. 构建命令与结果

```bash
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-arm64
gradle :app:assembleDebug          # BUILD SUCCESSFUL
gradle :app:testDebugUnitTest      # BUILD SUCCESSFUL
gradle :app:assembleRelease        # BUILD SUCCESSFUL
```

产物：

| 文件 | 大小 | 说明 |
| --- | --- | --- |
| `app/build/outputs/apk/debug/app-debug.apk` | ≈16.9 MB | 调试包，debug 签名 |
| `app/build/outputs/apk/release/app-release.apk` | ≈11.1 MB | Release 包，使用本机 debug keystore 签名，可直接安装 |

v1.1 复核：`versionCode=2`、`versionName=1.1.0`，`assembleDebug` / `testDebugUnitTest` /
`assembleRelease` 均 BUILD SUCCESSFUL，磁贴服务已在清单中注册
（`com.linkbox.tile.ClipboardTileService` + `BIND_QUICK_SETTINGS_TILE`）。

### 数据库迁移 v1 → v2 校验

导出的 schema（`app/schemas/.../2.json`）与 `MIGRATION_1_2` 逐字比对一致：

- `app_settings.auto_clipboard_enabled INTEGER NOT NULL DEFAULT 0`
- `search_history(id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, keyword TEXT NOT NULL COLLATE NOCASE, created_at INTEGER NOT NULL)`
- 唯一索引 `index_search_history_keyword`

签名校验：两个包都存在 APK Signing Block（APK Signature Scheme v2），minSdk 26 设备可直接安装。

## 3. 单元测试

共 37 个用例，全部通过（`app/build/test-results/testDebugUnitTest/`）。

| 测试类 | 覆盖内容 | 用例数 |
| --- | --- | --- |
| UrlNormalizerTest | 大小写、跟踪参数、参数排序、fragment、末尾斜杠、缺省 scheme、hostOf | 7 |
| UrlExtractorTest | 分享文本取链接、多链接顺序、中文标点裁剪、去重、无链接 | 5 |
| AutoCategoryEngineTest | 域名命中、视频站、关键词加权、未知域名、子域名 | 5 |
| BackupJsonTest | 导出导入往返、空字段、非 LinkBox 文件、过高版本、缺字段、非法 JSON | 6 |
| LinkQueryTest | 标题/域名/标签搜索、收藏筛选、未读筛选、时间范围筛选、时间排序 | 8 |

## 4. 未执行的项目（需真机手动验证）

1. 系统分享面板兼容性（微信、浏览器、B 站等实际分享内容格式）。
2. 真实网页元数据解析成功率（受站点反爬与 JS 渲染影响）。
3. SAF 备份导出/恢复的完整人工流程。
4. 深色模式与不同屏幕尺寸的视觉检查。
5. 冷启动 / 热启动下重复分享的重复入库行为。

以上属于 PRD 第 8 章要求的人工测试项，代码层面已按规范实现对应逻辑，需要在安装后的真机上逐项确认。

---

## 5. v1.2.0 复核（2026-12-10）

| 项 | 结果 |
| --- | --- |
| 版本 | `versionCode = 3`、`versionName = 1.2.0` |
| 构建 | `assembleDebug` / `assembleRelease` / `testDebugUnitTest` 全部 BUILD SUCCESSFUL |
| Release APK | 11.12 MB，APK Signature Scheme v2，minSdk 26 |
| 单元测试 | 37 个全部通过（新增 `ArticleExtractorTest` 6 个） |
| 数据库 | 版本 2 → 3，`MIGRATION_2_3` 与导出的 `3.json` 逐字一致 |

### 数据库迁移 v2 → v3 校验

- `articles(link_id INTEGER NOT NULL PRIMARY KEY, title TEXT, byline TEXT, site_name TEXT,
  text TEXT NOT NULL, paragraphs INTEGER NOT NULL, units INTEGER NOT NULL,
  reading_minutes INTEGER NOT NULL, fetched_at INTEGER NOT NULL, status TEXT NOT NULL)`
  + 外键 `link_id → links(id) ON DELETE CASCADE`
- `app_settings.auto_offline_article INTEGER NOT NULL DEFAULT 0`
- `app_settings.reader_font_scale REAL NOT NULL DEFAULT 1.0`

### v1.2 需要真机验证的项目

1. 不同站点（GitHub / B 站 / 公众号 / 新闻站 / 博客）的正文提取效果与噪声剔除。
2. 阅读页字号切换后的排版与长文滚动性能。
3. 正文全文搜索的命中延迟（防抖 220 ms + LIKE 查询）。
4. 开启「保存正文」后批量保存多条链接的内存与耗时。

---

## 6. v1.4.1 复核（版本信息修复）

| 项 | 结果 |
| --- | --- |
| 版本 | `versionCode = 6`、`versionName = 1.4.1` |
| 版本来源 | UI 读 `BuildConfig.VERSION_NAME` / `VERSION_CODE`，不再硬编码 |
| 更新日志 | `docs/CHANGELOG.md` 经 Gradle `Copy` 任务进 assets，APK 内只有 `assets/CHANGELOG.md` |
| 项目地址 | `BuildConfig.GITHUB_REPO_URL` / `GITHUB_RELEASES_URL` / `GITHUB_ISSUES_URL` |
| 校验 | `aapt2 dump badging` 显示 versionName=1.4.1；`unzip -l` 确认 assets 只有 CHANGELOG.md |
