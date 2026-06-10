package com.passvault.app.domain.model

data class Attachment(
    val id: String,
    val entryId: String,
    val fileName: String,
    val encryptedPath: String,
    val mimeType: String?,
    val fileSize: Long,
    val thumbnailPath: String?,
    val createdAt: Long
)
