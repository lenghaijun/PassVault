package com.passvault.app.ui.screen.health

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.passvault.app.data.repository.HealthRepository
import com.passvault.app.domain.model.HealthReport
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HealthUiState(
    val report: HealthReport? = null,
    val isLoading: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class HealthViewModel @Inject constructor(
    private val healthRepository: HealthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(HealthUiState())
    val uiState: StateFlow<HealthUiState> = _uiState.asStateFlow()

    fun loadReport() {
        _uiState.value = HealthUiState(isLoading = true)
        viewModelScope.launch {
            try {
                val report = healthRepository.getFullReport()
                _uiState.value = HealthUiState(report = report)
            } catch (e: Exception) {
                _uiState.value = HealthUiState(error = "检查失败: ${e.message}")
            }
        }
    }
}
