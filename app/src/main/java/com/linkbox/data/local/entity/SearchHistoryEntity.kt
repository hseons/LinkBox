package com.linkbox.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** v1.1 新增：搜索历史从 SharedPreferences 迁到数据库，支持去重与单条删除。 */
@Entity(
    tableName = "search_history",
    indices = [Index(value = ["keyword"], unique = true)]
)
data class SearchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val keyword: String,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)
