package com.passvault.app.domain.usecase.sync

import android.content.Context
import android.net.Uri
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.passvault.app.data.local.db.dao.CategoryDao
import com.passvault.app.data.local.db.dao.PasswordEntryDao
import com.passvault.app.data.local.db.entity.CategoryEntity
import com.passvault.app.data.local.db.entity.PasswordEntryEntity
import com.passvault.app.data.repository.PasswordRepository
import com.passvault.app.domain.service.CryptoService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.runBlocking
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Base64
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ImportUseCase @Inject constructor(
    private val passwordEntryDao: PasswordEntryDao,
    private val categoryDao: CategoryDao,
    private val passwordRepository: PasswordRepository,
    private val cryptoService: CryptoService,
    @ApplicationContext private val context: Context
) {
    data class ImportResult(
        val success: Boolean,
        val imported: Int,
        val skipped: Int,
        val errors: List<String>
    )

    suspend fun importEncryptedJson(uri: Uri, exportPassword: CharArray): ImportResult {
        val key = passwordRepository.getMasterKey() ?: return ImportResult(false, 0, 0, listOf("App is locked"))

        return try {
            val bytes = context.contentResolver.openInputStream(uri)?.readBytes()
                ?: return ImportResult(false, 0, 0, listOf("无法读取文件"))

            val exportKey = cryptoService.deriveKey(exportPassword, cryptoService.generateSalt())
            val decrypted = cryptoService.decrypt(bytes, exportKey)
            val jsonString = String(decrypted, Charsets.UTF_8)
            val root = JsonParser.parseString(jsonString).asJsonObject

            val entriesArray = root.getAsJsonArray("entries")
            var imported = 0
            val errors = mutableListOf<String>()

            for (i in 0 until entriesArray.size()) {
                try {
                    val entry = entriesArray[i].asJsonObject
                    val passwordBytes = Base64.getDecoder().decode(entry.get("password").asString)
                    val passwordNonce = Base64.getDecoder().decode(entry.get("password_nonce").asString)

                    passwordEntryDao.insert(
                        PasswordEntryEntity(
                            id = entry.get("id")?.asString ?: UUID.randomUUID().toString(),
                            title = entry.get("title").asString,
                            username = entry.get("username").asString,
                            password = passwordBytes,
                            passwordNonce = passwordNonce,
                            url = entry.get("url")?.asString?.ifBlank { null },
                            notes = entry.get("notes")?.asString?.let { Base64.getDecoder().decode(it) },
                            notesNonce = entry.get("notes_nonce")?.asString?.let { Base64.getDecoder().decode(it) },
                            categoryId = entry.get("category_id")?.asString?.ifBlank { null },
                            favorite = entry.get("favorite")?.asBoolean ?: false
                        )
                    )
                    imported++
                } catch (e: Exception) {
                    errors.add("条目 ${i + 1}: ${e.message}")
                }
            }

            ImportResult(true, imported, entriesArray.size() - imported, errors)
        } catch (e: Exception) {
            ImportResult(false, 0, 0, listOf("导入失败: ${e.message}"))
        }
    }

    suspend fun importCsv(uri: Uri): ImportResult {
        val key = passwordRepository.getMasterKey() ?: return ImportResult(false, 0, 0, listOf("App is locked"))

        return try {
            val reader = BufferedReader(
                InputStreamReader(context.contentResolver.openInputStream(uri) ?: return ImportResult(false, 0, 0, listOf("无法读取文件")))
            )

            val header = reader.readLine() ?: return ImportResult(false, 0, 0, listOf("CSV 文件为空"))
            val lines = reader.readLines()
            var imported = 0
            val errors = mutableListOf<String>()

            for ((index, line) in lines.withIndex()) {
                val lineNumber = index + 2
                if (line.isBlank()) continue
                try {
                    val parts = parseCsvLine(line)
                    if (parts.size < 3) {
                        errors.add("第 $lineNumber 行: 字段不足")
                        continue
                    }

                    val title = parts.getOrElse(0) { "" }.trim()
                    val username = parts.getOrElse(1) { "" }.trim()
                    val password = parts.getOrElse(2) { "" }.trim()
                    val url = parts.getOrElse(3) { "" }.trim()
                    val notes = parts.getOrElse(4) { "" }.trim()

                    if (title.isBlank() || password.isBlank()) {
                        errors.add("第 $lineNumber 行: 标题或密码为空，跳过")
                        continue
                    }

                    val nonce = cryptoService.generateNonce()
                    val encryptedPassword = cryptoService.encrypt(
                        password.toByteArray(Charsets.UTF_8), key, nonce
                    )

                    val notesEnc: ByteArray?
                    val notesNonce: ByteArray?
                    if (notes.isNotBlank()) {
                        notesNonce = cryptoService.generateNonce()
                        notesEnc = cryptoService.encrypt(notes.toByteArray(Charsets.UTF_8), key, notesNonce)
                    } else {
                        notesEnc = null
                        notesNonce = null
                    }

                    passwordEntryDao.insert(
                        PasswordEntryEntity(
                            id = UUID.randomUUID().toString(),
                            title = title,
                            username = username,
                            password = encryptedPassword,
                            passwordNonce = nonce,
                            url = url.ifBlank { null },
                            notes = notesEnc,
                            notesNonce = notesNonce
                        )
                    )
                    imported++
                } catch (e: Exception) {
                    errors.add("第 $lineNumber 行: ${e.message}")
                }
            }

            ImportResult(true, imported, lines.size - imported - errors.size, errors)
        } catch (e: Exception) {
            ImportResult(false, 0, 0, listOf("导入失败: ${e.message}"))
        }
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false

        for (char in line) {
            when {
                char == '"' && !inQuotes -> inQuotes = true
                char == '"' && inQuotes -> inQuotes = false
                char == ',' && !inQuotes -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(char)
            }
        }
        result.add(current.toString())
        return result
    }
}
