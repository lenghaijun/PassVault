package com.passvault.app.data.local.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "password_entries",
    indices = [
        Index("title"),
        Index("username"),
        Index("url"),
        Index("category_id"),
        Index("favorite")
    ]
)
data class PasswordEntryEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),

    @ColumnInfo(name = "title")
    val title: String,

    @ColumnInfo(name = "username")
    val username: String,

    @ColumnInfo(name = "password")
    val password: ByteArray,

    @ColumnInfo(name = "password_nonce")
    val passwordNonce: ByteArray,

    @ColumnInfo(name = "url")
    val url: String? = null,

    @ColumnInfo(name = "notes")
    val notes: ByteArray? = null,

    @ColumnInfo(name = "notes_nonce")
    val notesNonce: ByteArray? = null,

    @ColumnInfo(name = "category_id")
    val categoryId: String? = null,

    @ColumnInfo(name = "icon_url")
    val iconUrl: String? = null,

    @ColumnInfo(name = "favorite")
    val favorite: Boolean = false,

    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis()
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PasswordEntryEntity) return false
        return id == other.id
    }

    override fun hashCode(): Int = id.hashCode()
}
