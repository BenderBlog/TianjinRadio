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
    private val isMac = System.getProperty("os.name").startsWith("Mac")
    private val videoDispatcher = if (isMac) dispatcher else Dispatchers.Main.immediate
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
    private var speechRunning = false
    private val speech: DesktopSpeech = DesktopSpeech(scope) { status, text, progress, id ->
        val previousStatus = state.value.speechStatus
        mutableState.update { it.copy(speechStatus = status, speechText = text ?: it.speechText, speechProgress = progress) }
        if (status == "listening" && previousStatus != "listening") runCatching { player?.speech(id) }
        if (status == "error") runCatching { player?.stopSpeech() }
    }
    private val player: NativePlayer? = runCatching {
        NativePlayer(scope, { event -> scope.launch {
            if (state.value.station.type == ChannelType.RADIO) onPlayerEvent(event)
        } }, speech::accept)
    }.getOrNull()
    private val mutableVideoPlayer = MutableStateFlow<MpvMediampPlayer?>(null)
    val videoPlayer = mutableVideoPlayer.asStateFlow()

    private suspend fun ensureVideoPlayer(): MpvMediampPlayer {
        mutableVideoPlayer.value?.let { return it }
        val video = withContext(videoDispatcher) {
            MpvMediampPlayer(Any(), scope.coroutineContext, mainDispatcher = videoDispatcher)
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
            withContext(videoDispatcher) { video.stopPlayback() }
        }
    }

    private suspend fun prepareVideo(): Boolean {
        try {
            ensureVideoPlayer()
            return true
        } catch (error: CancellationException) {
            throw error
        } catch (_: LinkageError) {
            wantsPlayback = false
        } catch (_: Exception) {
            wantsPlayback = false
        }
        mutableState.update { it.copy(error = "connection_failed", status = PlaybackStatus.FAILED, playWhenReady = false) }
        return false
    }

    init {
        val os = System.getProperty("os.name")
        val speechAvailable = os.startsWith("Linux") || os.startsWith("Windows") || (os.startsWith("Mac") &&
            (System.getProperty("os.version").substringBefore('.').toIntOrNull() ?: 0) >= 27)
        mutableState.update { it.copy(connected = player != null, speechAvailable = speechAvailable, error = if (player == null) "connection_failed" else null) }
        updateProgram()
    }

    fun select(station: RadioStation) = scope.launch { selectionMutex.withLock {
        request?.cancel()
        watchdog?.cancel()
        stopSpeech()
        wantsPlayback = false
        player?.pause()
        stopVideo()
        wantsPlayback = player != null
        retries = 0
        mutableState.update { it.copy(station = station, program = null, error = null, playWhenReady = wantsPlayback,
            isPlaying = false, status = if (wantsPlayback) PlaybackStatus.FETCHING else PlaybackStatus.PAUSED,
            speechEnabled = it.speechEnabled && station.type == ChannelType.RADIO) }
        updateProgram()
        if (station.type == ChannelType.TV && wantsPlayback && !prepareVideo()) return@launch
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
                stopSpeech()
                wantsPlayback = false
                request?.cancel()
                watchdog?.cancel()
                player?.pause()
                stopVideo()
                mutableState.update { it.copy(playWhenReady = false, isPlaying = false, status = PlaybackStatus.PAUSED) }
            } else if (player != null) {
                wantsPlayback = true
                retries = 0
                mutableState.update { it.copy(playWhenReady = true, error = null, status = PlaybackStatus.FETCHING) }
                if (state.value.station.type == ChannelType.TV && !prepareVideo()) return@launch
                fetchAndPlay()
            }
        }
    }

    fun toggleSpeech() = scope.launch {
        if (state.value.station.type != ChannelType.RADIO || !state.value.speechAvailable) return@launch
        val enabled = !state.value.speechEnabled
        mutableState.update { it.copy(speechEnabled = enabled) }
        if (enabled && state.value.isPlaying) startSpeech() else stopSpeech()
    }

    private fun startSpeech() {
        if (speechRunning || !state.value.speechEnabled || state.value.station.type != ChannelType.RADIO) return
        speechRunning = true
        speech.start()
    }

    private fun stopSpeech() {
        if (speechRunning) {
            runCatching { player?.stopSpeech() }
            speech.stop()
        }
        speechRunning = false
        mutableState.update { it.copy(speechStatus = null, speechText = null, speechProgress = 0) }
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
                startSpeech()
            }
            "buffering" -> if (wantsPlayback) mutableState.update { it.copy(status = PlaybackStatus.BUFFERING, isPlaying = false) }
            "paused" -> if (!wantsPlayback) mutableState.update { it.copy(status = PlaybackStatus.PAUSED, isPlaying = false) }
            "error" -> if (wantsPlayback) fail("playback_failed")
            "speech_error" -> mutableState.update { it.copy(speechStatus = "error") }
            "disconnected" -> {
                stopSpeech()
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
            stopSpeech()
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
        fun closePlayers() {
            stopSpeech()
            mutableVideoPlayer.value?.close()
            player?.close()
            scope.cancel()
            dispatcher.close()
        }
        if (isMac) scope.launch { closePlayers() } else closePlayers()
    }
}
