package com.recallingmemories.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.recallingmemories.data.model.AttachmentEntity
import com.recallingmemories.data.model.MemoryEntity
import com.recallingmemories.data.model.MemoryPersonCrossRef
import com.recallingmemories.data.model.PersonEntity

@Database(
    entities = [
        MemoryEntity::class,
        PersonEntity::class,
        AttachmentEntity::class,
        MemoryPersonCrossRef::class
    ],
    version = 6,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun memoryDao(): MemoryDao
    abstract fun personDao(): PersonDao
    abstract fun attachmentDao(): AttachmentDao

    companion object {
        const val DB_VERSION = 6

        /**
         * v1 → v2：为 memory_person_cross_ref 的 personId / memoryId 建立索引，
         * 避免关联查询时的全表扫描，并满足外键列需建索引的建议。
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_memory_person_cross_ref_memoryId` ON `memory_person_cross_ref` (`memoryId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_memory_person_cross_ref_personId` ON `memory_person_cross_ref` (`personId`)")
            }
        }

        /**
         * v2 → v3：人物新增关系、生日、备注字段（均可空，旧数据保持不变）。
         */
        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `persons` ADD COLUMN `relationship` TEXT")
                db.execSQL("ALTER TABLE `persons` ADD COLUMN `birthday` TEXT")
                db.execSQL("ALTER TABLE `persons` ADD COLUMN `note` TEXT")
            }
        }

        /**
         * v3 → v4：记忆新增收藏标记，旧数据默认未收藏（0）。
         */
        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `memories` ADD COLUMN `isFavorite` INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * v4 → v5：人物新增手机号字段（可空），可从本机通讯录导入或手动填写。
         */
        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `persons` ADD COLUMN `phone` TEXT")
            }
        }

        /**
         * v5 → v6：记忆新增可选背景音乐元数据（歌名/歌手/专辑/来源平台/歌曲 id/封面缓存/来源类型），
         * 全部可空，旧记录默认没有背景音乐。
         */
        val MIGRATION_5_6: Migration = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `memories` ADD COLUMN `musicTitle` TEXT")
                db.execSQL("ALTER TABLE `memories` ADD COLUMN `musicArtist` TEXT")
                db.execSQL("ALTER TABLE `memories` ADD COLUMN `musicAlbum` TEXT")
                db.execSQL("ALTER TABLE `memories` ADD COLUMN `musicPlatform` TEXT")
                db.execSQL("ALTER TABLE `memories` ADD COLUMN `musicTrackId` TEXT")
                db.execSQL("ALTER TABLE `memories` ADD COLUMN `musicArtworkPath` TEXT")
                db.execSQL("ALTER TABLE `memories` ADD COLUMN `musicSourceKind` TEXT")
            }
        }
    }
}