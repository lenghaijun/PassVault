package com.passvault.app.domain.model

data class HealthReport(
    val totalEntries: Int,
    val weakPasswords: List<WeakPasswordEntry>,
    val duplicatePasswords: List<DuplicateGroup>,
    val breachedPasswords: List<BreachedPasswordEntry>,
    val generatedAt: Long = System.currentTimeMillis()
)

data class WeakPasswordEntry(
    val entryId: String,
    val title: String,
    val reason: String
)

data class DuplicateGroup(
    val passwordHash: String,
    val entries: List<DuplicateEntryInfo>
)

data class DuplicateEntryInfo(
    val entryId: String,
    val title: String
)

data class BreachedPasswordEntry(
    val entryId: String,
    val title: String,
    val breachCount: Int
)
