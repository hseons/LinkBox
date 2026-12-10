package com.linkbox.data.local.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.linkbox.data.local.entity.LinkTagEntity
import com.linkbox.data.local.entity.TagEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TagDao {

    @Query("SELECT * FROM tags ORDER BY name ASC")
    fun observeAll(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags ORDER BY name ASC")
    suspend fun getAllOnce(): List<TagEntity>

    @Query("SELECT * FROM tags WHERE id = :id")
    suspend fun getById(id: Long): TagEntity?

    @Query("SELECT * FROM tags WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findByName(name: String): TagEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(tag: TagEntity): Long

    @Query("SELECT * FROM link_tags")
    fun observeLinkTags(): Flow<List<LinkTagEntity>>

    @Query("SELECT * FROM link_tags")
    suspend fun getAllLinkTagsOnce(): List<LinkTagEntity>

    @Query("SELECT * FROM link_tags WHERE link_id = :linkId")
    suspend fun getTagsForLink(linkId: Long): List<LinkTagEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLinkTag(linkTag: LinkTagEntity)

    @Query("DELETE FROM link_tags WHERE link_id = :linkId AND tag_id = :tagId")
    suspend fun deleteLinkTag(linkId: Long, tagId: Long)

    @Query("DELETE FROM link_tags WHERE link_id = :linkId")
    suspend fun clearTagsForLink(linkId: Long)

    @Query("SELECT COUNT(*) FROM link_tags WHERE tag_id = :tagId")
    suspend fun countTagUsage(tagId: Long): Int

    @Query("DELETE FROM tags WHERE id = :tagId")
    suspend fun deleteTag(tagId: Long)
}
