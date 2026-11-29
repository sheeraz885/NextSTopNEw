package com.yourteam.nextstop.ui.student

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.yourteam.nextstop.data.repository.StudentRepository
import com.yourteam.nextstop.models.Stop
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class SetupUiState {
    data object Loading : SetupUiState()
    data class Ready(val stops: List<Stop>) : SetupUiState()
    data class Error(val message: String) : SetupUiState()
    data object Saved : SetupUiState()
}

class HomeStopSetupViewModel(
    private val repository: StudentRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<SetupUiState>(SetupUiState.Loading)
    val uiState: StateFlow<SetupUiState> = _uiState.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    init {
        loadAllStops()
    }

    private fun loadAllStops() {
        viewModelScope.launch {
            try {
                val routes = repository.getAllRoutes()
                val stops = routes
                    .flatMap { it.stops }
                    .distinctBy { it.stopName.trim().lowercase() }
                    .sortedBy { it.stopName }
                _uiState.value = SetupUiState.Ready(stops)
            } catch (e: Exception) {
                _uiState.value = SetupUiState.Error(e.message ?: "Failed to load Karachi stops")
            }
        }
    }

    fun saveHomeStop(stopName: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            try {
                val uid = repository.getCurrentUid() ?: return@launch
                repository.setHomeStopId(uid, stopName)
                _uiState.value = SetupUiState.Saved
                onSuccess()
            } catch (e: Exception) {
                _uiState.value = SetupUiState.Error(e.message ?: "Failed to save boarding stop")
            } finally {
                _isSaving.value = false
            }
        }
    }

    class Factory(private val repository: StudentRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeStopSetupViewModel(repository) as T
        }
    }
}
