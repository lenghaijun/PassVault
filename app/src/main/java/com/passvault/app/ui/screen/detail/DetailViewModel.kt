package com.passvault.app.ui.screen.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.passvault.app.data.repository.PasswordRepository
import com.passvault.app.domain.model.PasswordEntry
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DetailUiState(
    val entry: PasswordEntry? = null,
    val isLoading: Boolean = true,
    val showPassword: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class DetailViewModel @Inject constructor(
    private val passwordRepository: PasswordRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(DetailUiState())
    val uiState: StateFlow<DetailUiState> = _uiState.asStateFlow()

    fun loadEntry(entryId: String) {
        viewModelScope.launch {
            val entry = passwordRepository.getPasswordById(entryId)
            _uiState.value = _uiState.value.copy(
                entry = entry,
                isLoading = false
            )
        }
    }

    fun toggleShowPassword() {
        _uiState.value = _uiState.value.copy(
            showPassword = !_uiState.value.showPassword
        )
    }

    fun deleteEntry(onDeleted: () -> Unit) {
        viewModelScope.launch {
            _uiState.value.entry?.let { entry ->
                passwordRepository.deletePassword(entry.id)
                onDeleted()
            }
        }
    }

    fun copyToClipboard(text: String) {
        // Clipboard handled at platform level
    }
}
