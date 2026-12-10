package com.linkbox.data.repository

import com.linkbox.data.local.database.SearchHistoryDao
import com.linkbox.data.local.entity.SearchHistoryEntity
import kotlinx.coroutines.flow.Flow

/** 搜索历史（v1.1 起落库，去重不区分大小写，最多保留 20 条）。 */
class SearchHistoryRepository(private val dao: SearchHistoryDao) {

    fun observe(): Flow<List<SearchHistoryEntity>> = dao.observe(MAX_SIZE)

    suspend fun listOnce(): List<SearchHistoryEntity> = dao.listOnce(MAX_SIZE)

    suspend fun record(keyword: String) {
        val trimmed = keyword.trim()
        if (trimmed.isEmpty()) return
        val existing = dao.find(trimmed)
        if (existing != null) {
            dao.touch(existing.id, System.currentTimeMillis())
        } else {
            dao.insert(SearchHistoryEntity(keyword = trimmed))
            dao.trim(MAX_SIZE)
        }
    }

    suspend fun remove(keyword: String) = dao.deleteByKeyword(keyword)

    suspend fun clear() = dao.clear()

    private companion object {
        const val MAX_SIZE = 20
    }
}
