package com.passvault.app.data.remote.api

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.logging.HttpLoggingInterceptor
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HibpApi @Inject constructor() {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .addInterceptor(HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.NONE
        })
        .build()

    suspend fun checkPassword(password: String): Int {
        val sha1Hash = sha1(password).uppercase()
        val prefix = sha1Hash.take(5)
        val suffix = sha1Hash.drop(5)

        val request = Request.Builder()
            .url("https://api.pwnedpasswords.com/range/$prefix")
            .addHeader("User-Agent", "PassVault-Android")
            .build()

        return try {
            val response = client.newCall(request).execute()
            if (response.isSuccessful) {
                val body = response.body?.string() ?: return 0
                body.lines().forEach { line ->
                    val parts = line.split(":")
                    if (parts.size == 2 && parts[0].trim().equals(suffix, ignoreCase = true)) {
                        return parts[1].trim().toIntOrNull() ?: 0
                    }
                }
                0
            } else {
                0
            }
        } catch (e: Exception) {
            -1
        }
    }

    private fun sha1(input: String): String {
        val digest = MessageDigest.getInstance("SHA-1")
        val hashBytes = digest.digest(input.toByteArray(Charsets.UTF_8))
        return hashBytes.joinToString("") { "%02x".format(it) }
    }
}
