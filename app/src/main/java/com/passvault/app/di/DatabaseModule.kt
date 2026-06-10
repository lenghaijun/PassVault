package com.passvault.app.di

import android.content.Context
import androidx.room.Room
import com.passvault.app.data.local.db.AppDatabase
import com.passvault.app.data.local.db.dao.AttachmentDao
import com.passvault.app.data.local.db.dao.CategoryDao
import com.passvault.app.data.local.db.dao.PasswordEntryDao
import com.passvault.app.data.local.prefs.EncryptedPrefs
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "passvault.db"
        )
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides
    fun providePasswordEntryDao(db: AppDatabase): PasswordEntryDao = db.passwordEntryDao()

    @Provides
    fun provideCategoryDao(db: AppDatabase): CategoryDao = db.categoryDao()

    @Provides
    fun provideAttachmentDao(db: AppDatabase): AttachmentDao = db.attachmentDao()

    @Provides
    @Singleton
    fun provideEncryptedPrefs(@ApplicationContext context: Context): EncryptedPrefs {
        return EncryptedPrefs(context)
    }
}
