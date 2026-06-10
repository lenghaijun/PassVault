package com.passvault.app.domain.service

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CryptoService @Inject constructor(
    private val context: Context
) {
    companion object {
        private const val KEYSTORE_URI = "android-keystore://passvault_master_key"
        private const val PBKDF2_ITERATIONS = 120_000
        private const val KEY_LENGTH = 256
        private const val NONCE_LENGTH = 12
        private const val GCM_TAG_LENGTH = 128
    }

    private val secureRandom = SecureRandom()

    fun deriveKey(password: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password, salt, PBKDF2_ITERATIONS, KEY_LENGTH)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val key = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return key
    }

    fun generateSalt(): ByteArray {
        val salt = ByteArray(32)
        secureRandom.nextBytes(salt)
        return salt
    }

    fun generateNonce(): ByteArray {
        val nonce = ByteArray(NONCE_LENGTH)
        secureRandom.nextBytes(nonce)
        return nonce
    }

    fun encrypt(plaintext: ByteArray, key: ByteArray, nonce: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val keySpec = SecretKeySpec(key, "AES")
        val gcmSpec = GCMParameterSpec(GCM_TAG_LENGTH, nonce)
        cipher.init(Cipher.ENCRYPT_MODE, keySpec, gcmSpec)
        return nonce + cipher.doFinal(plaintext)
    }

    fun decrypt(ciphertext: ByteArray, key: ByteArray): ByteArray {
        val nonce = ciphertext.copyOfRange(0, NONCE_LENGTH)
        val encrypted = ciphertext.copyOfRange(NONCE_LENGTH, ciphertext.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val keySpec = SecretKeySpec(key, "AES")
        val gcmSpec = GCMParameterSpec(GCM_TAG_LENGTH, nonce)
        cipher.init(Cipher.DECRYPT_MODE, keySpec, gcmSpec)
        return cipher.doFinal(encrypted)
    }

    fun encryptString(plaintext: String, key: ByteArray): Pair<ByteArray, ByteArray> {
        val nonce = generateNonce()
        val ciphertext = encrypt(plaintext.toByteArray(Charsets.UTF_8), key, nonce)
        return Pair(ciphertext, nonce)
    }

    fun decryptString(ciphertext: ByteArray, key: ByteArray): String {
        val plaintext = decrypt(ciphertext, key)
        return String(plaintext, Charsets.UTF_8)
    }

    fun clearSecureBytes(data: ByteArray) {
        java.util.Arrays.fill(data, 0.toByte())
    }

    fun clearSecureChars(data: CharArray) {
        java.util.Arrays.fill(data, '\u0000')
    }

    fun storeMasterKeyInKeystore(keyData: ByteArray) {
        val keyStore = KeyStore.getInstance("AndroidKeyStore")
        keyStore.load(null)

        val keyGenerator = javax.crypto.KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore"
        )

        val spec = KeyGenParameterSpec.Builder(
            "passvault_master_key",
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(false)
            .build()

        keyGenerator.init(spec)
        keyGenerator.generateKey()
    }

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
    ): String {
        val charPool = buildString {
            if (includeUppercase) append("ABCDEFGHIJKLMNOPQRSTUVWXYZ")
            if (includeLowercase) append("abcdefghijklmnopqrstuvwxyz")
            if (includeDigits) append("0123456789")
            if (includeSymbols) append("!@#$%^&*()_+-=[]{}|;:,.<>?")
        }

        if (charPool.isEmpty()) return ""

        var password = (1..length)
            .map { charPool[secureRandom.nextInt(charPool.length)] }
            .joinToString("")

        if (includeUppercase && !password.any { it.isUpperCase() }) {
            password = password.dropLast(1) + "A"
        }
        if (includeDigits && !password.any { it.isDigit() }) {
            password = password.dropLast(1) + "1"
        }
        if (includeSymbols && !password.any { !it.isLetterOrDigit() }) {
            password = password.dropLast(1) + "!"
        }

        return password
    }
}

enum class PasswordStrength {
    WEAK, FAIR, STRONG, VERY_STRONG
}
