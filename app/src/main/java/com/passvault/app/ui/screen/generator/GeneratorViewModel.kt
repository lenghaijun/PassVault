package com.passvault.app.ui.screen.generator

import androidx.lifecycle.ViewModel
import com.passvault.app.domain.service.CryptoService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

data class GeneratorUiState(
    val password: String = "",
    val length: Int = 16,
    val includeUppercase: Boolean = true,
    val includeLowercase: Boolean = true,
    val includeDigits: Boolean = true,
    val includeSymbols: Boolean = true
)

@HiltViewModel
class GeneratorViewModel @Inject constructor(
    private val cryptoService: CryptoService
) : ViewModel() {

    private val _uiState = MutableStateFlow(GeneratorUiState())
    val uiState: StateFlow<GeneratorUiState> = _uiState.asStateFlow()

    init {
        generate()
    }

    fun generate() {
        val state = _uiState.value
        val password = cryptoService.generatePassword(
            length = state.length,
            includeUppercase = state.includeUppercase,
            includeLowercase = state.includeLowercase,
            includeDigits = state.includeDigits,
            includeSymbols = state.includeSymbols
        )
        _uiState.value = state.copy(password = password)
    }

    fun onLengthChanged(length: Int) {
        _uiState.value = _uiState.value.copy(length = length)
        generate()
    }

    fun onUppercaseChanged(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(includeUppercase = enabled)
        generate()
    }

    fun onLowercaseChanged(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(includeLowercase = enabled)
        generate()
    }

    fun onDigitsChanged(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(includeDigits = enabled)
        generate()
    }

    fun onSymbolsChanged(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(includeSymbols = enabled)
        generate()
    }
}
