package com.passvault.app.domain.model

import org.junit.Assert.*
import org.junit.Test

class PasswordEntryTest {

    @Test
    fun `create password entry with required fields`() {
        val entry = PasswordEntry(
            id = "test-id",
            title = "Google",
            username = "user@gmail.com",
            password = "secret123",
            url = "https://google.com",
            notes = "Work account",
            categoryId = "cat-1",
            categoryName = "社交",
            iconUrl = null,
            favorite = false,
            createdAt = 1000L,
            updatedAt = 2000L
        )
        assertEquals("Google", entry.title)
        assertEquals("user@gmail.com", entry.username)
        assertFalse(entry.favorite)
    }

    @Test
    fun `password entry with empty fields`() {
        val entry = PasswordEntry(
            id = "test-id",
            title = "Minimal",
            username = "",
            password = "",
            url = "",
            notes = "",
            categoryId = null,
            categoryName = null,
            iconUrl = null,
            favorite = false,
            createdAt = 0L,
            updatedAt = 0L
        )
        assertEquals("", entry.username)
        assertEquals("", entry.url)
        assertNull(entry.categoryId)
    }
}
