package com.waveanime.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.waveanime.data.api.ApiClient
import com.waveanime.data.model.HomeResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Success(val data: HomeResponse) : HomeUiState
    data class Error(val message: String) : HomeUiState
}

class HomeViewModel : ViewModel() {
    private val _uiState = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val uiState = _uiState.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing = _isRefreshing.asStateFlow()

    private var fetchJob: Job? = null

    init {
        fetchHome()
    }

    fun fetchHome() = loadHome(isPullRefresh = false)

    fun refresh() = loadHome(isPullRefresh = true)

    private fun loadHome(isPullRefresh: Boolean) {
        fetchJob?.cancel()
        fetchJob = viewModelScope.launch {
            if (isPullRefresh) {
                _isRefreshing.value = true
            } else {
                _uiState.value = HomeUiState.Loading
            }
            try {
                val response = ApiClient.getHome()
                _uiState.value = HomeUiState.Success(response)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isPullRefresh || _uiState.value !is HomeUiState.Success) {
                    _uiState.value = HomeUiState.Error(ApiClient.toUserMessage(e))
                }
            } finally {
                if (isPullRefresh) {
                    _isRefreshing.value = false
                }
            }
        }
    }
}
