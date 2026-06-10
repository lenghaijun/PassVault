package com.passvault.app.di

import android.content.Context
import com.passvault.app.domain.service.CryptoService
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object CryptoModule {

    @Provides
    @Singleton
    fun provideCryptoService(@ApplicationContext context: Context): CryptoService {
        return CryptoService(context)
    }
}
