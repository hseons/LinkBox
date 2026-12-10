# LinkBox — 项目开发总规范

## 一、项目目标

LinkBox 是一款 Android 原生个人链接收纳与整理工具。

核心能力：
1. 从 Android 系统分享菜单接收链接（ACTION_SEND / ACTION_SEND_MULTIPLE）。
2. 手动粘贴添加、主动识别剪贴板。
3. 自动提取网页标题、封面、描述、站点与图标。
4. 本地规则引擎自动分类。
5. 标签、星标、稍后阅读、备注。
6. 全局关键词搜索与多维筛选。
7. 本地数据备份与恢复（.linkbox = 带版本号的 JSON）。
8. 批量管理。

产品口号：让收藏变简单，让找回变容易。

## 二、技术栈

- Kotlin 1.9.24 / JDK 17 target
- Jetpack Compose + Material 3（BOM 2024.06.00，compose compiler 1.5.14）
- Room 2.6.1（KSP）
- Coroutines / Flow / StateFlow
- OkHttp 4.12、Jsoup 1.17
- Coil 2.6（封面加载）
- WorkManager 2.9（元数据重试）
- Storage Access Framework（备份文件，无需存储权限）
- Gradle 8.7 + AGP 8.5.2，Kotlin DSL

架构：MVVM + Repository，单 app module 按业务分包。依赖容器的实现见 `AppContainer`，不引入 Hilt。

## 三、产品约束

- 完全本地存储，无账号、无云端、无 AI、无社交。
- 不做后台剪贴板监听、不做悬浮窗。
- 先落库再解析：网页解析失败绝不允许影响链接保存。
- 原始 URL 必须保留。
- 默认分类不可真正删除，只可隐藏。

## 四、设计要求

Material 3，克制的暖中性色板，统一 12–20dp 圆角与 16dp 页边距；卡片优先突出封面与标题；
空状态 / 加载骨架 / 错误状态必须完整；浅色、深色、跟随系统三选一。

## 五、代码要求

1. UI 不直接访问 DAO，统一走 Repository。
2. ViewModel 不承担复杂网页解析逻辑。
3. 网络与数据库操作一律在协程中执行，禁止主线程阻塞。
4. 关键写操作使用事务（`withTransaction`）。
5. 网页解析失败不能影响链接保存。
6. 必须处理重复分享与重复 URL（`normalized_url` 唯一索引 + 插入冲突兜底）。
7. 必须处理冷启动与热启动分享（`onCreate` + `onNewIntent`，Intent 一次性消费）。
8. 数据库升级必须写 Migration，禁止 `fallbackToDestructiveMigration()`。
9. 不允许用伪造数据冒充正式功能，界面数据全部来自 Room。

## 六、安全要求

- 只接受 http / https。
- 拒绝 localhost、环回、私有网段、链路本地、CGNAT、IPv6 ULA 等地址。
- DNS 解析后校验目标 IP；每一跳重定向都重新校验。
- 请求超时 8s 连接 / 12s 读取 / 20s 总时限，响应体上限 3MB，重定向最多 5 次。
- 不上传任何用户数据，不采集无关剪贴板内容。

## 七、开发流程

Phase 0 初始化 → Phase 1 数据库与首页 → Phase 2 分享接收 → Phase 3 网页解析 →
Phase 4 分类与管理 → Phase 5 搜索与备份 → Phase 6 UI 精修 → Phase 7 测试与发布。

每一阶段必须：读现有代码 → 实现 → `gradle :app:assembleDebug` 编译通过 → 跑 `testDebugUnitTest` → 更新文档。

## 八、常用命令

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-arm64
gradle :app:assembleDebug        # 调试包
gradle :app:assembleRelease      # 带签名 Release 包
gradle :app:testDebugUnitTest    # JVM 单元测试
```
