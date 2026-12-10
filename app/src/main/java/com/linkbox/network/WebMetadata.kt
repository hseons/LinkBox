package com.linkbox.network

/** PRD 3.2 定义的网页元数据对象，所有字段都允许为空。 */
data class WebMetadata(
    val originalUrl: String,
    val title: String?,
    val description: String?,
    val imageUrl: String?,
    val siteName: String?,
    val faviconUrl: String?
)

sealed interface MetadataResult {
    /** partial = 只拿到部分字段，界面仍应正常展示。 */
    data class Success(val metadata: WebMetadata, val partial: Boolean) : MetadataResult

    /** retryable = 是否值得交给 WorkManager 或前台重试。 */
    data class Failure(val reason: String, val retryable: Boolean = true) : MetadataResult
}
