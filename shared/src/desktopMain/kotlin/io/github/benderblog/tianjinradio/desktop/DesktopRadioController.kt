package io.github.benderblog.tianjinradio.desktop

import io.github.benderblog.tianjinradio.model.PlaybackStatus
import io.github.benderblog.tianjinradio.model.RadioStation
import io.github.benderblog.tianjinradio.model.RadioUiState
import io.github.benderblog.tianjinradio.model.tianjinRadioStations
import io.github.benderblog.tianjinradio.repository.RadioApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.Closeable
import java.time.LocalDate
import kotlinx.datetime.toKotlinLocalDate
import java.util.concurrent.Executors

class DesktopRadioController : Closeable {
    private val dispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val api = RadioApi()
    private val mutableState = MutableStateFlow(RadioUiState())
    val state = mutableState.asStateFlow()
    private var request: Job? = null
    private var watchdog: Job? = null
    private var programJob: Job? = null
    private var wantsPlayback = false
    private var retries = 0
    private val player = runCatching {
        NativePlayer(scope) { event -> scope.launch { onPlayerEvent(event) } }
    }.getOrNull()

    init {
        mutableState.update { it.copy(connected = player != null, error = if (player == null) "connection_failed" else null) }
        updateProgram()
    }

    fun select(station: RadioStation) = scope.launch {
        request?.cancel()
        watchdog?.cancel()
        player?.pause()
        wantsPlayback = player != null
        retries = 0
        mutableState.update { it.copy(station = station, program = null, error = null, playWhenReady = wantsPlayback) }
        updateProgram()
        if (wantsPlayback) fetchAndPlay()
    }

    fun selectAdjacent(offset: Int) {
        val index = tianjinRadioStations.indexOfFirst { it.channelId == state.value.station.channelId }
        tianjinRadioStations.getOrNull(index + offset)?.let(::select)
    }

    fun toggle() {
        scope.launch {
            if (wantsPlayback) {
                wantsPlayback = false
                request?.cancel()
                watchdog?.cancel()
                player?.pause()
                mutableState.update { it.copy(playWhenReady = false, isPlaying = false, status = PlaybackStatus.PAUSED) }
            } else if (player != null) {
                wantsPlayback = true
                retries = 0
                mutableState.update { it.copy(playWhenReady = true, error = null) }
                fetchAndPlay()
            }
        }
    }

    private fun fetchAndPlay() {
        request?.cancel()
        watchdog?.cancel()
        mutableState.update { it.copy(status = PlaybackStatus.FETCHING, isPlaying = false) }
        val station = state.value.station
        request = scope.launch {
            api.fetchPlayUrl(station).fold(
                onSuccess = { url ->
                    if (wantsPlayback && station.channelId == state.value.station.channelId) {
                        if (runCatching { requireNotNull(player).play(url) }.isFailure) {
                            fail("playback_failed")
                        } else {
                            watchdog = scope.launch {
                                delay(8_000)
                                if (wantsPlayback && !state.value.isPlaying) fail("playback_start_timeout")
                            }
                        }
                    }
                },
                onFailure = { fail("fetch_play_url_failed") },
            )
        }
    }

    private fun onPlayerEvent(event: String) {
        when (event) {
            "playing" -> if (wantsPlayback) {
                watchdog?.cancel()
                retries = 0
                mutableState.update { it.copy(status = PlaybackStatus.PLAYING, isPlaying = true, error = null) }
            }
            "buffering" -> if (wantsPlayback) mutableState.update { it.copy(status = PlaybackStatus.BUFFERING, isPlaying = false) }
            "paused" -> if (!wantsPlayback) mutableState.update { it.copy(status = PlaybackStatus.PAUSED, isPlaying = false) }
            "error" -> if (wantsPlayback) fail("playback_failed")
            "disconnected" -> {
                wantsPlayback = false
                request?.cancel()
                watchdog?.cancel()
                mutableState.update { it.copy(connected = false, status = PlaybackStatus.FAILED, isPlaying = false, playWhenReady = false, error = "connection_failed") }
            }
        }
    }

    private fun fail(reason: String) {
        if (!wantsPlayback) return
        request?.cancel()
        watchdog?.cancel()
        if (retries++ < 2) {
            request = scope.launch { delay(1_000); fetchAndPlay() }
        } else {
            wantsPlayback = false
            player?.pause()
            mutableState.update { it.copy(status = PlaybackStatus.FAILED, isPlaying = false, playWhenReady = false, error = reason) }
        }
    }

    private fun updateProgram() {
        programJob?.cancel()
        val station = state.value.station
        programJob = scope.launch {
            while (true) {
                val program = api.fetchCurrentProgram(station, LocalDate.now().toKotlinLocalDate()).getOrNull()
                if (station.channelId == state.value.station.channelId) mutableState.update { it.copy(program = program?.text) }
                delay(60_000)
            }
        }
    }

    override fun close() {
        player?.close()
        scope.cancel()
        dispatcher.close()
    }
}
