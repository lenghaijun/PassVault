package com.passvault.app.ui.screen.sync

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.passvault.app.domain.usecase.sync.SyncUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SyncUiState(
    val isSyncing: Boolean = false,
    val syncPassword: String = "",
    val resultMessage: String? = null,
    val isError: Boolean = false,
    val backendType: String = "NONE"
)

@HiltViewModel
class SyncViewModel @Inject constructor(
    private val syncUseCase: SyncUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(SyncUiState())
    val uiState: StateFlow<SyncUiState> = _uiState.asStateFlow()

    fun onSyncPasswordChanged(password: String) {
        _uiState.value = _uiState.value.copy(syncPassword = password)
    }

    fun syncNow() {
        _uiState.value = _uiState.value.copy(isSyncing = true, resultMessage = null)
        viewModelScope.launch {
            val result = syncUseCase.pushToCloud()
            _uiState.value = _uiState.value.copy(
                isSyncing = false,
                resultMessage = result.message,
                isError = !result.success
            )
        }
    }

    fun pullNow() {
        _uiState.value = _uiState.value.copy(isSyncing = true, resultMessage = null)
        viewModelScope.launch {
            val password = _uiState.value.syncPassword.toCharArray()
            val result = syncUseCase.pullFromCloud(password)
            _uiState.value = _uiState.value.copy(
                isSyncing = false,
                resultMessage = result.message,
                isError = !result.success
            )
        }
    }
}
