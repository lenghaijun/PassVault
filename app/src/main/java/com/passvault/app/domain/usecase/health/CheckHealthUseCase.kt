package com.passvault.app.domain.usecase.health

import com.passvault.app.data.local.db.dao.PasswordEntryDao
import com.passvault.app.data.repository.PasswordRepository
import com.passvault.app.domain.model.*
import com.passvault.app.domain.service.CryptoService
import com.passvault.app.domain.service.PasswordStrength
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CheckHealthUseCase @Inject constructor(
    private val passwordEntryDao: PasswordEntryDao,
    private val passwordRepository: PasswordRepository,
    private val cryptoService: CryptoService
) {
    suspend fun checkWeakPasswords(): List<WeakPasswordEntry> {
        val key = passwordRepository.getMasterKey() ?: return emptyList()
        val entities = passwordEntryDao.getAllList()
        val weakList = mutableListOf<WeakPasswordEntry>()

        for (entity in entities) {
            try {
                val decrypted = cryptoService.decryptString(entity.password, key)
                val strength = cryptoService.getPasswordStrength(decrypted)
                if (strength == PasswordStrength.WEAK || strength == PasswordStrength.FAIR) {
                    val reason = when {
                        decrypted.length < 8 -> "密码长度不足 (${decrypted.length} 位)"
                        decrypted.all { it.isDigit() } -> "仅包含数字"
                        !decrypted.any { it.isUpperCase() } -> "缺少大写字母"
                        !decrypted.any { !it.isLetterOrDigit() } -> "缺少特殊字符"
                        else -> "密码强度: $strength"
                    }
                    weakList.add(WeakPasswordEntry(entity.id, entity.title, reason))
                }
            } catch (e: Exception) {
                // Skip decryption errors
            }
        }
        return weakList
    }

    suspend fun checkDuplicatePasswords(): List<DuplicateGroup> {
        val key = passwordRepository.getMasterKey() ?: return emptyList()
        val entities = passwordEntryDao.getAllList()
        val hashGroups = mutableMapOf<String, MutableList<DuplicateEntryInfo>>()

        for (entity in entities) {
            try {
                val decrypted = cryptoService.decryptString(entity.password, key)
                val hash = sha1(decrypted)
                hashGroups.getOrPut(hash) { mutableListOf() }
                    .add(DuplicateEntryInfo(entity.id, entity.title))
            } catch (e: Exception) {
                // Skip
            }
        }

        return hashGroups
            .filter { it.value.size > 1 }
            .map { (hash, entries) -> DuplicateGroup(hash, entries) }
    }

    suspend fun generateFullReport(): HealthReport {
        val weak = checkWeakPasswords()
        val dupes = checkDuplicatePasswords()
        val total = passwordEntryDao.count()

        return HealthReport(
            totalEntries = total,
            weakPasswords = weak,
            duplicatePasswords = dupes,
            breachedPasswords = emptyList()
        )
    }

    private fun sha1(input: String): String {
        val digest = MessageDigest.getInstance("SHA-1")
        val hashBytes = digest.digest(input.toByteArray(Charsets.UTF_8))
        return hashBytes.joinToString("") { "%02x".format(it) }
    }
}
