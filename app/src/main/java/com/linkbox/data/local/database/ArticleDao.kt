package com.linkbox.data.local.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.linkbox.data.local.entity.ArticleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ArticleDao {

    @Query("SELECT * FROM articles WHERE link_id = :linkId")
    fun observe(linkId: Long): Flow<ArticleEntity?>

    @Query("SELECT * FROM articles WHERE link_id = :linkId")
    suspend fun get(linkId: Long): ArticleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(article: ArticleEntity)

    @Query("DELETE FROM articles WHERE link_id = :linkId")
    suspend fun delete(linkId: Long)

    @Query("SELECT COUNT(*) FROM articles")
    fun observeCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM articles")
    suspend fun count(): Int

    /** 全文搜索：正文里命中的链接 id。keyword 需由调用方转义 % 与 _。 */
    @Query("SELECT link_id FROM articles WHERE text LIKE '%' || :keyword || '%' ESCAPE '\\' LIMIT 300")
    suspend fun searchLinkIds(keyword: String): List<Long>

    @Query("SELECT * FROM articles")
    suspend fun getAllOnce(): List<ArticleEntity>

    @Query("DELETE FROM articles")
    suspend fun clear()
}
