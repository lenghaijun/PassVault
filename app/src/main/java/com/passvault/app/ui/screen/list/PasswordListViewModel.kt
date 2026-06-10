package com.passvault.app.ui.screen.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.passvault.app.data.repository.CategoryRepository
import com.passvault.app.data.repository.PasswordRepository
import com.passvault.app.domain.model.Category
import com.passvault.app.domain.model.PasswordEntry
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PasswordListUiState(
    val passwords: List<PasswordEntry> = emptyList(),
    val categories: List<Category> = emptyList(),
    val searchQuery: String = "",
    val selectedCategoryId: String? = null,
    val showFavoritesOnly: Boolean = false,
    val isLoading: Boolean = true,
    val isEmpty: Boolean = false
)

@HiltViewModel
class PasswordListViewModel @Inject constructor(
    private val passwordRepository: PasswordRepository,
    private val categoryRepository: CategoryRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PasswordListUiState())
    val uiState: StateFlow<PasswordListUiState> = _uiState.asStateFlow()

    private var passwordJob: Job? = null

    init {
        loadCategories()
        subscribePasswordFlow()
    }

    private fun loadCategories() {
        viewModelScope.launch {
            categoryRepository.ensureDefaults()
            categoryRepository.getAllCategories().collectLatest { categories ->
                _uiState.value = _uiState.value.copy(categories = categories)
            }
        }
    }

    private fun subscribePasswordFlow() {
        passwordJob?.cancel()
        passwordJob = viewModelScope.launch {
            val state = _uiState.value
            val flow = resolvePasswordFlow(state)
            flow.collectLatest { passwords ->
                _uiState.value = _uiState.value.copy(
                    passwords = passwords,
                    isLoading = false,
                    isEmpty = passwords.isEmpty()
                )
            }
        }
    }

    private fun resolvePasswordFlow(state: PasswordListUiState) = when {
        state.searchQuery.isNotBlank() ->
            passwordRepository.searchPasswords(state.searchQuery)
        state.showFavoritesOnly ->
            passwordRepository.getFavoritePasswords()
        state.selectedCategoryId != null ->
            passwordRepository.getPasswordsByCategory(state.selectedCategoryId!!)
        else ->
            passwordRepository.getAllPasswords()
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.value = _uiState.value.copy(searchQuery = query, isLoading = query.isNotBlank())
        subscribePasswordFlow()
    }

    fun onCategorySelected(categoryId: String?) {
        val current = _uiState.value
        val newSelection = if (current.selectedCategoryId == categoryId) null else categoryId
        _uiState.value = current.copy(
            selectedCategoryId = newSelection,
            searchQuery = "",
            isLoading = true
        )
        subscribePasswordFlow()
    }

    fun onToggleFavorites() {
        val showFav = !_uiState.value.showFavoritesOnly
        _uiState.value = _uiState.value.copy(
            showFavoritesOnly = showFav,
            searchQuery = "",
            selectedCategoryId = null,
            isLoading = true
        )
        subscribePasswordFlow()
    }

    fun lock() {
        passwordRepository.lock()
    }
}
