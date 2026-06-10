package com.passvault.app.domain.usecase.sync

import android.content.Context
import android.net.Uri
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.passvault.app.data.local.db.dao.PasswordEntryDao
import com.passvault.app.data.local.db.dao.CategoryDao
import com.passvault.app.data.repository.PasswordRepository
import com.passvault.app.domain.service.CryptoService
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExportUseCase @Inject constructor(
    private val passwordEntryDao: PasswordEntryDao,
    private val categoryDao: CategoryDao,
    private val passwordRepository: PasswordRepository,
    private val cryptoService: CryptoService,
    @ApplicationContext private val context: Context
) {
    data class ExportResult(
        val success: Boolean,
        val entryCount: Int,
        val message: String
    )

    suspend fun exportEncryptedJson(uri: Uri, exportPassword: CharArray): ExportResult {
        val key = passwordRepository.getMasterKey() ?: return ExportResult(false, 0, "App is locked")

        val entries = passwordEntryDao.getAllList()
        val categories = categoryDao.getAllList()

        val entriesJson = entries.map { entity ->
            val decryptedPassword = try {
                cryptoService.decryptString(entity.password, key)
            } catch (e: Exception) { "" }

            val decryptedNotes = try {
                entity.notes?.let { cryptoService.decryptString(it, key) } ?: ""
            } catch (e: Exception) { "" }

            JsonObject().apply {
                addProperty("id", entity.id)
                addProperty("title", entity.title)
                addProperty("username", entity.username)
                addProperty("password", Base64.getEncoder().encodeToString(entity.password))
                addProperty("password_nonce", Base64.getEncoder().encodeToString(entity.passwordNonce))
                addProperty("url", entity.url ?: "")
                addProperty("notes", Base64.getEncoder().encodeToString(entity.notes ?: ByteArray(0)))
                addProperty("notes_nonce", Base64.getEncoder().encodeToString(entity.notesNonce ?: ByteArray(0)))
                addProperty("category_id", entity.categoryId ?: "")
                addProperty("favorite", entity.favorite)
                addProperty("updated_at", entity.updatedAt)
            }
        }

        val categoriesJson = categories.map { cat ->
            JsonObject().apply {
                addProperty("id", cat.id)
                addProperty("name", cat.name)
                addProperty("sort_order", cat.sortOrder)
            }
        }

        val root = JsonObject()
        root.addProperty("version", 1)
        root.addProperty("exported_at", System.currentTimeMillis())
        root.add("entries", Gson().toJsonTree(entriesJson))
        root.add("categories", Gson().toJsonTree(categoriesJson))

        val jsonString = Gson().toJson(root)

        val exportKey = cryptoService.deriveKey(exportPassword, cryptoService.generateSalt())
        val nonce = cryptoService.generateNonce()
        val encrypted = cryptoService.encrypt(jsonString.toByteArray(Charsets.UTF_8), exportKey, nonce)

        val outputData = nonce + encrypted

        return try {
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(outputData)
            }
            ExportResult(true, entries.size, "成功导出 ${entries.size} 个条目")
        } catch (e: Exception) {
            ExportResult(false, 0, "导出失败: ${e.message}")
        }
    }

    suspend fun exportCsv(uri: Uri): ExportResult {
        val key = passwordRepository.getMasterKey() ?: return ExportResult(false, 0, "App is locked")
        val entries = passwordEntryDao.getAllList()

        val csvBuilder = StringBuilder()
        csvBuilder.appendLine("title,username,password,url,notes,category_id,favorite")

        for (entity in entries) {
            val decryptedPassword = try {
                cryptoService.decryptString(entity.password, key)
            } catch (e: Exception) { "" }

            val decryptedNotes = try {
                entity.notes?.let { cryptoService.decryptString(it, key) } ?: ""
            } catch (e: Exception) { "" }

            csvBuilder.appendLine(
                "${escapeCsv(entity.title)},${escapeCsv(entity.username)}," +
                "${escapeCsv(decryptedPassword)},${escapeCsv(entity.url ?: "")}," +
                "${escapeCsv(decryptedNotes)},${escapeCsv(entity.categoryId ?: "")},${entity.favorite}"
            )
        }

        return try {
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(csvBuilder.toString().toByteArray(Charsets.UTF_8))
            }
            ExportResult(true, entries.size, "成功导出 ${entries.size} 个条目 (CSV 明文)")
        } catch (e: Exception) {
            ExportResult(false, 0, "导出失败: ${e.message}")
        }
    }

    private fun escapeCsv(value: String): String {
        return "\"${value.replace("\"", "\"\"")}\""
    }
}
