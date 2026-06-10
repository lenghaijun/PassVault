package com.passvault.app.ui.screen.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.passvault.app.data.local.prefs.EncryptedPrefs
import com.passvault.app.data.repository.CategoryRepository
import com.passvault.app.data.repository.PasswordRepository
import com.passvault.app.domain.service.CryptoService
import com.passvault.app.domain.service.PasswordStrength
import com.passvault.app.ui.screen.lock.BiometricAuthManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SetupUiState(
    val masterPassword: String = "",
    val confirmPassword: String = "",
    val error: String? = null,
    val passwordStrength: PasswordStrength = PasswordStrength.WEAK,
    val isSettingUp: Boolean = false,
    val isComplete: Boolean = false
)

@HiltViewModel
class SetupViewModel @Inject constructor(
    private val passwordRepository: PasswordRepository,
    private val categoryRepository: CategoryRepository,
    private val cryptoService: CryptoService,
    private val biometricAuthManager: BiometricAuthManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(SetupUiState())
    val uiState: StateFlow<SetupUiState> = _uiState.asStateFlow()

    fun onMasterPasswordChanged(password: String) {
        val strength = cryptoService.getPasswordStrength(password)
        _uiState.value = _uiState.value.copy(
            masterPassword = password,
            passwordStrength = strength,
            error = null
        )
    }

    fun onConfirmPasswordChanged(confirm: String) {
        _uiState.value = _uiState.value.copy(
            confirmPassword = confirm,
            error = null
        )
    }

    fun setupMasterPassword() {
        val state = _uiState.value
        if (state.masterPassword.length < 8) {
            _uiState.value = state.copy(error = "主密码至少需要 8 位字符")
            return
        }
        if (state.masterPassword != state.confirmPassword) {
            _uiState.value = state.copy(error = "两次输入的密码不一致")
            return
        }
        if (!state.masterPassword.any { it.isUpperCase() } ||
            !state.masterPassword.any { it.isLowerCase() } ||
            !state.masterPassword.any { it.isDigit() }
        ) {
            _uiState.value = state.copy(error = "主密码需包含大小写字母和数字")
            return
        }

        _uiState.value = state.copy(isSettingUp = true, error = null)

        viewModelScope.launch {
            try {
                val salt = cryptoService.generateSalt()
                passwordRepository.setupMasterPassword(
                    state.masterPassword.toCharArray(), salt
                )
                cryptoService.storeMasterKeyInKeystore(
                    cryptoService.deriveKey(state.masterPassword.toCharArray(), salt)
                )
                categoryRepository.initializeDefaultCategories()
                _uiState.value = _uiState.value.copy(isComplete = true, isSettingUp = false)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "设置失败: ${e.message}",
                    isSettingUp = false
                )
            }
        }
    }
}
