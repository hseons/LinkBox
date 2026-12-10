# 代码审核记录（v1.3）

审核范围：`app/src/main/java/com/linkbox` 全部 78 个 Kotlin 文件，重点看数据一致性、
线程模型、URL 安全、错误处理与生命周期。下面按「已修复 / 需要知晓 / 后续建议」分类，
每条都写清症状、原因与修法。

## 一、已修复的问题

### 1. 编辑链接会清空解析出的描述和备注（v1.0 起就存在）

**症状**：在编辑器里只改了标题，保存后详情页的「网页摘要」变空，备注也一起没了。

**原因**：`LinkRepository.updateFields(id, title, description = null, categoryId, note = null)`
把所有字段都写回实体，`null` 被当成「清空」。

**修法**：新增 `updateTitleAndCategory()` 给编辑器用；`updateFields()` 改成
「传 null 表示保持原值」。编辑器不再能误伤元数据。

### 2. 正文搜索的 `%` 和 `_` 会变成通配符

**症状**：搜索 `100_%` 之类的内容会命中所有离线正文。

**原因**：`LIKE '%' || :keyword || '%'` 直接拼接用户输入，SQLite 把 `%` `_` 当通配符。

**修法**：`ArticleRepository.searchLinkIds` 转义 `\`、`%`、`_`，SQL 加 `ESCAPE '\'`。

### 3. 封面图片读写发生在主线程

**症状**：批量保存 20 条链接并开启封面缓存时，界面会短暂卡顿。

**原因**：`CoverStorage.save/delete/totalBytes` 是同步文件 IO，而调用方在
`viewModelScope`（Main）里直接调用。

**修法**：`cacheCover()`、`clearCoverCache()`、删除链接、设置页统计与清理全部包进
`Dispatchers.IO`。

### 4. `PARTIAL` 状态的链接被无限重试

**症状**：开启 WorkManager 扫描后，缺封面的页面每轮都会被重新抓一遍，浪费流量。

**原因**：`getLinksNeedingMetadata` 把 `PARTIAL` 也算进待处理集合，但 `PARTIAL`
本身是「抓到了但字段不全」的终态，重抓通常还是同样结果。

**修法**：只取 `PENDING` 和 `FAILED`。

### 5. Worker 被取消时仍在遍历

**症状**：任务超时/取消后日志里继续出现请求。

**原因**：`pending.forEach { if (isStopped) return@forEach ... }` 只跳过当前元素，循环继续。

**修法**：改成 `for` 循环 + `break`。

### 6. 完整恢复残留旧的自定义分类

**症状**：执行「完整恢复」后，备份里没有的自定义分类仍然留在分类页。

**原因**：`RestoreManager` 只清了 links 和 tags，分类按名称合并。

**修法**：REPLACE 模式下额外删除所有非默认分类，再按备份重建。

### 7. DNS 重绑定没有被兜住（安全）

**症状**：`UrlValidator` 校验时解析到公网 IP，校验通过；OkHttp 真正连接时重新解析，
可能拿到 127.0.0.1（DNS rebinding）。

**原因**：校验与连接两次解析之间没有绑定。

**修法**：给 `OkHttpClient` 装上自定义 `Dns`，在连接阶段再次过滤私有/本地地址，
全部被过滤时直接抛 `UnknownHostException`。

### 8. 分类规则命中的确定性

**症状**：多条用户规则同时命中时结果依赖列表顺序。

**原因**：没有比较分数。

**修法**：用户规则按「域名 200 / 标题关键词 120 / 描述关键词 90」加权，取最高分；
用户规则整体优先于内置规则。

## 二、需要知晓但暂不修改

1. **内存里过滤**：`LinkRepository.links` 把全部链接装进内存，筛选/搜索都是内存操作。
   千条量级没问题，超过万条建议改 SQL + FTS。
2. **剪贴板建议的去重集合**只在进程内有效，重启后同一条内容会再提示一次。
3. **`source_app` 大多为空**：Android 不向分享接收方暴露来源包名，属于平台限制。
4. **正文与封面不进备份**：`.linkbox` 只含链接/分类/标签，恢复后需要重新抓取。
5. **依赖容器是手写的**：`AppContainer` 属性顺序即初始化顺序，新增依赖时要注意
   （`coverStorage` 必须先于 `linkRepository` 声明）。
6. **`SettingsRepository.update` 是读-改-写**：极端并发下可能丢一次设置改动，
   设置项本身幂等，影响可忽略。

## 三、后续建议

1. 给 `UrlValidator` 增加端口白名单（只放行 80/443 与常见端口），进一步缩小探测面。
2. 链接量上来后引入 `FTS4` 虚表，把标题/描述/备注/正文做成一份全文索引。
3. 把 `MetadataWorker` 换成带指数退避与失败计数的队列，避免坏链接长期占坑。
4. 给 `LinkRepository` 的读操作加 `Dispatchers.IO` 显式声明，减少对调用方的隐式假设。
5. 增加 Room 迁移的 instrumented 测试（`MigrationTestHelper`），目前只做了 schema 逐字比对。
