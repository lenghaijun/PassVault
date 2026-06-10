package com.passvault.app.domain.model

data class PasswordEntry(
    val id: String,
    val title: String,
    val username: String,
    val password: String,
    val url: String,
    val notes: String,
    val categoryId: String?,
    val categoryName: String?,
    val iconUrl: String?,
    val favorite: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)
