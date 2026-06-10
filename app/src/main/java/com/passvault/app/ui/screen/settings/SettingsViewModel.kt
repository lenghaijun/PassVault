package com.passvault.app.ui.screen.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import com.passvault.app.data.local.prefs.EncryptedPrefs
import com.passvault.app.data.repository.PasswordRepository
import com.passvault.app.ui.screen.lock.BiometricAuthManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

data class SettingsUiState(
    val biometricEnabled: Boolean = false,
    val lockTimeout: Int = 0,
    val themeMode: Int = 0,
    val passwordCount: Int = 0
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val encryptedPrefs: EncryptedPrefs,
    private val passwordRepository: PasswordRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        _uiState.value = SettingsUiState(
            biometricEnabled = encryptedPrefs.biometricEnabled,
            lockTimeout = encryptedPrefs.lockTimeout,
            themeMode = encryptedPrefs.themeMode
        )
    }

    fun setBiometricEnabled(enabled: Boolean) {
        encryptedPrefs.biometricEnabled = enabled
        refresh()
    }

    fun setLockTimeout(minutes: Int) {
        encryptedPrefs.lockTimeout = minutes
        refresh()
    }

    fun setThemeMode(mode: Int) {
        encryptedPrefs.themeMode = mode
        refresh()
    }

    fun lock() {
        passwordRepository.lock()
    }

    fun verifyAndSaveBiometric(
        password: CharArray,
        context: Context,
        manager: BiometricAuthManager
    ): Boolean {
        val verified = passwordRepository.verifyMasterPassword(password)
        if (verified) {
            manager.saveMasterPasswordForBiometric(context, password)
        }
        return verified
    }
}
