package com.example.note_app_kotllin.data.datasoruces.local.room

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.note_app_kotllin.data.datasoruces.local.room.daos.UserStyleDao
import com.example.note_app_kotllin.data.datasoruces.local.room.entities.UserStyleEntity
import com.example.note_app_kotllin.data.datasoruces.local.room.daos.NoteDao
import com.example.note_app_kotllin.data.datasoruces.local.room.daos.UserDao
import com.example.note_app_kotllin.data.datasoruces.local.room.entities.NoteEntity
import com.example.note_app_kotllin.data.datasoruces.local.room.entities.TodoEntity
import com.example.note_app_kotllin.data.datasoruces.local.room.entities.UserEntity

@Database(
    entities = [UserEntity::class, NoteEntity::class, TodoEntity::class, UserStyleEntity::class],
    version = 5,
    exportSchema = false
)
@TypeConverters(NoteFormattingConverter::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun userDao(): UserDao
    abstract fun noteDao(): NoteDao
    abstract fun userStyleDao(): UserStyleDao

    companion object {
        /**
         * Existing notes are assigned an empty owner during migration.
         * They are intentionally invisible to authenticated accounts until the user
         * clears the old app data as planned. No note data is silently destroyed.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `Notes` ADD COLUMN `userId` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `Notes` ADD COLUMN `serverRevision` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS
                    `index_Notes_userId_isDeleted_updatedAt`
                    ON `Notes` (`userId`, `isDeleted`, `updatedAt`)
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE `Notes_new` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL DEFAULT '',
                        `title` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `isSynced` INTEGER NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `serverRevision` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY (`userId`, `id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `Notes_new`
                        (id, userId, title, content, createdAt, updatedAt, isSynced, isDeleted, serverRevision)
                    SELECT id, userId, title, content, createdAt, updatedAt, isSynced, isDeleted, serverRevision
                    FROM `Notes`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `Notes`")
                db.execSQL("ALTER TABLE `Notes_new` RENAME TO `Notes`")
                db.execSQL(
                    "CREATE INDEX `index_Notes_userId_isDeleted_updatedAt` " +
                        "ON `Notes` (`userId`, `isDeleted`, `updatedAt`)"
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE `UserStyles` (
                        `userId` TEXT NOT NULL PRIMARY KEY,
                        `manualText` TEXT NOT NULL,
                        `learnedText` TEXT NOT NULL,
                        `revision` INTEGER NOT NULL,
                        `pendingEditId` TEXT
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `Notes` ADD COLUMN `formatting` TEXT")
            }
        }
    }
}
