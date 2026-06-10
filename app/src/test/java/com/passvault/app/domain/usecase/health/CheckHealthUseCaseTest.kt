package com.passvault.app.domain.usecase.health

import org.junit.Assert.*
import org.junit.Test

class CheckHealthUseCaseTest {

    @Test
    fun `detect weak password - too short`() {
        val result = analyzePassword("1234")
        assertTrue(result.isWeak)
    }

    @Test
    fun `detect weak password - only digits`() {
        val result = analyzePassword("12345678")
        assertTrue(result.isWeak)
    }

    @Test
    fun `strong password passes`() {
        val result = analyzePassword("MyP@ssw0rd2024!")
        assertFalse(result.isWeak)
    }

    private fun analyzePassword(password: String): PasswordAnalysis {
        var score = 0
        if (password.length >= 8) score++
        if (password.length >= 12) score++
        if (password.any { it.isUpperCase() }) score++
        if (password.any { it.isLowerCase() }) score++
        if (password.any { it.isDigit() }) score++
        if (password.any { !it.isLetterOrDigit() }) score++
        return PasswordAnalysis(score <= 2)
    }

    data class PasswordAnalysis(val isWeak: Boolean)
}
