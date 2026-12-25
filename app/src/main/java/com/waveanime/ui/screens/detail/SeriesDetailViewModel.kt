package com.waveanime.ui.screens.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.waveanime.data.api.ApiClient
import com.waveanime.data.model.SeriesDetailResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface SeriesDetailUiState {
    data object Loading : SeriesDetailUiState
    data class Success(val data: SeriesDetailResponse) : SeriesDetailUiState
    data class Error(val message: String) : SeriesDetailUiState
}

class SeriesDetailViewModel : ViewModel() {
    private val _uiState = MutableStateFlow<SeriesDetailUiState>(SeriesDetailUiState.Loading)
    val uiState = _uiState.asStateFlow()

    private var currentSerieId: String? = null
    private var fetchJob: Job? = null

    fun loadSeries(serieId: String) {
        if (currentSerieId == serieId && _uiState.value is SeriesDetailUiState.Success) return
        currentSerieId = serieId
        fetchDetail(serieId)
    }

    fun retry() {
        currentSerieId?.let { fetchDetail(it) }
    }

    private fun fetchDetail(serieId: String) {
        fetchJob?.cancel()
        fetchJob = viewModelScope.launch {
            _uiState.value = SeriesDetailUiState.Loading
            try {
                val detail = ApiClient.getSeriesDetail(serieId)
                _uiState.value = SeriesDetailUiState.Success(detail)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = SeriesDetailUiState.Error(ApiClient.toUserMessage(e))
            }
        }
    }
}
