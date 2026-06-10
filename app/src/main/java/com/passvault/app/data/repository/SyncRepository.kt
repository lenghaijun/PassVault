package com.passvault.app.data.repository

import android.content.Context
import com.passvault.app.data.local.db.dao.CategoryDao
import com.passvault.app.data.local.db.dao.PasswordEntryDao
import com.passvault.app.data.local.db.entity.CategoryEntity
import com.passvault.app.data.local.db.entity.PasswordEntryEntity
import com.passvault.app.data.local.prefs.EncryptedPrefs
import com.passvault.app.data.remote.sync.GoogleDriveSync
import com.passvault.app.data.remote.sync.SyncCategory
import com.passvault.app.data.remote.sync.SyncDataPack
import com.passvault.app.data.remote.sync.SyncEntry
import com.passvault.app.data.remote.sync.WebDavSync
import com.passvault.app.domain.service.CryptoService
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Base64
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

enum class SyncBackend { NONE, GOOGLE_DRIVE, WEBDAV }

data class SyncResult(
    val success: Boolean,
    val uploaded: Int = 0,
    val downloaded: Int = 0,
    val conflicts: Int = 0,
    val message: String = ""
)

@Singleton
class SyncRepository @Inject constructor(
    private val passwordEntryDao: PasswordEntryDao,
    private val categoryDao: CategoryDao,
    private val cryptoService: CryptoService,
    private val encryptedPrefs: EncryptedPrefs,
    private val googleDriveSync: GoogleDriveSync,
    private val webDavSync: WebDavSync,
    @ApplicationContext private val context: Context
) {
    private val deviceId = UUID.randomUUID().toString()

    suspend fun sync(): SyncResult {
        val backend = getActiveBackend() ?: return SyncResult(false, 0, 0, message = "未配置同步后端")

        return try {
            val localPack = buildLocalPack()
            val syncPassword = getSyncPassword() ?: return SyncResult(false, 0, 0, message = "同步密码未设置")

            val packJson = SyncCategory.toJson(localPack)
            val compressed = packJson.toByteArray(Charsets.UTF_8)
            val encrypted = encryptPack(compressed, syncPassword)

            val uploadSuccess = when (backend) {
                SyncBackend.GOOGLE_DRIVE -> googleDriveSync.uploadData(encrypted)
                SyncBackend.WEBDAV -> webDavSync.uploadData(encrypted)
                SyncBackend.NONE -> false
            }

            if (uploadSuccess) {
                SyncResult(true, uploaded = localPack.entries.size, message = "同步成功")
            } else {
                SyncResult(false, 0, 0, message = "上传失败")
            }
        } catch (e: Exception) {
            SyncResult(false, 0, 0, message = "同步失败: ${e.message}")
        }
    }

    suspend fun pullFromCloud(syncPassword: CharArray): SyncResult {
        val backend = getActiveBackend() ?: return SyncResult(false, 0, 0, message = "未配置同步后端")

        return try {
            val encrypted = when (backend) {
                SyncBackend.GOOGLE_DRIVE -> googleDriveSync.downloadData()
                SyncBackend.WEBDAV -> webDavSync.downloadData()
                SyncBackend.NONE -> null
            } ?: return SyncResult(false, 0, 0, message = "未找到云端数据")

            val decryptedData = decryptPack(encrypted, syncPassword)
            val packJson = String(decryptedData, Charsets.UTF_8)
            val pack = SyncCategory.fromJson(packJson)

            var imported = 0
            val key = cryptoService.deriveKey(syncPassword, cryptoService.generateSalt())

            for (entry in pack.entries) {
                val existing = passwordEntryDao.getById(entry.id)
                if (existing == null || existing.updatedAt < entry.updatedAt) {
                    val passwordBytes = Base64.getDecoder().decode(entry.password)
                    val passwordNonce = Base64.getDecoder().decode(entry.passwordNonce)

                    passwordEntryDao.insert(
                        PasswordEntryEntity(
                            id = entry.id,
                            title = entry.title,
                            username = entry.username,
                            password = passwordBytes,
                            passwordNonce = passwordNonce,
                            url = entry.url,
                            categoryId = entry.categoryId,
                            favorite = entry.favorite,
                            updatedAt = entry.updatedAt
                        )
                    )
                    imported++
                }
            }

            for (cat in pack.categories) {
                if (categoryDao.getById(cat.id) == null) {
                    categoryDao.insert(CategoryEntity(id = cat.id, name = cat.name, sortOrder = cat.sortOrder))
                }
            }

            SyncResult(true, downloaded = imported, message = "成功下载 $imported 个条目")
        } catch (e: Exception) {
            SyncResult(false, 0, 0, message = "同步失败: ${e.message}")
        }
    }

    private suspend fun buildLocalPack(): SyncDataPack {
        val entries = passwordEntryDao.getAllList()
        val categories = categoryDao.getAllList()

        return SyncDataPack(
            deviceId = deviceId,
            entries = entries.map { entity ->
                SyncEntry(
                    id = entity.id,
                    title = entity.title,
                    username = entity.username,
                    password = Base64.getEncoder().encodeToString(entity.password),
                    passwordNonce = Base64.getEncoder().encodeToString(entity.passwordNonce),
                    url = entity.url,
                    notes = entity.notes?.let { Base64.getEncoder().encodeToString(it) },
                    notesNonce = entity.notesNonce?.let { Base64.getEncoder().encodeToString(it) },
                    categoryId = entity.categoryId,
                    favorite = entity.favorite,
                    updatedAt = entity.updatedAt
                )
            },
            categories = categories.map { cat ->
                SyncCategory(id = cat.id, name = cat.name, sortOrder = cat.sortOrder)
            }
        )
    }

    private fun encryptPack(data: ByteArray, password: CharArray): ByteArray {
        val key = cryptoService.deriveKey(password, cryptoService.generateSalt())
        val nonce = cryptoService.generateNonce()
        val ciphertext = cryptoService.encrypt(data, key, nonce)
        return nonce + ciphertext
    }

    private fun decryptPack(data: ByteArray, password: CharArray): ByteArray {
        val nonce = data.copyOfRange(0, 12)
        val ciphertext = data.copyOfRange(12, data.size)
        val key = cryptoService.deriveKey(password, cryptoService.generateSalt())
        return cryptoService.decrypt(ciphertext, key)
    }

    private fun getSyncPassword(): CharArray? {
        return encryptedPrefs.masterPasswordHash?.toCharArray()
    }

    private fun getActiveBackend(): SyncBackend? {
        return SyncBackend.GOOGLE_DRIVE
    }
}
