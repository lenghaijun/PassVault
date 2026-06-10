package com.passvault.app.data.local.prefs

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EncryptedPrefs @Inject constructor(
    private val context: Context
) {
    companion object {
        private const val PREFS_NAME = "passvault_encrypted_prefs"
        private const val KEY_MASTER_PASSWORD_HASH = "master_password_hash"
        private const val KEY_MASTER_SALT = "master_salt"
        private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
        private const val KEY_LOCK_TIMEOUT = "lock_timeout"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_LAST_UNLOCK = "last_unlock_at"
        private const val KEY_FAILED_ATTEMPTS = "failed_attempts"
        private const val KEY_FIRST_LAUNCH = "first_launch"
        private const val KEY_KEYSTORE_INITIALIZED = "keystore_initialized"
    }

    private val prefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        EncryptedSharedPreferences.create(
            context,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    var masterPasswordHash: String?
        get() = prefs.getString(KEY_MASTER_PASSWORD_HASH, null)
        set(value) = prefs.edit().putString(KEY_MASTER_PASSWORD_HASH, value).apply()

    var masterSalt: String?
        get() = prefs.getString(KEY_MASTER_SALT, null)
        set(value) = prefs.edit().putString(KEY_MASTER_SALT, value).apply()

    var biometricEnabled: Boolean
        get() = prefs.getBoolean(KEY_BIOMETRIC_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_BIOMETRIC_ENABLED, value).apply()

    var lockTimeout: Int
        get() = prefs.getInt(KEY_LOCK_TIMEOUT, 0)
        set(value) = prefs.edit().putInt(KEY_LOCK_TIMEOUT, value).apply()

    var themeMode: Int
        get() = prefs.getInt(KEY_THEME_MODE, 0)
        set(value) = prefs.edit().putInt(KEY_THEME_MODE, value).apply()

    var lastUnlockAt: Long
        get() = prefs.getLong(KEY_LAST_UNLOCK, 0)
        set(value) = prefs.edit().putLong(KEY_LAST_UNLOCK, value).apply()

    var failedAttempts: Int
        get() = prefs.getInt(KEY_FAILED_ATTEMPTS, 0)
        set(value) = prefs.edit().putInt(KEY_FAILED_ATTEMPTS, value).apply()

    var firstLaunch: Boolean
        get() = prefs.getBoolean(KEY_FIRST_LAUNCH, true)
        set(value) = prefs.edit().putBoolean(KEY_FIRST_LAUNCH, value).apply()

    var keystoreInitialized: Boolean
        get() = prefs.getBoolean(KEY_KEYSTORE_INITIALIZED, false)
        set(value) = prefs.edit().putBoolean(KEY_KEYSTORE_INITIALIZED, value).apply()

    fun isMasterPasswordSet(): Boolean {
        return !masterPasswordHash.isNullOrBlank()
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }
}
