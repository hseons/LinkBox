# LinkBox

> 让收藏变简单，让找回变容易。

An Android-native, offline-first link inbox. Share any link into LinkBox from any app, it fetches the
title / cover / site info, auto-categorizes with a local rule engine, can keep the article for offline
reading, and lets you find it again months later by a single keyword. No account, no cloud, no tracking.

![platform](https://img.shields.io/badge/platform-Android%208.0%2B-3DDC84?logo=android&logoColor=white)
![kotlin](https://img.shields.io/badge/Kotlin-1.9.24-7F52FF?logo=kotlin&logoColor=white)
![compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4)
![room](https://img.shields.io/badge/Room-SQLite-003B57)
![version](https://img.shields.io/badge/version-1.5.1-black)
![tests](https://img.shields.io/badge/unit%20tests-65%20passed-brightgreen)
![license](https://img.shields.io/badge/license-MIT-green)

---

## 这是什么

我们每天都会在微信、浏览器、B 站、GitHub 里看到值得留下的东西，然后顺手收藏，然后再也找不到。

LinkBox 只做一件事：**把「看到一个好东西」和「几个月后还能找回它」之间的路修平。**

- 在别的应用点分享 → 选 LinkBox → 剩下的它自己处理。
- 链接先落库，再去抓网页信息。抓不到也不会丢，标题回落成域名，等你来补。
- 分类是本地规则算的（域名 60 分 + 标题 25 + 描述 15），也能自己写规则，不联网、不收费。
- 所有数据在一台手机的 SQLite 里。没有账号，没有同步，没有埋点。

它不追求「管理收藏」的感觉，追求的是**你几乎不用管**。

---

## 项目地址

- 仓库：<https://github.com/hseons/LinkBox>
- 发布页：<https://github.com/hseons/LinkBox/releases>
- 反馈：<https://github.com/hseons/LinkBox/issues>
- 路线图：[docs/ROADMAP.md](docs/ROADMAP.md)

应用内「设置 → 关于」也提供这三个入口；版本号、更新日志、项目地址都由构建配置驱动
（`BuildConfig.VERSION_NAME`、`docs/CHANGELOG.md` 打包进 assets），不靠手写。

---

## 当前版本 v1.5.1

- **v1.5.1**：修掉「复制链接总提示目标地址位于本地网络」——保存链接不再做 DNS 校验，
  抓取时才拦私网；`198.18.0.0/15`（代理 fake-ip 常用段）不再当作内网。
- **v1.5**：批量导出选中项为 Markdown、书签导入可选「文件夹当标签 / 当分类」、路线图文档化。
- **v1.4**：导入浏览器书签、导出 Markdown、可选 AI 摘要（自带 OpenAI 兼容接口）。
- **v1.4.1**：应用内版本号、更新日志、项目地址统一走构建配置，不再硬编码。

完整历史见 [docs/CHANGELOG.md](docs/CHANGELOG.md)。

---

## 功能

| 模块 | 能力 |
| --- | --- |
| **收集** | 系统分享（`ACTION_SEND` / `SEND_MULTIPLE`，冷启动与热启动）、手动粘贴多条链接、主动识别剪贴板、前台自动识别 + 一键保存建议条、下拉快捷设置磁贴 |
| **解析** | `og:title` → `twitter:title` → `<title>` 三级回退；描述、封面、站点名、favicon 各自独立提取；只处理 HTML，响应体上限 3 MB |
| **分类** | 内置评分规则（域名 60 / 标题 25 / 描述 15，≥60 自动归类）+ **用户自定义规则**（域名 200 / 标题 120 / 描述 90，优先于内置）；6 个默认分类可改名称/图标/颜色；手动改过分类后锁定不被覆盖；支持「按规则重新整理」 |
| **封面** | 列表与详情优先读本地缓存文件；可手动「缓存封面」或保存时自动缓存；设置里查看占用并一键清理 |
| **离线** | 正文提取（readability 精简版：剔除导航/广告/评论，按打分选容器，保留段落）、阅读页字号可调、正文参与全文搜索、可设自动保存 |
| **管理** | 星标、稍后阅读、已读、备注、标签（多对多）、分类、批量操作（收藏 / 稍后读 / 已读 / 移动分类 / 打标签 / 导出 / 删除）、删除 5 秒撤销 |
| **找回** | 标题 / 描述 / URL / 域名 / 站点名 / 备注 / 标签 / 分类名 + **离线正文** 搜索；分类、标签、收藏、已读、时间范围（今天 / 7 天 / 30 天）筛选；四种排序；搜索历史去重落库 |
| **迁移** | 导入 Chrome / Edge / Firefox / Safari 书签 HTML（文件夹可选当标签或当分类）、导出 Markdown（全部或选中项） |
| **数据** | `.linkbox` 备份（带版本号的 JSON）、合并恢复、完整恢复、事务回滚、重复 URL 跳过、SAF 选文件不申请存储权限 |
| **可选 AI** | 自带 OpenAI 兼容接口（地址 / 模型 / Key），详情页生成 3 条要点存本机，可删除；未配置时不参与任何流程 |
| **界面** | Material 3、暖中性色板、浅色 / 深色 / 跟随系统、标准卡片与紧凑列表、骨架屏、四类空状态、封面开关 |

---

## 剪贴板：能自动到什么程度

**前台能自动。** 打开或切回 LinkBox 时自动读一次剪贴板；应用在前台时监听剪贴板变化，
发现链接就弹建议条（保存 / 忽略），同一条内容只提示一次。

**后台不能自动。** Android 10（API 29）起，没有窗口焦点的应用读剪贴板会拿到 `null`。
这不是权限问题，任何应用都绕不过去。

所以「从任何界面一键保存」用的是**快捷设置磁贴**：下拉面板点一下 → 拉起 LinkBox → 拿到焦点后读取 → 直接入库。

---

## 界面结构

```
底部导航
├── 收件箱      统计头、识别剪贴板 / 待整理、最近收集、全部链接
├── 分类        分类列表（含计数）、新建 / 编辑 / 隐藏 / 删除
├── 收藏        星标收藏、稍后阅读
└── 设置        外观、收集、分类规则、离线阅读、数据（备份/恢复/导入/导出）、AI 摘要、关于

独立页面
├── 搜索        关键词 + 分类/标签/状态/时间范围 + 排序 + 历史
├── 链接详情    打开 / 收藏 / 稍后读 / 已读 / 复制 / 分享 / 重新解析 / 缓存封面 / AI 摘要
├── 离线阅读    正文排版、字号调节、重新抓取、删除正文
├── 添加 / 编辑 多链接输入、解析预览、标题、分类、标签
├── 分类详情    分类内筛选列表
├── 分类规则    域名 / 标题关键词 / 描述关键词 → 指定分类
└── 批量管理    先按状态筛选再全选，批量七种操作
```

---

## 技术栈

| 层 | 选型 |
| --- | --- |
| 语言 / UI | Kotlin 1.9.24、Jetpack Compose、Material 3 |
| 架构 | MVVM + Repository，单 `app` module 按业务分包，手写依赖容器（不引入 Hilt） |
| 数据库 | Room 2.6.1 + KSP，SQLite WAL，`version = 5`，四段迁移 |
| 异步 | Coroutines / Flow / StateFlow |
| 网络 | OkHttp 4.12（自管重定向 + 自定义 DNS 过滤）、Jsoup 1.17 |
| 图片 | Coil 2.6（本地封面文件优先） |
| 后台 | WorkManager 2.9（元数据重试） |
| 文件 | Storage Access Framework（备份、书签导入、Markdown 导出） |
| 构建 | Gradle 8.7 + AGP 8.5.2，Kotlin DSL，compileSdk 34 / minSdk 26 |

---

## 架构与数据流

```
分享 Intent ─┐
剪贴板建议  ─┼─→ 格式校验 ─→ 规范化 ─→ 去重 ─→ Room（立即入库）
磁贴        ─┤                                    │
手动输入    ─┘                                    ↓
                                     WorkManager / 前台协程
                                                  ↓
                                  DNS + 私网校验 → SafeHtmlFetcher（OkHttp）
                                                  ↓
                        ┌─────────────────────────┴───────────────┐
                        ↓                                         ↓
             WebMetadataExtractor                      ArticleExtractor（正文）
                        ↓                                         ↓
              AutoCategoryEngine（用户规则 → 内置规则）      离线阅读页
                        ↓
              回写标题 / 封面 / 分类（不覆盖用户改动）
                        ↓
              Flow → ViewModel → Compose
```

三条铁律：

1. **先落库，再补信息。** 网络失败只把 `metadata_status` 改成 `FAILED`，收藏本身永远在。
2. **不覆盖用户意图。** 用户改过标题或分类，自动结果只填空位，`category_locked` 一锁到底。
3. **保存不联网。** 入库只校验格式；DNS 与私网校验只在真正抓取时做（见下一节）。

---

## URL 安全（两层校验）

保存和抓取是两件事，校验也分两层：

**保存层（不联网）**：只校验协议（http / https）与域名格式，拒绝 `localhost`、`.local`、`.internal` 等。
断网、DNS 被劫持、开着代理都能正常收藏。

**抓取层（联网前）**：

- 拒绝环回、私有段（10/8、172.16/12、192.168/16）、链路本地（169.254/16，含云元数据）、
  CGNAT（100.64/10）、组播与保留段、IPv6 ULA（fc00::/7）与 IPv4-mapped 地址。
- DNS 解析后校验真实 IP；**多 A 记录中只有「全部地址都是内网」才拒绝**。
- 每一跳重定向都重新校验（OkHttp 关掉自动重定向，自己走循环，最多 5 跳）。
- OkHttp 侧再挂一层自定义 `Dns`，连接阶段二次过滤私有地址（防 DNS rebinding）。
- 连接 8s / 读取 12s / 单次解析 20s 上限，响应体 3 MB，封面 4 MB，只处理 `text/html`。
- `198.18.0.0/15` **不拦**：它是 Clash / Surge fake-ip 的常用段，既不是本机也不是局域网，
  拦掉会让开代理的用户所有链接都存不进去（v1.5.1 修复）。

---

## 数据模型

`linkbox.db`，WAL，`version = 5`。

| 表 | 关键字段 | 说明 |
| --- | --- | --- |
| `links` | `original_url`、`normalized_url`（唯一）、`category_id`（FK SET NULL）、`is_favorite` / `is_read` / `read_later`、`metadata_status`、`category_locked`、`cover_path`、`ai_summary` | 收藏主表 |
| `categories` | `name`（唯一）、`icon`、`color`、`is_default`、`is_hidden`、`sort_order` | 默认分类只初始化一次，不可真删 |
| `tags` | `name`（NOCASE 唯一）、`color` | 标签名不区分大小写 |
| `link_tags` | 复合主键 `(link_id, tag_id)`，FK CASCADE | 多对多 |
| `app_settings` | 主题、排序、密度、剪贴板、自动识别、封面、自动正文、字号、AI 三列 | 单行设置表 |
| `search_history` | `keyword`（NOCASE 唯一）、`created_at` | 最多 20 条 |
| `articles` | 主键 `link_id`（FK CASCADE）、`text`、`paragraphs`、`units`、`reading_minutes` | 离线正文（纯文本） |
| `category_rules` | `category_id`（FK CASCADE）、`domain`、`title_keywords`、`desc_keywords`、`enabled` | 用户自定义规则 |

迁移：`MIGRATION_1_2` → `2_3` → `3_4` → `4_5`，每段都与 Room 导出的 `app/schemas/*.json` 逐字核对。
**只加不删，禁止 `fallbackToDestructiveMigration()`。**

---

## 构建与安装

```bash
export JAVA_HOME=/path/to/jdk-17      # 需要带 jlink 的完整 JDK
export ANDROID_HOME=/path/to/android-sdk
echo "sdk.dir=$ANDROID_HOME" > local.properties

./gradlew :app:assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleRelease        # app/build/outputs/apk/release/app-release.apk
./gradlew :app:testDebugUnitTest      # 65 个单元测试
```

> **在手机 / ARM 机器上构建**：官方 build-tools 的 `aapt2` 只有 x86_64，aarch64 会报 `Exec format error`。
> 用 aarch64 版 aapt2 并在 `gradle.properties`（或 `~/.gradle/gradle.properties`）里加
> `android.aapt2FromMavenOverride=/path/to/aapt2`。踩坑记录见 [docs/VERIFICATION.md](docs/VERIFICATION.md)。

## 下载

- 最新安装包：仓库 [`dist/`](dist/) 下的 APK。
- 历史版本：<https://github.com/hseons/LinkBox/releases>
- 仓库内 APK 用本机 debug keystore 签名，便于直接安装体验；正式分发请自行重签。

---

## 测试

`app/src/test/java/com/linkbox/` 下 65 个 JVM 单元测试：

| 测试类 | 覆盖 | 用例 |
| --- | --- | --- |
| `UrlNormalizerTest` | 大小写、跟踪参数、参数排序、fragment、末尾斜杠、hostOf | 7 |
| `UrlExtractorTest` | 分享文本抠链接、多链接顺序、中文标点、去重 | 5 |
| `UrlValidatorTest` | 格式校验、协议白名单、本机域名、fake-ip 放行、私网/回环/ULA 拦截 | 8 |
| `AutoCategoryEngineTest` | 域名命中、关键词加权、子域名、未知域名 | 5 |
| `CategoryRuleTest` | 用户规则优先、关键词命中、停用规则、逗号解析 | 7 |
| `BackupJsonTest` | 导出导入往返、空字段、非法文件、版本过高 | 6 |
| `ArticleExtractorTest` | 正文段落、噪声剔除、标题回退、过短返回 null | 6 |
| `BookmarkImporterTest` | 书签解析、文件夹归属、去重、非 http 过滤 | 6 |
| `MarkdownExporterTest` | 分类分组、标签/备注/星标输出、空列表 | 4 |
| `AiSummaryServiceTest` | 接口地址补全、配置完整性 | 3 |
| `LinkQueryTest` | 搜索、收藏/未读/时间范围筛选、排序 | 8 |

需要真机人工验证：分享面板兼容性、真实站点解析率、SAF 备份/导入/导出流程、深色模式视觉、冷热启动重复分享。

---

## 已知限制

1. **正文依赖服务端 HTML。** 依赖 JS 渲染的站点拿不到正文，标题可能回落成域名；正文只存纯文本，不含图片排版。
2. **后台读不了剪贴板。** Android 10+ 平台限制，用磁贴补足「任意界面一键保存」。
3. **分享来源包名拿不到。** Android 不向接收方暴露分享方 package，`source_app` 多数为空。
4. **封面缓存不进备份**，恢复后需重新缓存，且不会自动清理（设置里可手动清理）。
5. **内置分类规则是硬编码表**，自定义规则只支持域名与关键词，不支持正则。
6. **AI 摘要需自备接口与密钥**，密钥明文存在本机数据库；备份不含 AI 配置。
7. **正文不进备份**，恢复后需重新抓取。
8. **没有同步。** 换机靠 `.linkbox` 备份手动搬运。

---

## Roadmap

| 版本 | 重点 |
| --- | --- |
| v1.0 ✅ | 分享接收、网页解析、自动分类、搜索、备份恢复 |
| v1.1 ✅ | 前台自动识别剪贴板、快捷设置磁贴、增强搜索、批量管理 |
| v1.2 ✅ | 正文提取、离线阅读、正文全文搜索 |
| v1.3 ✅ | 自定义分类规则、封面本地缓存、代码审核修复 |
| v1.4 ✅ | 导入浏览器书签、导出 Markdown、可选 AI 摘要 |
| v1.4.1 ✅ | 版本号 / 更新日志 / 项目地址改为构建配置驱动 |
| v1.5 ✅ | 批量导出选中项、书签文件夹当分类、路线图文档化 |
| v1.5.1 ✅ | 修复保存链接被误判为私有网络 |
| v1.6 | 备份格式 v2（可选含正文）、恢复前预览、封面缓存自动清理 |
| v1.7 | FTS4 全文索引、搜索高亮、待整理清理流 |
| v2.0 | 可选端到端加密云同步、多设备（需用户显式开启） |

详细计划与发版检查清单见 [docs/ROADMAP.md](docs/ROADMAP.md)。

---

## 隐私

- 没有账号体系，没有后端服务器，没有统计 SDK，没有广告。
- 只在保存链接的元数据抓取、正文抓取、封面缓存时访问该链接所属站点。
- 剪贴板只在应用处于前台且用户开启开关时读取，不记录非链接文本。
- 备份文件由用户自己选择保存位置，不上传。
- AI 摘要默认关闭，只有你点「生成」时才把该条链接的标题与正文发给你自己配置的服务。

---

## License

MIT，见 [LICENSE](LICENSE)。可以随意使用、修改、二次分发，保留版权声明即可。

## 致谢

- 产品需求文档由项目作者（[mumuH](https://github.com/hseons)）撰写。
- 代码由 **dsh go** 在 Android 手机上生成、编译、测试并打包。
- 站在 Jetpack Compose、Room、OkHttp、Jsoup、Coil、WorkManager 的肩膀上。

---

<p align="center"><sub>让收藏变简单，让找回变容易。</sub></p>
