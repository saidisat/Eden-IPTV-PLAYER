package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.ChannelEntity
import com.example.data.remote.XtreamSeriesDetail
import com.example.data.remote.XtreamVodInfo
import com.example.data.repository.IptvRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class MovieDetailUiState(
    val isLoading: Boolean = true,
    val channel: ChannelEntity? = null,
    val vodInfo: XtreamVodInfo? = null
)

data class SeriesDetailUiState(
    val isLoading: Boolean = true,
    val channel: ChannelEntity? = null,
    val seriesDetail: XtreamSeriesDetail? = null,
    val selectedSeasonNumber: Int = 1,
    val errorMessage: String? = null
)

class DetailViewModel(
    private val repository: IptvRepository
) : ViewModel() {

    private val _movieState = MutableStateFlow(MovieDetailUiState())
    val movieState: StateFlow<MovieDetailUiState> = _movieState.asStateFlow()

    private val _seriesState = MutableStateFlow(SeriesDetailUiState())
    val seriesState: StateFlow<SeriesDetailUiState> = _seriesState.asStateFlow()

    fun loadMovie(channelId: Long) {
        viewModelScope.launch {
            _movieState.value = MovieDetailUiState(isLoading = true)
            val channel = repository.getChannelById(channelId)
            _movieState.value = MovieDetailUiState(isLoading = true, channel = channel)
            if (channel != null) {
                val info = repository.fetchVodDetails(channel)
                val updated = repository.getChannelById(channelId) ?: channel
                _movieState.value = MovieDetailUiState(
                    isLoading = false,
                    channel = updated,
                    vodInfo = info
                )
            } else {
                _movieState.value = MovieDetailUiState(isLoading = false)
            }
        }
    }

    fun loadSeries(channelId: Long) {
        viewModelScope.launch {
            _seriesState.value = SeriesDetailUiState(isLoading = true)
            val channel = repository.getChannelById(channelId)
            if (channel == null) {
                _seriesState.value = SeriesDetailUiState(isLoading = false, errorMessage = "Series not found")
                return@launch
            }
            _seriesState.value = SeriesDetailUiState(isLoading = true, channel = channel)
            val detail = repository.fetchSeriesDetails(channel)
            val firstSeason = detail?.seasons?.firstOrNull()?.seasonNumber ?: 1
            _seriesState.value = SeriesDetailUiState(
                isLoading = false,
                channel = channel,
                seriesDetail = detail,
                selectedSeasonNumber = firstSeason,
                errorMessage = if (detail == null && channel.streamUrl.isBlank()) {
                    "Unable to fetch episodes from server"
                } else null
            )
        }
    }

    fun selectSeason(seasonNumber: Int) {
        _seriesState.value = _seriesState.value.copy(selectedSeasonNumber = seasonNumber)
    }

    fun toggleMovieFavorite() {
        val ch = _movieState.value.channel ?: return
        viewModelScope.launch {
            val nextFav = !ch.isFavorite
            repository.toggleFavorite(ch.id, nextFav)
            _movieState.value = _movieState.value.copy(channel = ch.copy(isFavorite = nextFav))
        }
    }

    fun toggleSeriesFavorite() {
        val ch = _seriesState.value.channel ?: return
        viewModelScope.launch {
            val nextFav = !ch.isFavorite
            repository.toggleFavorite(ch.id, nextFav)
            _seriesState.value = _seriesState.value.copy(channel = ch.copy(isFavorite = nextFav))
        }
    }

    class Factory(
        private val repository: IptvRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DetailViewModel(repository) as T
        }
    }
}
