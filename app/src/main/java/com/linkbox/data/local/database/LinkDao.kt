package com.linkbox.data.local.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.linkbox.data.local.entity.LinkEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LinkDao {

    @Query("SELECT * FROM links WHERE is_archived = 0 ORDER BY created_at DESC")
    fun observeActive(): Flow<List<LinkEntity>>

    @Query("SELECT * FROM links ORDER BY created_at DESC")
    fun observeAll(): Flow<List<LinkEntity>>

    @Query("SELECT * FROM links WHERE id = :id")
    fun observeById(id: Long): Flow<LinkEntity?>

    @Query("SELECT * FROM links WHERE id = :id")
    suspend fun getById(id: Long): LinkEntity?

    @Query("SELECT * FROM links WHERE normalized_url = :normalizedUrl LIMIT 1")
    suspend fun findByNormalizedUrl(normalizedUrl: String): LinkEntity?

    @Query("SELECT COUNT(*) FROM links")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT * FROM links WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<Long>): List<LinkEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(link: LinkEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplace(link: LinkEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(links: List<LinkEntity>): List<Long>

    @Update
    suspend fun update(link: LinkEntity)

    @Query("UPDATE links SET is_favorite = :value, updated_at = :now WHERE id = :id")
    suspend fun setFavorite(id: Long, value: Boolean, now: Long)

    @Query("UPDATE links SET read_later = :value, updated_at = :now WHERE id = :id")
    suspend fun setReadLater(id: Long, value: Boolean, now: Long)

    @Query("UPDATE links SET is_read = :value, updated_at = :now WHERE id = :id")
    suspend fun setRead(id: Long, value: Boolean, now: Long)

    @Query("UPDATE links SET note = :note, updated_at = :now WHERE id = :id")
    suspend fun setNote(id: Long, note: String?, now: Long)

    @Query("UPDATE links SET category_id = :categoryId, category_locked = :locked, updated_at = :now WHERE id = :id")
    suspend fun setCategory(id: Long, categoryId: Long?, locked: Boolean, now: Long)

    @Query("UPDATE links SET last_opened_at = :now WHERE id = :id")
    suspend fun markOpened(id: Long, now: Long)

    @Query("UPDATE links SET metadata_status = :status, updated_at = :now WHERE id = :id")
    suspend fun setMetadataStatus(id: Long, status: String, now: Long)

    @Query("UPDATE links SET ai_summary = :summary, ai_summary_at = :now, updated_at = :now WHERE id = :id")
    suspend fun setAiSummary(id: Long, summary: String?, now: Long)

    @Query("UPDATE links SET cover_path = :path, updated_at = :now WHERE id = :id")
    suspend fun setCoverPath(id: Long, path: String?, now: Long)

    @Query("DELETE FROM links WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM links WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("SELECT * FROM links WHERE metadata_status IN ('PENDING', 'FAILED') ORDER BY created_at DESC LIMIT :limit")
    suspend fun getLinksNeedingMetadata(limit: Int = 20): List<LinkEntity>

    @Query("SELECT * FROM links ORDER BY created_at DESC")
    suspend fun getAllOnce(): List<LinkEntity>
}
