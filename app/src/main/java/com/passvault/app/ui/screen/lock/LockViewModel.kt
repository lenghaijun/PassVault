package com.passvault.app.ui.screen.lock

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.passvault.app.data.local.prefs.EncryptedPrefs
import com.passvault.app.data.repository.PasswordRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class LockUiState(
    val password: String = "",
    val error: String? = null,
    val isFirstLaunch: Boolean = true,
    val isUnlocking: Boolean = false,
    val isUnlocked: Boolean = false,
    val attemptsLeft: Int = 10,
    val lockoutSeconds: Int = 0,
    val biometricAvailable: Boolean = false,
    val biometricEnabled: Boolean = false
)

@HiltViewModel
class LockViewModel @Inject constructor(
    private val passwordRepository: PasswordRepository,
    private val encryptedPrefs: EncryptedPrefs,
    private val biometricAuthManager: BiometricAuthManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        LockUiState(
            isFirstLaunch = encryptedPrefs.firstLaunch || !passwordRepository.isMasterPasswordSet()
        )
    )
    val uiState: StateFlow<LockUiState> = _uiState.asStateFlow()
    val biometricManager: BiometricAuthManager = biometricAuthManager

    fun checkBiometric(context: android.content.Context) {
        val available = biometricAuthManager.isBiometricAvailable(context)
        val hasStoredSecret = biometricAuthManager.isBiometricEnabled(context)
        val userEnabled = encryptedPrefs.biometricEnabled
        _uiState.value = _uiState.value.copy(
            biometricAvailable = available,
            biometricEnabled = available && hasStoredSecret && userEnabled
        )
    }

    fun onPasswordChanged(password: String) {
        _uiState.value = _uiState.value.copy(password = password, error = null)
    }

    fun unlockWithPassword() {
        val state = _uiState.value
        if (state.lockoutSeconds > 0 || state.password.isBlank()) return

        _uiState.value = state.copy(isUnlocking = true, error = null)

        viewModelScope.launch {
            val success = withContext(Dispatchers.IO) {
                passwordRepository.unlock(state.password.toCharArray())
            }

            if (success) {
                _uiState.value = _uiState.value.copy(isUnlocking = false, isUnlocked = true)
            } else {
                handleUnlockFailure()
            }
        }
    }

    fun unlockWithBiometric(decryptedPassword: CharArray) {
        _uiState.value = _uiState.value.copy(isUnlocking = true)

        viewModelScope.launch {
            val success = withContext(Dispatchers.IO) {
                passwordRepository.unlock(decryptedPassword)
            }

            if (success) {
                _uiState.value = _uiState.value.copy(isUnlocking = false, isUnlocked = true)
            } else {
                handleUnlockFailure()
            }
        }
    }

    fun setBiometricDataCleared() {
        encryptedPrefs.biometricEnabled = false
        _uiState.value = _uiState.value.copy(
            biometricAvailable = false,
            biometricEnabled = false,
            error = "生物识别数据已失效，请在设置中重新开启"
        )
    }

    private fun handleUnlockFailure() {
        val attempts = encryptedPrefs.failedAttempts
        val remaining = 10 - attempts
        if (remaining <= 0) {
            viewModelScope.launch {
                for (i in 30 downTo 1) {
                    _uiState.value = _uiState.value.copy(lockoutSeconds = i)
                    delay(1000)
                }
                encryptedPrefs.failedAttempts = 0
                _uiState.value = _uiState.value.copy(
                    lockoutSeconds = 0,
                    attemptsLeft = 10,
                    isUnlocking = false,
                    password = ""
                )
            }
        } else {
            _uiState.value = _uiState.value.copy(
                attemptsLeft = remaining,
                isUnlocking = false,
                error = "主密码错误，还剩 $remaining 次尝试",
                password = ""
            )
        }
    }
}
