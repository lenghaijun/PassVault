package com.passvault.app.data.remote.sync

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName

data class SyncDataPack(
    val version: Int = 1,
    @SerializedName("device_id") val deviceId: String,
    val timestamp: Long = System.currentTimeMillis(),
    val entries: List<SyncEntry>,
    val categories: List<SyncCategory>,
    @SerializedName("deleted_ids") val deletedIds: List<String> = emptyList()
)

data class SyncEntry(
    val id: String,
    val title: String,
    val username: String,
    val password: String,
    @SerializedName("password_nonce") val passwordNonce: String,
    val url: String? = null,
    val notes: String? = null,
    @SerializedName("notes_nonce") val notesNonce: String? = null,
    @SerializedName("category_id") val categoryId: String? = null,
    val favorite: Boolean = false,
    @SerializedName("updated_at") val updatedAt: Long
)

data class SyncCategory(
    val id: String,
    val name: String,
    @SerializedName("sort_order") val sortOrder: Int = 0
) {
    companion object {
        fun toJson(pack: SyncDataPack): String = Gson().toJson(pack)
        fun fromJson(json: String): SyncDataPack = Gson().fromJson(json, SyncDataPack::class.java)
    }
}
