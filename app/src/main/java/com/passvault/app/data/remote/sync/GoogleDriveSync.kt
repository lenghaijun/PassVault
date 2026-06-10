package com.passvault.app.data.remote.sync

import android.content.Context
import android.content.Intent
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GoogleDriveSync @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun getSignInIntent(): Intent {
        return Intent(Intent.ACTION_VIEW)
    }

    fun initDriveService(account: android.accounts.Account) {
        // Google Drive API not available
    }

    suspend fun uploadData(encryptedData: ByteArray): Boolean = false

    suspend fun downloadData(): ByteArray? = null

    suspend fun getLastModifiedTime(): Long? = null

    fun isConfigured(): Boolean = false
}
