package com.passvault.app.data.repository

import com.passvault.app.data.local.db.dao.PasswordEntryDao
import com.passvault.app.data.local.db.dao.CategoryDao
import com.passvault.app.data.local.db.entity.PasswordEntryEntity
import com.passvault.app.data.local.prefs.EncryptedPrefs
import com.passvault.app.domain.model.PasswordEntry
import com.passvault.app.domain.service.CryptoService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PasswordRepository @Inject constructor(
    private val passwordEntryDao: PasswordEntryDao,
    private val categoryDao: CategoryDao,
    private val cryptoService: CryptoService,
    private val encryptedPrefs: EncryptedPrefs
) {
    private var cachedMasterKey: ByteArray? = null
    private var cachedSalt: ByteArray? = null

    fun isMasterPasswordSet(): Boolean = encryptedPrefs.isMasterPasswordSet()

    fun setupMasterPassword(masterPassword: CharArray, salt: ByteArray): ByteArray {
        val key = cryptoService.deriveKey(masterPassword, salt)
        val passwordHash = Base64.getEncoder().encodeToString(
            cryptoService.deriveKey(masterPassword, salt)
        )
        val saltEncoded = Base64.getEncoder().encodeToString(salt)

        encryptedPrefs.masterPasswordHash = passwordHash
        encryptedPrefs.masterSalt = saltEncoded
        encryptedPrefs.keystoreInitialized = true
        encryptedPrefs.firstLaunch = false

        cachedMasterKey = key
        cachedSalt = salt
        return key
    }

    fun verifyMasterPassword(password: CharArray): Boolean {
        val saltStr = encryptedPrefs.masterSalt ?: return false
        val salt = Base64.getDecoder().decode(saltStr)
        val derivedHash = Base64.getEncoder().encodeToString(
            cryptoService.deriveKey(password, salt)
        )
        return derivedHash == encryptedPrefs.masterPasswordHash
    }

    fun unlock(password: CharArray): Boolean {
        if (!verifyMasterPassword(password)) {
            val attempts = encryptedPrefs.failedAttempts + 1
            encryptedPrefs.failedAttempts = attempts
            return false
        }
        encryptedPrefs.failedAttempts = 0
        encryptedPrefs.lastUnlockAt = System.currentTimeMillis()

        val saltStr = encryptedPrefs.masterSalt ?: return false
        cachedSalt = Base64.getDecoder().decode(saltStr)
        cachedMasterKey = cryptoService.deriveKey(password, cachedSalt!!)
        return true
    }

    fun lock() {
        cachedMasterKey?.let { cryptoService.clearSecureBytes(it) }
        cachedMasterKey = null
        encryptedPrefs.lastUnlockAt = 0
    }

    fun isUnlocked(): Boolean = cachedMasterKey != null

    fun getMasterKey(): ByteArray? = cachedMasterKey

    fun getAllPasswords(): Flow<List<PasswordEntry>> {
        return passwordEntryDao.getAll().map { entities ->
            entities.map { entityToDomain(it) }
        }
    }

    suspend fun getPasswordById(id: String): PasswordEntry? {
        return passwordEntryDao.getById(id)?.let { entityToDomain(it) }
    }

    fun searchPasswords(query: String): Flow<List<PasswordEntry>> {
        return passwordEntryDao.search(query).map { entities ->
            entities.map { entityToDomain(it) }
        }
    }

    fun getPasswordsByCategory(categoryId: String): Flow<List<PasswordEntry>> {
        return passwordEntryDao.getByCategory(categoryId).map { entities ->
            entities.map { entityToDomain(it) }
        }
    }

    fun getFavoritePasswords(): Flow<List<PasswordEntry>> {
        return passwordEntryDao.getFavorites().map { entities ->
            entities.map { entityToDomain(it) }
        }
    }

    suspend fun savePassword(
        id: String?,
        title: String,
        username: String,
        password: CharArray,
        url: String?,
        notes: String?,
        categoryId: String?
    ) {
        val key = cachedMasterKey ?: throw IllegalStateException("App is locked")
        val nonce = cryptoService.generateNonce()
        val encryptedPassword = cryptoService.encrypt(
            String(password).toByteArray(Charsets.UTF_8), key, nonce
        )

        val notesEnc: ByteArray?
        val notesNonce: ByteArray?
        if (!notes.isNullOrBlank()) {
            notesNonce = cryptoService.generateNonce()
            notesEnc = cryptoService.encrypt(
                notes.toByteArray(Charsets.UTF_8), key, notesNonce
            )
        } else {
            notesEnc = null
            notesNonce = null
        }

        if (id != null) {
            val existing = passwordEntryDao.getById(id)
            val entity = PasswordEntryEntity(
                id = id,
                title = title,
                username = username,
                password = encryptedPassword,
                passwordNonce = nonce,
                url = url,
                notes = notesEnc,
                notesNonce = notesNonce,
                categoryId = categoryId,
                createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            passwordEntryDao.update(entity)
        } else {
            val entity = PasswordEntryEntity(
                id = java.util.UUID.randomUUID().toString(),
                title = title,
                username = username,
                password = encryptedPassword,
                passwordNonce = nonce,
                url = url,
                notes = notesEnc,
                notesNonce = notesNonce,
                categoryId = categoryId
            )
            passwordEntryDao.insert(entity)
        }
    }

    suspend fun deletePassword(id: String) {
        passwordEntryDao.deleteById(id)
    }

    suspend fun deleteAll() {
        passwordEntryDao.deleteAll()
    }

    suspend fun getPasswordCount(): Int = passwordEntryDao.count()

    private fun entityToDomain(entity: PasswordEntryEntity): PasswordEntry {
        val key = cachedMasterKey
        val decryptedPassword = if (key != null) {
            try {
                cryptoService.decryptString(entity.password, key)
            } catch (e: Exception) {
                "[Decryption Error]"
            }
        } else {
            "[Locked]"
        }

        val decryptedNotes = if (key != null && entity.notes != null) {
            try {
                cryptoService.decryptString(entity.notes, key)
            } catch (e: Exception) {
                null
            }
        } else null

        return PasswordEntry(
            id = entity.id,
            title = entity.title,
            username = entity.username,
            password = decryptedPassword,
            url = entity.url ?: "",
            notes = decryptedNotes ?: "",
            categoryId = entity.categoryId,
            categoryName = null,
            iconUrl = entity.iconUrl,
            favorite = entity.favorite,
            createdAt = entity.createdAt,
            updatedAt = entity.updatedAt
        )
    }

    fun cleanup() {
        lock()
    }
}
