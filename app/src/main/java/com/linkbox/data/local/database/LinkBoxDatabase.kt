package com.linkbox.data.local.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.linkbox.data.local.entity.AppSettingsEntity
import com.linkbox.data.local.entity.CategoryEntity
import com.linkbox.data.local.entity.LinkEntity
import com.linkbox.data.local.entity.LinkTagEntity
import com.linkbox.data.local.entity.SearchHistoryEntity
import com.linkbox.data.local.entity.TagEntity

/**
 * 数据库版本 2（v1.1）。
 *
 * 迁移规范：任何字段变化都必须新增 Migration 并提升 version，
 * 禁止使用 fallbackToDestructiveMigration()，避免升级时丢失用户收藏。
 */
@Database(
    entities = [
        LinkEntity::class,
        CategoryEntity::class,
        TagEntity::class,
        LinkTagEntity::class,
        AppSettingsEntity::class,
        SearchHistoryEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class LinkBoxDatabase : RoomDatabase() {

    abstract fun linkDao(): LinkDao

    abstract fun categoryDao(): CategoryDao

    abstract fun tagDao(): TagDao

    abstract fun settingsDao(): SettingsDao

    abstract fun searchHistoryDao(): SearchHistoryDao

    companion object {
        const val DB_NAME = "linkbox.db"

        /** v1 → v2：新增剪贴板自动识别开关列与搜索历史表。 */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `app_settings` ADD COLUMN `auto_clipboard_enabled` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `search_history` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`keyword` TEXT NOT NULL COLLATE NOCASE, " +
                        "`created_at` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_search_history_keyword` " +
                        "ON `search_history` (`keyword`)"
                )
            }
        }

        /** 预留迁移列表：新增版本时在此追加，例如 MIGRATION_2_3。 */
        val MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2)

        @Volatile
        private var instance: LinkBoxDatabase? = null

        fun get(context: Context): LinkBoxDatabase =
            instance ?: synchronized(this) {
                instance ?: build(context.applicationContext).also { instance = it }
            }

        private fun build(context: Context): LinkBoxDatabase =
            Room.databaseBuilder(context, LinkBoxDatabase::class.java, DB_NAME)
                .addMigrations(*MIGRATIONS)
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .build()
    }
}
