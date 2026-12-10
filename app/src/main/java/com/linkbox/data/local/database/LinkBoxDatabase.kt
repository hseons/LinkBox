package com.linkbox.data.local.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.linkbox.data.local.entity.AppSettingsEntity
import com.linkbox.data.local.entity.ArticleEntity
import com.linkbox.data.local.entity.CategoryRuleEntity
import com.linkbox.data.local.entity.CategoryEntity
import com.linkbox.data.local.entity.LinkEntity
import com.linkbox.data.local.entity.LinkTagEntity
import com.linkbox.data.local.entity.SearchHistoryEntity
import com.linkbox.data.local.entity.TagEntity

/**
 * 数据库版本 5（v1.4）。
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
        SearchHistoryEntity::class,
        ArticleEntity::class,
        CategoryRuleEntity::class
    ],
    version = 5,
    exportSchema = true
)
abstract class LinkBoxDatabase : RoomDatabase() {

    abstract fun linkDao(): LinkDao

    abstract fun categoryDao(): CategoryDao

    abstract fun tagDao(): TagDao

    abstract fun settingsDao(): SettingsDao

    abstract fun searchHistoryDao(): SearchHistoryDao

    abstract fun articleDao(): ArticleDao

    abstract fun categoryRuleDao(): CategoryRuleDao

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

        /** v2 → v3：离线正文表 + 自动保存正文 / 阅读字号两个设置列。 */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `articles` (" +
                        "`link_id` INTEGER NOT NULL, " +
                        "`title` TEXT, " +
                        "`byline` TEXT, " +
                        "`site_name` TEXT, " +
                        "`text` TEXT NOT NULL, " +
                        "`paragraphs` INTEGER NOT NULL, " +
                        "`units` INTEGER NOT NULL, " +
                        "`reading_minutes` INTEGER NOT NULL, " +
                        "`fetched_at` INTEGER NOT NULL, " +
                        "`status` TEXT NOT NULL, " +
                        "PRIMARY KEY(`link_id`), " +
                        "FOREIGN KEY(`link_id`) REFERENCES `links`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL(
                    "ALTER TABLE `app_settings` ADD COLUMN `auto_offline_article` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `app_settings` ADD COLUMN `reader_font_scale` REAL NOT NULL DEFAULT 1.0"
                )
            }
        }

        /** v3 → v4：本地封面路径列、封面自动缓存开关、自定义分类规则表。 */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `links` ADD COLUMN `cover_path` TEXT")
                db.execSQL(
                    "ALTER TABLE `app_settings` ADD COLUMN `auto_cover` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `category_rules` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`category_id` INTEGER NOT NULL, " +
                        "`domain` TEXT, " +
                        "`title_keywords` TEXT, " +
                        "`desc_keywords` TEXT, " +
                        "`priority` INTEGER NOT NULL, " +
                        "`enabled` INTEGER NOT NULL, " +
                        "`created_at` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`category_id`) REFERENCES `categories`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_category_rules_category_id` " +
                        "ON `category_rules` (`category_id`)"
                )
            }
        }

        /** v4 → v5：AI 摘要字段与三个接口配置列。 */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `links` ADD COLUMN `ai_summary` TEXT")
                db.execSQL("ALTER TABLE `links` ADD COLUMN `ai_summary_at` INTEGER")
                db.execSQL("ALTER TABLE `app_settings` ADD COLUMN `ai_endpoint` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `app_settings` ADD COLUMN `ai_model` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `app_settings` ADD COLUMN `ai_api_key` TEXT NOT NULL DEFAULT ''")
            }
        }

        /** 预留迁移列表：新增版本时在此追加，例如 MIGRATION_5_6。 */
        val MIGRATIONS: Array<Migration> =
            arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)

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
