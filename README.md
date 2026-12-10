# LinkBox

> 让收藏变简单，让找回变容易。

An Android-native, offline-first link inbox. Share any link into LinkBox from any app, and it fetches
the title / cover / site info, auto-categorizes it with a local rule engine, and lets you find it again
months later by a single keyword. No account, no cloud, no tracking.

![platform](https://img.shields.io/badge/platform-Android%208.0%2B-3DDC84?logo=android&logoColor=white)
![kotlin](https://img.shields.io/badge/Kotlin-1.9.24-7F52FF?logo=kotlin&logoColor=white)
![compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4)
![room](https://img.shields.io/badge/Room-SQLite-003B57)
![version](https://img.shields.io/badge/version-1.2.0-black)
![license](https://img.shields.io/badge/license-MIT-green)

---

## 这是什么

我们每天都会在微信、浏览器、B 站、GitHub 里看到值得留下的东西，然后顺手收藏，然后再也找不到。

LinkBox 只做一件事：**把「看到一个好东西」和「几个月后还能找回它」之间的路修平。**

- 在别的应用点分享 → 选 LinkBox → 剩下的它自己处理。
- 链接先落库，再去抓网页信息。抓不到也不会丢，标题回落成域名，等你来补。
- 分类是本地规则算的（域名 60 分 + 标题 25 + 描述 15，≥60 自动归类），不是 AI，不联网，不收费。
- 所有数据在一台手机的 SQLite 里。没有账号，没有同步，没有埋点。

它不追求「管理收藏」的感觉，追求的是**你几乎不用管**。

---

## 这个项目是怎么来的：由 dsh go 一口气生成

说清楚，免得误会：

**产品判断是人做的，代码是 dsh go 一次会话跑完的。**

整个过程是这样的：

1. 人写了一份完整的产品需求文档：产品定位、信息架构、四个模块的交互规范、数据库字段、
   技术选型、异常兜底、15 天开发排期、甚至「不允许用假数据冒充真实功能」这类开发约束。
2. 这份 PRD 原样交给运行在手机上的 **dsh go**（一个能在 Android 本机跑命令、装 SDK、编译 APK 的
   AI 编程环境），一句话：「帮我做吧」。
3. 接下来在同一次会话里，dsh go 自己完成了：
   - 读需求 → 拆模块 → 定数据模型与迁移策略；
   - 写下 **71 个 Kotlin 源文件、约 7400 行主代码**（Room 实体与 DAO、Repository、Compose 页面、URL 安全校验、备份格式），外加 5 个测试文件；
   - 在手机上的 proot Ubuntu 里装 Android SDK、下载 Gradle 依赖；
   - 反复编译修错，直到 `assembleDebug` / `assembleRelease` / `testDebugUnitTest` 全部通过；
   - 打包出可直接安装的 APK。
4. 第二轮会话做 v1.1：人只说了「继续开发，能不能自动读取剪贴板的内容」，
   dsh go 自己判断出 Android 10+ 的平台限制，设计出「前台自动识别 + 快捷设置磁贴」的可行方案，
   顺手加了数据库迁移、增强搜索、批量管理和更新日志。

几个值得强调的事实，因为「AI 生成的代码」经常等于玩具：

- **这不是截图级 demo。** 每个阶段都真的编译过，产物是可安装的 APK，不是只有源码的样子。
- **不是一次成型。** 中间真实失败过：aapt2 官方只有 x86_64 版本，在手机 aarch64 上跑不起来，
  于是换成 Termux 的 arm64 aapt2 并用 `aapt2FromMavenOverride` 覆盖；JDK 21 是精简版缺 `jlink`，
  于是切到完整的 JDK 17。这些坑都写进了 `docs/VERIFICATION.md`。
- **测试是真的跑过的。** 37 个 JVM 单元测试覆盖 URL 去重、分享文本解析、分类评分、
  备份 JSON 往返与非法文件拒绝、筛选排序、正文提取，全部通过。
- **迁移是核过的。** v1→v2、v2→v3 两段 `Migration` 与 Room 导出的 schema 逐字比对一致。

换句话说：PRD 是蓝图，dsh go 是那个真的把楼盖起来、还自己验了水电的施工队。
如果你也想在手机上从零做出一个能装的 App，这个仓库可以当作一个完整样本。

> 构建环境也很特别：**整套 Android 工具链跑在一台 Android 手机里**（proot Ubuntu + aarch64 SDK + arm64 aapt2）。
> 没有电脑参与。

---

## 功能

| 模块 | 能力 |
| --- | --- |
| **收集** | 系统分享面板（`ACTION_SEND` / `SEND_MULTIPLE`，冷启动与热启动都处理）、手动粘贴多条链接、主动识别剪贴板、前台自动识别 + 一键保存建议条、下拉快捷设置磁贴 |
| **解析** | `og:title` → `twitter:title` → `<title>` 三级回退；描述、封面、站点名、favicon 各自独立提取；只处理 HTML，响应体上限 3 MB |
| **分类** | 本地评分规则引擎（域名 60 / 标题关键词 25 / 描述关键词 15，≥60 自动归类），6 个默认分类，可自定义名称/图标/颜色；手动改过分类后自动规则不再覆盖 |
| **管理** | 星标、稍后阅读、已读、备注、标签（多对多）、分类、批量操作（收藏 / 稍后读 / 已读 / 移动分类 / 打标签 / 删除）、删除 5 秒撤销 |
| **离线** | 正文提取（readability 精简版：剔除导航/广告/评论，按打分选容器，保留段落）、阅读页可调字号、正文参与全文搜索、可设自动保存 |
| **找回** | 标题 / 描述 / URL / 域名 / 站点名 / 备注 / 标签 / 分类名 + **离线正文** 全字段搜索；分类、标签、收藏、已读、时间范围（今天 / 7 天 / 30 天）筛选；四种排序；搜索历史去重落库 |
| **迁移** | 导入 Chrome / Edge / Firefox / Safari 书签 HTML（文件夹可选当标签或当分类）、导出 Markdown（全部或选中项） |
| **数据** | `.linkbox` 备份（带版本号的 JSON）、合并恢复、完整恢复、事务回滚、重复 URL 跳过、SAF 选文件不申请存储权限 |
| **界面** | Material 3、暖中性色板、浅色 / 深色 / 跟随系统、标准卡片与紧凑列表两种密度、骨架屏、四类空状态、封面开关 |

---

## 剪贴板：能自动到什么程度

这是被问得最多的一个问题，答案分两半：

**前台能自动。** 打开或切回 LinkBox 时自动读一次剪贴板；应用在前台时监听剪贴板变化，
发现链接就在顶部弹一条建议（保存 / 忽略），同一条内容只提示一次。

**后台不能自动。** Android 10（API 29）起，没有窗口焦点的应用读剪贴板会拿到 `null`。
这不是没申请权限，而是系统行为：后台服务、广播、磁贴自己都读不到。任何应用都绕不过去。

所以「从任何界面一键保存」用的是另一条路：**快捷设置磁贴**。
下拉通知栏点「保存剪贴板链接」→ 拉起 LinkBox → 拿到焦点后读取 → 直接入库，不需要二次确认。

这三种入口共用一条导入链路（校验 → 规范化 → 去重 → 落库 → 后台补元数据），
任何一步失败都不会丢链接。

---

## 界面结构

```
底部导航
├── 收件箱      统计头、识别剪贴板 / 待整理、最近收集、全部链接
├── 分类        分类列表（含计数）、新建 / 编辑 / 隐藏 / 删除
├── 收藏        星标收藏、稍后阅读（Tab）
└── 设置        外观、收集（剪贴板 / 封面）、数据（备份 / 恢复）、关于（隐私说明、更新日志）

独立页面（导航栈）
├── 搜索        关键词 + 分类 / 标签 / 状态 / 时间范围筛选 + 排序 + 历史
├── 链接详情    打开 / 收藏 / 稍后读 / 已读 / 复制 / 分享 / 重新解析 / 改分类 / 标签 / 备注
├── 添加 / 编辑 多链接输入、解析预览、标题、分类、标签
├── 分类详情    分类内筛选列表
└── 批量管理    先筛选再全选，批量六种操作
```

---

## 技术栈

| 层 | 选型 |
| --- | --- |
| 语言 / UI | Kotlin 1.9.24、Jetpack Compose、Material 3 |
| 架构 | MVVM + Repository，单 `app` module 按业务分包，手写依赖容器（不引入 Hilt） |
| 数据库 | Room 2.6.1 + KSP，SQLite WAL，`version = 2` 带迁移 |
| 异步 | Coroutines / Flow / StateFlow |
| 网络 | OkHttp 4.12（自己管重定向）、Jsoup 1.17 |
| 图片 | Coil 2.6 |
| 后台 | WorkManager 2.9（元数据重试） |
| 文件 | Storage Access Framework（备份导出 / 恢复） |
| 构建 | Gradle 8.7 + AGP 8.5.2，Kotlin DSL，compileSdk 34 / minSdk 26 |

---

## 架构与数据流

```
分享 Intent ─┐
剪贴板建议  ─┼─→ UrlValidator ─→ UrlNormalizer ─→ 去重 ─→ Room（立即入库）
磁贴        ─┤                                             │
手动输入    ─┘                                             ↓
                                              WorkManager / 前台协程
                                                          ↓
                                          WebMetadataExtractor（OkHttp + Jsoup）
                                                          ↓
                                              AutoCategoryEngine（本地评分）
                                                          ↓
                                              回写标题 / 封面 / 分类（不覆盖用户改动）
                                                          ↓
                                          Flow → ViewModel → Compose
```

三条铁律：

1. **先落库，再补信息。** 网络失败只把 `metadata_status` 改成 `FAILED`，收藏本身永远在。
2. **不覆盖用户意图。** 用户改过标题或分类，自动结果只填空位，`category_locked` 一锁到底。
3. **UI 只订阅 Flow。** 页面不碰 DAO，ViewModel 不写网络解析。

---

## 目录结构

```
app/src/main/java/com/linkbox/
├── data/
│   ├── local/entity/        Link / Category / Tag / LinkTag / AppSettings / SearchHistory
│   ├── local/database/      DAO、LinkBoxDatabase（含 MIGRATION_1_2）
│   ├── repository/          LinkRepository、CategoryRepository、SettingsRepository、
│   │                        SearchHistoryRepository、ArticleRepository
│   └── backup/              BackupJson（格式）、BackupManager（导出）、RestoreManager（事务恢复）
├── domain/
│   ├── model/               LinkWithMeta、LinkFilter、TimeRange、AddLinkOutcome
│   ├── category/            AutoCategoryEngine（评分规则）、DefaultCategories
│   └── usecase/             UrlExtractor（从分享文本里抠链接）
├── network/                 UrlValidator、UrlNormalizer、NetworkClient、SafeHtmlFetcher、
│                            WebMetadataExtractor、ArticleExtractor
├── receiver/                ShareIntentParser、ClipboardReader、ClipboardMonitor、ClipboardBridge
├── tile/                    ClipboardTileService（快捷设置磁贴）
├── worker/                  MetadataWorker
├── ui/                      theme / navigation / components / home / category / favorite /
│                            search / detail / reader / editor / settings / batch / common
├── AppContainer.kt          手写依赖容器
├── LinkBoxApplication.kt    冷/热启动分享入口
└── MainActivity.kt          剪贴板上报、窗口焦点处理

app/src/test/java/com/linkbox/   31 个 JVM 单元测试
app/schemas/                     Room 导出的 1.json / 2.json
docs/                            CHANGELOG、VERIFICATION（构建与测试记录）
```

---

## 数据模型

`linkbox.db`，WAL，`version = 3`。

| 表 | 关键字段 | 说明 |
| --- | --- | --- |
| `links` | `original_url`、`normalized_url`（唯一索引）、`category_id`（FK SET NULL）、`is_favorite` / `is_read` / `read_later`、`metadata_status`、`category_locked`、时间戳 | 收藏主表，删除分类时链接不丢（SET NULL + 迁移到「其他收藏」） |
| `categories` | `name`（唯一）、`icon`、`color`、`is_default`、`is_hidden`、`sort_order` | 默认分类只初始化一次，不可真删只能隐藏 |
| `tags` | `name`（NOCASE 唯一）、`color` | 标签名不区分大小写 |
| `link_tags` | 复合主键 `(link_id, tag_id)`，FK CASCADE | 多对多 |
| `app_settings` | 主题、排序、列表密度、剪贴板开关、自动识别开关、封面开关 | 单行设置表（`id = 1`） |
| `search_history` | `keyword`（NOCASE 唯一）、`created_at` | v1.1 新增，最多 20 条 |
| `articles` | 主键 `link_id`（FK CASCADE）、`title`、`byline`、`site_name`、`text`、`paragraphs`、`units`、`reading_minutes`、`fetched_at`、`status` | v1.2 新增，一条链接一份纯文本正文，随链接级联删除 |

迁移策略：**只加不删，必须写 Migration，禁止 `fallbackToDestructiveMigration()`。**

- `MIGRATION_1_2`：新增 `app_settings.auto_clipboard_enabled` 列与 `search_history` 表。
- `MIGRATION_2_3`：新增 `articles` 表与 `app_settings.auto_offline_article` / `reader_font_scale` 两列。

两段迁移都与 Room 导出的 `2.json` / `3.json` 逐字核对一致。

---

## URL 安全（客户端也要防 SSRF）

App 会请求用户提供的任意网址，因此在抓取前逐项校验：

- 只接受 `http` / `https`，其他 scheme 一律拒绝。
- 拒绝 `localhost`、环回、私有段（10/8、172.16/12、192.168/16）、链路本地（169.254/16，含云元数据）、
  CGNAT（100.64/10）、组播与保留段、IPv6 ULA（fc00::/7）以及 IPv4-mapped 地址。
- **DNS 解析之后再校验真实 IP**，防 `evil.com → 127.0.0.1` 这类绕过。
- **每一跳重定向都重新校验**（OkHttp 关掉自动重定向，自己走循环，最多 5 跳）。
- 连接 8s / 读取 12s / 单次解析 20s 上限，响应体上限 3 MB，只处理 `text/html`。
- 备份文件读取同样限大小并做格式/版本/必填字段校验，恢复全程事务，失败回滚。

---

## 项目地址

- 仓库：<https://github.com/hseons/LinkBox>
- 发布页：<https://github.com/hseons/LinkBox/releases>
- 反馈：<https://github.com/hseons/LinkBox/issues>
- 路线图：<https://github.com/hseons/LinkBox/blob/main/docs/ROADMAP.md>

应用内「设置 → 关于」也提供这三个入口，地址来自 `BuildConfig`，不需要在 UI 里手写。

## 下载

- **直接装**：仓库里的 [`dist/LinkBox-1.2.0-release.apk`](dist/LinkBox-1.2.0-release.apk)（v2 签名，minSdk 26）。
- **Release 页**：<https://github.com/hseons/LinkBox/releases> 下有对应版本的 APK 附件。
- 想自己构建看下一节。

> 说明：仓库内的 APK 用的是本机 debug keystore 签名，便于直接安装体验；
> 正式分发请换成自己的 keystore 重新签名。

## 构建与安装

```bash
# 环境：JDK 17（需要 jlink 的完整 JDK）、Android SDK platform 34 + build-tools 34.0.0
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk
echo "sdk.dir=$ANDROID_HOME" > local.properties

./gradlew :app:assembleDebug      # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleRelease    # app/build/outputs/apk/release/app-release.apk
./gradlew :app:testDebugUnitTest  # 31 个单元测试
```

安装：`adb install -r app/build/outputs/apk/debug/app-debug.apk`

> **在手机 / ARM 机器上构建**：Google 官方 `build-tools` 的 `aapt2` 只有 x86_64 版，
> aarch64 上会报 `Exec format error`。解决办法是用 aarch64 版 aapt2 并在 `gradle.properties` 里加
> `android.aapt2FromMavenOverride=/path/to/aapt2`。完整踩坑记录见 `docs/VERIFICATION.md`。
> （使用本机构建时，Release 签名指向 debug keystore，正式发布前请换成自己的 keystore。）

---

## 测试

`app/src/test/java/com/linkbox/` 下 37 个 JVM 单元测试：

| 测试类 | 覆盖 |
| --- | --- |
| `UrlNormalizerTest` | 大小写、跟踪参数剔除、参数排序、fragment、末尾斜杠、缺省 scheme、hostOf |
| `UrlExtractorTest` | 分享文本抠链接、多链接顺序、中文标点裁剪、去重、无链接 |
| `AutoCategoryEngineTest` | 域名命中、视频站、关键词加权、未知域名、子域名 |
| `BackupJsonTest` | 导出导入往返、空字段、非 LinkBox 文件、版本过高、缺字段、非法 JSON |
| `ArticleExtractorTest` | 正文段落提取、剔除导航/广告/评论/脚本、标题回退、正文过短返回 null、阅读时间 |

需要真机人工验证的部分（PRD 第 8 章）：分享面板兼容性、真实站点解析成功率、
SAF 备份恢复流程、深色模式视觉、冷热启动重复分享。

---

## 已知限制

1. **正文依赖服务端 HTML。** 依赖 JavaScript 渲染的站点（部分 SPA）拿不到正文，标题也可能回落成域名；
   正文只保存纯文本，不保存图片与排版。
2. **后台读不了剪贴板。** Android 10+ 平台限制，见上文；用磁贴补足「任意界面一键保存」。
3. **分享来源包名拿不到。** Android 不向接收方暴露分享方 package，`source_app` 多数为空。
4. **封面只有 URL。** 图片走 Coil 缓存，不进备份，恢复后会重新加载。
5. **分类规则是硬编码表。** 暂不支持用户自定义规则（v1.3 计划）。
6. **正文不进备份。** `.linkbox` 只含链接、分类、标签；恢复后正文需要重新抓取（避免备份文件暴涨）。
7. **没有同步。** 换机靠 `.linkbox` 备份手动搬运。

---

## Roadmap

| 版本 | 重点 |
| --- | --- |
| v1.0 ✅ | 分享接收、网页解析、自动分类、搜索、备份恢复 |
| v1.1 ✅ | 前台自动识别剪贴板、快捷设置磁贴、增强搜索、批量管理升级 |
| v1.2 ✅ | 网页正文提取、离线阅读、正文全文搜索 |
| v1.3 | 封面本地缓存、自定义分类规则、可选 AI 摘要 |
| v2.0 | 可选云同步、多设备（均需用户显式开启） |

---

## 隐私

- 没有账号体系，没有后端服务器，没有统计 SDK，没有广告。
- 只在保存链接或点击「解析」时访问该链接所属站点。
- 剪贴板只在应用处于前台且用户开启开关时读取，不记录非链接文本。
- 备份文件由用户自己选择保存位置，不上传。

---

## License

MIT，见 [LICENSE](LICENSE)。可以随意使用、修改、二次分发，保留版权声明即可。

## 致谢

- 产品需求文档由项目作者（[mumuH](https://github.com/hseons)）撰写。
- 代码由 **dsh go** 在 Android 手机上一次性生成、编译、测试并打包。
- 站在 Jetpack Compose、Room、OkHttp、Jsoup、Coil、WorkManager 的肩膀上。

---

<p align="center"><sub>让收藏变简单，让找回变容易。</sub></p>
