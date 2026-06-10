package com.passvault.app.domain.usecase.password

import android.content.Context
import android.net.Uri
import com.passvault.app.data.local.db.dao.AttachmentDao
import com.passvault.app.data.local.db.entity.AttachmentEntity
import com.passvault.app.data.repository.PasswordRepository
import com.passvault.app.domain.service.CryptoService
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SaveAttachmentUseCase @Inject constructor(
    private val attachmentDao: AttachmentDao,
    private val passwordRepository: PasswordRepository,
    private val cryptoService: CryptoService,
    @ApplicationContext private val context: Context
) {
    data class SaveAttachmentResult(
        val success: Boolean,
        val attachmentId: String? = null,
        val error: String? = null
    )

    suspend fun saveAttachment(
        entryId: String,
        uri: Uri,
        fileName: String,
        mimeType: String?,
        fileSize: Long
    ): SaveAttachmentResult {
        val key = passwordRepository.getMasterKey()
            ?: return SaveAttachmentResult(false, error = "App is locked")

        return try {
            val attachmentDir = File(context.filesDir, "attachments")
            if (!attachmentDir.exists()) attachmentDir.mkdirs()

            val attachmentId = UUID.randomUUID().toString()
            val encryptedFileName = "$attachmentId.enc"
            val encryptedFile = File(attachmentDir, encryptedFileName)

            val inputStream = context.contentResolver.openInputStream(uri)
                ?: return SaveAttachmentResult(false, error = "无法读取文件")

            val fileData = inputStream.readBytes()
            inputStream.close()

            val nonce = cryptoService.generateNonce()
            val encrypted = cryptoService.encrypt(fileData, key, nonce)

            val outputData = nonce + encrypted
            encryptedFile.writeBytes(outputData)

            attachmentDao.insert(
                AttachmentEntity(
                    id = attachmentId,
                    entryId = entryId,
                    fileName = fileName,
                    encryptedPath = encryptedFile.absolutePath,
                    mimeType = mimeType,
                    fileSize = fileSize
                )
            )

            SaveAttachmentResult(true, attachmentId = attachmentId)
        } catch (e: Exception) {
            SaveAttachmentResult(false, error = "保存附件失败: ${e.message}")
        }
    }

    suspend fun getAttachmentData(attachmentId: String): ByteArray? {
        val key = passwordRepository.getMasterKey() ?: return null
        val attachment = attachmentDao.getById(attachmentId) ?: return null

        return try {
            val file = File(attachment.encryptedPath)
            if (!file.exists()) return null

            val data = file.readBytes()
            val nonce = data.copyOfRange(0, 12)
            val ciphertext = data.copyOfRange(12, data.size)

            cryptoService.decrypt(ciphertext, key)
        } catch (e: Exception) {
            null
        }
    }

    suspend fun deleteAttachmentFile(attachmentId: String) {
        val attachment = attachmentDao.getById(attachmentId) ?: return
        try {
            File(attachment.encryptedPath).delete()
        } catch (e: Exception) {
            // Ignore file deletion errors
        }
        attachmentDao.deleteById(attachmentId)
    }
}
