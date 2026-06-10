package com.passvault.app.data.remote.sync

import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WebDavSync @Inject constructor() {

    private var serverUrl: String = ""
    private var username: String = ""
    private var password: String = ""

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    fun configure(serverUrl: String, username: String, password: String) {
        this.serverUrl = serverUrl.trimEnd('/')
        this.username = username
        this.password = password
    }

    suspend fun uploadData(encryptedData: ByteArray): Boolean {
        if (serverUrl.isBlank()) return false

        return try {
            val url = "$serverUrl/passvault/sync.enc"
            val body = encryptedData.toRequestBody("application/octet-stream".toMediaType())

            val request = Request.Builder()
                .url(url)
                .put(body)
                .header("Authorization", Credentials.basic(username, password))
                .build()

            val response = client.newCall(request).execute()
            response.isSuccessful || response.code == 201 || response.code == 204
        } catch (e: Exception) {
            false
        }
    }

    suspend fun downloadData(): ByteArray? {
        if (serverUrl.isBlank()) return null

        return try {
            val url = "$serverUrl/passvault/sync.enc"

            val request = Request.Builder()
                .url(url)
                .get()
                .header("Authorization", Credentials.basic(username, password))
                .build()

            val response = client.newCall(request).execute()
            if (response.isSuccessful) {
                response.body?.bytes()
            } else null
        } catch (e: Exception) {
            null
        }
    }

    suspend fun getLastModifiedTime(): Long? {
        if (serverUrl.isBlank()) return null

        return try {
            val url = "$serverUrl/passvault/sync.enc"

            val propfindBody = """
                <?xml version="1.0"?>
                <d:propfind xmlns:d="DAV:">
                  <d:prop>
                    <d:getlastmodified/>
                  </d:prop>
                </d:propfind>
            """.trimIndent()

            val request = Request.Builder()
                .url(url)
                .method("PROPFIND", propfindBody.toRequestBody("application/xml".toMediaType()))
                .header("Authorization", Credentials.basic(username, password))
                .header("Depth", "0")
                .build()

            val response = client.newCall(request).execute()
            if (response.isSuccessful) {
                val body = response.body?.string() ?: ""
                val regex = Regex("<d:getlastmodified>(.*?)</d:getlastmodified>")
                regex.find(body)?.groupValues?.get(1)?.let {
                    java.text.SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", java.util.Locale.US).parse(it)?.time
                }
            } else null
        } catch (e: Exception) {
            null
        }
    }

    fun isConfigured(): Boolean = serverUrl.isNotBlank()
}
