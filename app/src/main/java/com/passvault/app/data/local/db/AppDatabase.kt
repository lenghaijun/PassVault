package com.passvault.app.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.passvault.app.data.local.db.entity.AttachmentEntity
import com.passvault.app.data.local.db.entity.CategoryEntity
import com.passvault.app.data.local.db.entity.PasswordEntryEntity
import com.passvault.app.data.local.db.dao.AttachmentDao
import com.passvault.app.data.local.db.dao.CategoryDao
import com.passvault.app.data.local.db.dao.PasswordEntryDao

@Database(
    entities = [
        PasswordEntryEntity::class,
        CategoryEntity::class,
        AttachmentEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun passwordEntryDao(): PasswordEntryDao
    abstract fun categoryDao(): CategoryDao
    abstract fun attachmentDao(): AttachmentDao
}
