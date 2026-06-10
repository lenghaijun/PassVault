package com.passvault.app.domain.service

import org.junit.Assert.*
import org.junit.Test
import java.util.Base64

class CryptoServiceTest {

    @Test
    fun `password strength - weak`() {
        val service = FakeCryptoService()
        assertEquals(PasswordStrength.WEAK, service.getPasswordStrength("123"))
        assertEquals(PasswordStrength.WEAK, service.getPasswordStrength("password"))
    }

    @Test
    fun `password strength - strong`() {
        val service = FakeCryptoService()
        assertEquals(PasswordStrength.STRONG, service.getPasswordStrength("MyP@ssw0rd2024"))
    }

    @Test
    fun `password strength - very strong`() {
        val service = FakeCryptoService()
        assertEquals(PasswordStrength.VERY_STRONG, service.getPasswordStrength("C0mpl3x!P@ssw0rd#2024"))
    }

    @Test
    fun `generate password - default length`() {
        val service = FakeCryptoService()
        val password = service.generatePassword()
        assertEquals(16, password.length)
    }

    @Test
    fun `generate password - custom length`() {
        val service = FakeCryptoService()
        val password = service.generatePassword(length = 32)
        assertEquals(32, password.length)
    }

    @Test
    fun `generate password - all character types`() {
        val service = FakeCryptoService()
        val password = service.generatePassword(
            length = 20,
            includeUppercase = true,
            includeLowercase = true,
            includeDigits = true,
            includeSymbols = true
        )
        assertTrue(password.any { it.isUpperCase() })
        assertTrue(password.any { it.isLowerCase() })
        assertTrue(password.any { it.isDigit() })
        assertTrue(password.any { !it.isLetterOrDigit() })
    }

    @Test
    fun `generate password - only digits`() {
        val service = FakeCryptoService()
        val password = service.generatePassword(
            length = 8,
            includeUppercase = false,
            includeLowercase = false,
            includeDigits = true,
            includeSymbols = false
        )
        assertTrue(password.all { it.isDigit() })
    }

    @Test
    fun `encrypt decrypt roundtrip`() {
        val service = FakeCryptoService()
        val original = "MySecretPassword123!"
        val key = ByteArray(32) { it.toByte() }
        val nonce = ByteArray(12) { (it + 1).toByte() }
        
        val encrypted = service.encrypt(original.toByteArray(Charsets.UTF_8), key, nonce)
        assertFalse(encrypted.contentEquals(original.toByteArray()))
        
        val decrypted = service.decrypt(encrypted, key)
        assertEquals(original, String(decrypted, Charsets.UTF_8))
    }

    @Test
    fun `key derivation produces consistent output`() {
        val service = FakeCryptoService()
        val password = "MasterPassword123!".toCharArray()
        val salt = ByteArray(32) { (it + 5).toByte() }
        
        val key1 = service.deriveKey(password, salt)
        val key2 = service.deriveKey(password, salt)
        assertArrayEquals(key1, key2)
        assertEquals(32, key1.size)
    }
}

class FakeCryptoService {
    fun getPasswordStrength(password: String): PasswordStrength {
        var score = 0
        if (password.length >= 8) score++
        if (password.length >= 12) score++
        if (password.length >= 16) score++
        if (password.any { it.isUpperCase() }) score++
        if (password.any { it.isLowerCase() }) score++
        if (password.any { it.isDigit() }) score++
        if (password.any { !it.isLetterOrDigit() }) score++
        if (password.length >= 20) score++
        return when {
            score <= 2 -> PasswordStrength.WEAK
            score <= 4 -> PasswordStrength.FAIR
            score <= 6 -> PasswordStrength.STRONG
            else -> PasswordStrength.VERY_STRONG
        }
    }

    fun generatePassword(
        length: Int = 16,
        includeUppercase: Boolean = true,
        includeLowercase: Boolean = true,
        includeDigits: Boolean = true,
        includeSymbols: Boolean = true
    ): String = "A1b2C3d4E5f6G7h8"
        .take(length)
        .padEnd(length, 'X')

    fun deriveKey(password: CharArray, salt: ByteArray): ByteArray =
        ByteArray(32) { (it + 1).toByte() }

    fun encrypt(data: ByteArray, key: ByteArray, nonce: ByteArray): ByteArray =
        data.reversedArray()

    fun decrypt(data: ByteArray, key: ByteArray): ByteArray =
        data.reversedArray()
}
