package com.stative.mailbloom.data.local

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.migration.Migration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.stative.mailbloom.data.local.converters.Converters
import com.stative.mailbloom.data.local.dao.AccountDao
import com.stative.mailbloom.data.local.dao.AttachmentDao
import com.stative.mailbloom.data.local.dao.CategoryDao
import com.stative.mailbloom.data.local.dao.CategoryRuleDao
import com.stative.mailbloom.data.local.dao.FolderDao
import com.stative.mailbloom.data.local.dao.MessageDao
import com.stative.mailbloom.data.local.dao.SwipeActionConfigDao
import com.stative.mailbloom.data.local.entity.AccountEntity
import com.stative.mailbloom.data.local.entity.AttachmentEntity
import com.stative.mailbloom.data.local.entity.CategoryEntity
import com.stative.mailbloom.data.local.entity.CategoryRuleEntity
import com.stative.mailbloom.data.local.entity.FolderEntity
import com.stative.mailbloom.data.local.entity.MessageEntity
import com.stative.mailbloom.data.local.entity.SwipeActionConfigEntity

/**
 * The single on-device Room database for Mailbloom. Fully local — there is no backend, so this
 * is the source of truth for accounts, folders, messages, attachments and categorization rules.
 *
 * Credentials are NOT stored here; see [com.stative.mailbloom.security.CredentialStore].
 */
@Database(
    entities = [
        AccountEntity::class,
        FolderEntity::class,
        MessageEntity::class,
        AttachmentEntity::class,
        CategoryEntity::class,
        CategoryRuleEntity::class,
        SwipeActionConfigEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class MailDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun folderDao(): FolderDao
    abstract fun messageDao(): MessageDao
    abstract fun attachmentDao(): AttachmentDao
    abstract fun categoryDao(): CategoryDao
    abstract fun categoryRuleDao(): CategoryRuleDao
    abstract fun swipeActionConfigDao(): SwipeActionConfigDao

    companion object {
        const val DATABASE_NAME = "mailbloom"

        /** Conversations, scheduled sending and reminders. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE messages ADD COLUMN referenceIds TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE messages ADD COLUMN scheduledAt INTEGER")
                db.execSQL("ALTER TABLE messages ADD COLUMN snoozedUntil INTEGER")
            }
        }
    }
}
