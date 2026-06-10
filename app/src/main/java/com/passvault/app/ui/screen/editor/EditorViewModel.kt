package com.passvault.app.ui.screen.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.passvault.app.data.repository.CategoryRepository
import com.passvault.app.data.repository.PasswordRepository
import com.passvault.app.domain.model.Category
import com.passvault.app.domain.service.CryptoService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class EditorUiState(
    val entryId: String? = null,
    val title: String = "",
    val username: String = "",
    val password: String = "",
    val url: String = "",
    val notes: String = "",
    val selectedCategoryId: String? = null,
    val categories: List<Category> = emptyList(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    val error: String? = null,
    val showPassword: Boolean = false,
    val isEditMode: Boolean = false
)

@HiltViewModel
class EditorViewModel @Inject constructor(
    private val passwordRepository: PasswordRepository,
    private val categoryRepository: CategoryRepository,
    private val cryptoService: CryptoService
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    fun loadEntry(entryId: String?) {
        // Always load categories
        viewModelScope.launch {
            categoryRepository.getAllCategories().collect { cats ->
                _uiState.value = _uiState.value.copy(categories = cats)
            }
        }

        if (entryId != null) {
            _uiState.value = _uiState.value.copy(isLoading = true, isEditMode = true, entryId = entryId)
            viewModelScope.launch {
                val entry = passwordRepository.getPasswordById(entryId)
                entry?.let {
                    _uiState.value = _uiState.value.copy(
                        title = it.title,
                        username = it.username,
                        password = it.password,
                        url = it.url,
                        notes = it.notes,
                        selectedCategoryId = it.categoryId,
                        isLoading = false
                    )
                } ?: run {
                    _uiState.value = _uiState.value.copy(isLoading = false)
                }
            }
        }
    }

    fun onTitleChanged(title: String) { _uiState.value = _uiState.value.copy(title = title) }
    fun onUsernameChanged(username: String) { _uiState.value = _uiState.value.copy(username = username) }
    fun onPasswordChanged(password: String) { _uiState.value = _uiState.value.copy(password = password) }
    fun onUrlChanged(url: String) { _uiState.value = _uiState.value.copy(url = url) }
    fun onNotesChanged(notes: String) { _uiState.value = _uiState.value.copy(notes = notes) }
    fun onCategorySelected(categoryId: String) {
        _uiState.value = _uiState.value.copy(selectedCategoryId = categoryId)
    }
    fun toggleShowPassword() {
        _uiState.value = _uiState.value.copy(showPassword = !_uiState.value.showPassword)
    }

    fun generatePassword() {
        val password = cryptoService.generatePassword()
        _uiState.value = _uiState.value.copy(password = password)
    }

    fun save() {
        val state = _uiState.value
        if (state.title.isBlank()) {
            _uiState.value = state.copy(error = "标题不能为空")
            return
        }
        if (state.password.isBlank()) {
            _uiState.value = state.copy(error = "密码不能为空")
            return
        }

        _uiState.value = state.copy(isSaving = true, error = null)

        viewModelScope.launch {
            try {
                passwordRepository.savePassword(
                    id = state.entryId,
                    title = state.title,
                    username = state.username,
                    password = state.password.toCharArray(),
                    url = state.url.ifBlank { null },
                    notes = state.notes.ifBlank { null },
                    categoryId = state.selectedCategoryId
                )
                _uiState.value = _uiState.value.copy(isSaved = true, isSaving = false)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "保存失败: ${e.message}",
                    isSaving = false
                )
            }
        }
    }
}
