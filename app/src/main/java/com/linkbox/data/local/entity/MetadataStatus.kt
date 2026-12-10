package com.linkbox.data.local.entity

/** 网页元数据解析状态，任何状态都不影响链接本身入库。 */
enum class MetadataStatus {
    PENDING,
    LOADING,
    SUCCESS,
    PARTIAL,
    FAILED
}
