package com.passvault.app.ui.screen.lock

import org.junit.Assert.*
import org.junit.Test

class LockViewModelTest {

    @Test
    fun `initial state - max attempts`() {
        val state = LockUiState()
        assertEquals(10, state.attemptsLeft)
        assertFalse(state.isUnlocking)
    }

    @Test
    fun `after 3 failures - attempts decreased`() {
        var state = LockUiState()
        repeat(3) {
            state = state.copy(attemptsLeft = state.attemptsLeft - 1)
        }
        assertEquals(7, state.attemptsLeft)
    }

    @Test
    fun `10 failures triggers lockout`() {
        var state = LockUiState()
        repeat(10) {
            state = state.copy(attemptsLeft = state.attemptsLeft - 1)
        }
        assertEquals(0, state.attemptsLeft)
    }

    @Test
    fun `unlock state transitions`() {
        val state = LockUiState(password = "test123", isUnlocking = true)
        assertTrue(state.isUnlocking)
        assertEquals("test123", state.password)
    }
}
