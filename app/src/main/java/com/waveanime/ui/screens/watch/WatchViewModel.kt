package com.waveanime.ui.screens.watch

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.waveanime.data.api.ApiClient
import com.waveanime.data.model.EpisodeDetailResponse
import com.waveanime.data.model.EpisodeProgression
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface WatchUiState {
    data object Loading : WatchUiState
    data class Success(
        val data: EpisodeDetailResponse,
        val progression: EpisodeProgression? = null
    ) : WatchUiState
    data class Error(val message: String) : WatchUiState
}

class WatchViewModel : ViewModel() {
    private val _uiState = MutableStateFlow<WatchUiState>(WatchUiState.Loading)
    val uiState = _uiState.asStateFlow()

    private var currentEpisodeId: String? = null
    private var currentSignedIn: Boolean = false
    private var fetchJob: Job? = null

    fun loadEpisode(episodeId: String, isSignedIn: Boolean) {
        if (currentEpisodeId == episodeId && _uiState.value is WatchUiState.Success) return
        currentEpisodeId = episodeId
        currentSignedIn = isSignedIn
        fetchEpisode(episodeId, isSignedIn)
    }

    fun retry() {
        currentEpisodeId?.let { fetchEpisode(it, currentSignedIn) }
    }

    private fun fetchEpisode(episodeId: String, isSignedIn: Boolean) {
        fetchJob?.cancel()
        fetchJob = viewModelScope.launch {
            _uiState.value = WatchUiState.Loading
            try {
                val result = coroutineScope {
                    val detailDeferred = async { ApiClient.getEpisodeDetail(episodeId) }
                    val progressionDeferred = if (isSignedIn) {
                        async {
                            try {
                                ApiClient.getEpisodeProgression(episodeId)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                null
                            }
                        }
                    } else {
                        null
                    }
                    WatchUiState.Success(
                        data = detailDeferred.await(),
                        progression = progressionDeferred?.await()
                    )
                }
                _uiState.value = result
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = WatchUiState.Error(ApiClient.toUserMessage(e))
            }
        }
    }

    fun saveProgression(
        episodeId: String,
        audio: String,
        subtitle: String?,
        timeSeconds: Int
    ) {
        viewModelScope.launch {
            try {
                ApiClient.saveEpisodeProgression(
                    episodeId = episodeId,
                    audio = audio,
                    subtitle = subtitle,
                    timeSeconds = timeSeconds
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Transient network error while syncing progression; next tick will retry
            }
        }
    }
}
