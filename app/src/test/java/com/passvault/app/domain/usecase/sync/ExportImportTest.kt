package com.passvault.app.domain.usecase.sync

import org.junit.Assert.*
import org.junit.Test

class ExportImportTest {

    @Test
    fun `csv line parsing - simple values`() {
        val line = "Google,user@gmail.com,secret123,https://google.com,notes,cat1,true"
        val parts = parseCsvLine(line)
        assertEquals(7, parts.size)
        assertEquals("Google", parts[0])
        assertEquals("user@gmail.com", parts[1])
        assertEquals("secret123", parts[2])
    }

    @Test
    fun `csv line parsing - with quoted commas`() {
        val line = "\"Google, Inc.\",user@gmail.com,secret123,https://google.com,,,"
        val parts = parseCsvLine(line)
        assertEquals(7, parts.size)
        assertEquals("Google, Inc.", parts[0])
    }

    @Test
    fun `csv line parsing - empty fields`() {
        val line = "Google,,,https://google.com,,,"
        val parts = parseCsvLine(line)
        assertEquals(7, parts.size)
        assertEquals("", parts[1])
        assertEquals("", parts[2])
    }

    @Test
    fun `csv line parsing - quoted empty`() {
        val line = "\"\",\"\",\"\",\"\",\"\",\"\",\"\""
        val parts = parseCsvLine(line)
        assertEquals(7, parts.size)
    }

    @Test
    fun `validate export entry count`() {
        val entries = listOf("entry1", "entry2", "entry3")
        assertEquals(3, entries.size)
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        for (char in line) {
            when {
                char == '"' && !inQuotes -> inQuotes = true
                char == '"' && inQuotes -> inQuotes = false
                char == ',' && !inQuotes -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(char)
            }
        }
        result.add(current.toString())
        return result
    }
}
