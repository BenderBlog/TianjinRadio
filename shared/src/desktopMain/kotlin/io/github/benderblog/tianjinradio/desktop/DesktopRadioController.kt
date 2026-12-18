package io.github.benderblog.tianjinradio.desktop

import io.github.benderblog.tianjinradio.model.PlaybackStatus
import io.github.benderblog.tianjinradio.model.RadioStation
import io.github.benderblog.tianjinradio.model.RadioUiState
import io.github.benderblog.tianjinradio.model.tianjinRadioStations
import io.github.benderblog.tianjinradio.model.stationsFor
import io.github.benderblog.tianjinradio.model.ChannelType
import io.github.benderblog.tianjinradio.model.Program
import io.github.benderblog.tianjinradio.repository.RadioApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.cancellation.CancellationException
import org.openani.mediamp.MediaStatus
import org.openani.mediamp.mpv.MpvMediampPlayer
import org.openani.mediamp.playUri
import java.io.Closeable
import java.time.LocalDate
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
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
    private var programBoundaryJob: Job? = null
    private var wantsPlayback = false
    private var retries = 0
    private val selectionMutex = Mutex()
    private val player = runCatching {
        NativePlayer(scope) { event -> scope.launch {
            if (state.value.station.type == ChannelType.RADIO) onPlayerEvent(event)
        } }
    }.getOrNull()
    private val mutableVideoPlayer = MutableStateFlow<MpvMediampPlayer?>(null)
    val videoPlayer = mutableVideoPlayer.asStateFlow()

    private suspend fun ensureVideoPlayer(): MpvMediampPlayer {
        mutableVideoPlayer.value?.let { return it }
        val video = withContext(Dispatchers.Main.immediate) {
            MpvMediampPlayer(Any(), scope.coroutineContext)
        }
        mutableVideoPlayer.value = video
        scope.launch {
            video.state.collect { playback ->
                if (state.value.station.type != ChannelType.TV || !wantsPlayback) return@collect
                when {
                    playback.mediaStatus is MediaStatus.Error -> {
                        if (request?.isActive != true) fail("playback_failed")
                    }
                    playback.mediaStatus == MediaStatus.Ended -> {
                        if (request?.isActive != true) fail("playback_failed")
                    }
                    playback.isPlaying -> onPlayerEvent("playing")
                    playback.isBuffering -> onPlayerEvent("buffering")
                }
            }
        }
        return video
    }

    private suspend fun stopVideo() {
        mutableVideoPlayer.value?.let { video ->
            withContext(Dispatchers.Main.immediate) { video.stopPlayback() }
        }
    }

    init {
        mutableState.update { it.copy(connected = player != null, error = if (player == null) "connection_failed" else null) }
        updateProgram()
    }

    fun select(station: RadioStation) = scope.launch { selectionMutex.withLock {
        if (station.type == ChannelType.TV) {
            try {
                ensureVideoPlayer()
            } catch (error: CancellationException) {
                throw error
            } catch (_: LinkageError) {
                mutableState.update { it.copy(error = "connection_failed", status = PlaybackStatus.FAILED) }
                return@launch
            } catch (_: Exception) {
                mutableState.update { it.copy(error = "connection_failed", status = PlaybackStatus.FAILED) }
                return@launch
            }
        }
        request?.cancel()
        watchdog?.cancel()
        wantsPlayback = false
        player?.pause()
        stopVideo()
        wantsPlayback = player != null
        retries = 0
        mutableState.update { it.copy(station = station, program = null, error = null, playWhenReady = wantsPlayback) }
        updateProgram()
        if (wantsPlayback) fetchAndPlay()
    } }

    fun selectAdjacent(offset: Int) {
        val stations = stationsFor(state.value.station.type)
        val index = stations.indexOfFirst { it.channelId == state.value.station.channelId }
        stations.getOrNull(index + offset)?.let(::select)
    }

    fun toggle() {
        scope.launch {
            if (wantsPlayback) {
                wantsPlayback = false
                request?.cancel()
                watchdog?.cancel()
                player?.pause()
                stopVideo()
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
                        watchdog = scope.launch {
                            delay(8_000)
                            if (wantsPlayback && !state.value.isPlaying) fail("playback_start_timeout")
                        }
                        try {
                            if (station.type == ChannelType.TV) requireNotNull(videoPlayer.value).playUri(url)
                            else requireNotNull(player).play(url)
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            coroutineContext.ensureActive()
                            fail("playback_failed")
                        }
                    }
                },
                onFailure = { fail("fetch_play_url_failed") },
            )
        }
    }

    private suspend fun onPlayerEvent(event: String) {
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

    private suspend fun fail(reason: String) {
        if (!wantsPlayback) return
        val currentJob = currentCoroutineContext()[Job]
        if (request !== currentJob) request?.cancel()
        if (watchdog !== currentJob) watchdog?.cancel()
        if (retries++ < 2) {
            request = scope.launch { delay(1_000); fetchAndPlay() }
        } else {
            wantsPlayback = false
            player?.pause()
            stopVideo()
            mutableState.update { it.copy(status = PlaybackStatus.FAILED, isPlaying = false, playWhenReady = false, error = reason) }
        }
    }

    private fun updateProgram() {
        programJob?.cancel()
        programBoundaryJob?.cancel()
        val station = state.value.station
        scheduleProgramBoundary(null)
        programJob = scope.launch {
            while (true) {
                val date = LocalDate.now()
                val program = api.fetchCurrentProgram(station, date.toKotlinLocalDate()).getOrNull()
                if (station.channelId != state.value.station.channelId) return@launch
                if (date != LocalDate.now()) {
                    mutableState.update { it.copy(program = null) }
                    updateProgram()
                    return@launch
                }
                mutableState.update { it.copy(program = program?.text) }
                scheduleProgramBoundary(program)
                delay(60_000)
            }
        }
    }

    private fun scheduleProgramBoundary(program: Program?) {
        programBoundaryJob?.cancel()
        val zone = ZoneId.systemDefault()
        val now = ZonedDateTime.now(zone)
        val midnight = now.toLocalDate().plusDays(1).atStartOfDay(zone)
        val end = program?.let {
            LocalDateTime.parse(it.endTime, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")).atZone(zone)
        }
        val boundary = if (end != null && end.isBefore(midnight)) end else midnight
        val wait = Duration.between(now, boundary).toMillis().coerceAtLeast(1)
        programBoundaryJob = scope.launch {
            delay(wait)
            mutableState.update { it.copy(program = null) }
            updateProgram()
        }
    }

    override fun close() {
        mutableVideoPlayer.value?.close()
        player?.close()
        scope.cancel()
        dispatcher.close()
    }
}
