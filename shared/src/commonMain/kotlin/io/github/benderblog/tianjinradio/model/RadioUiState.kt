package io.github.benderblog.tianjinradio.model

object PlaybackStatus {
    const val FETCHING = "fetching"
    const val BUFFERING = "buffering"
    const val PLAYING = "playing"
    const val PAUSED = "paused"
    const val FAILED = "failed"
}

data class RadioUiState(
    val station: RadioStation = tianjinRadioStations.first(),
    val connected: Boolean = false,
    val isPlaying: Boolean = false,
    val playWhenReady: Boolean = false,
    val status: String = PlaybackStatus.PAUSED,
    val offline: Boolean = false,
    val error: String? = null,
    val program: String? = null,
    val speechAvailable: Boolean = false,
    val speechEnabled: Boolean = false,
    val speechStatus: String? = null,
    val speechText: String? = null,
    val speechProgress: Int = 0,
)
