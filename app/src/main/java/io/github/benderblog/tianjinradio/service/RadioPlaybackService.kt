package io.github.benderblog.tianjinradio.service

import android.content.res.Configuration
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Bundle
import android.content.Context
import android.util.Log
import androidx.annotation.OptIn
import androidx.annotation.StringRes
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSession.Builder
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import io.github.benderblog.tianjinradio.R
import io.github.benderblog.tianjinradio.ui.radioTextId
import io.github.benderblog.tianjinradio.model.RadioStation
import io.github.benderblog.tianjinradio.model.ChannelType
import io.github.benderblog.tianjinradio.model.PlaybackStatus
import io.github.benderblog.tianjinradio.model.Program
import io.github.benderblog.tianjinradio.model.tianjinRadioStations
import io.github.benderblog.tianjinradio.model.tianjinTvStations
import io.github.benderblog.tianjinradio.repository.RadioApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import kotlinx.datetime.toKotlinLocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.time.Duration.Companion.milliseconds

@OptIn(UnstableApi::class)
class RadioPlaybackService : MediaSessionService() {
    companion object {
        const val SELECT_STATION = "io.github.benderblog.tianjinradio.SELECT_STATION"
        const val TOGGLE_SPEECH = "io.github.benderblog.tianjinradio.TOGGLE_SPEECH"
        const val SPEECH_ENABLED = "speech_enabled"
        const val SPEECH_STATUS = "speech_status"
        const val SPEECH_TEXT = "speech_text"
        const val SPEECH_PROGRESS = "speech_progress"
        const val STATION_ID = "station_id"
        const val STATUS = "status"
        const val ERROR = "error"
        const val OFFLINE = "offline"
        const val PROGRAM = "program"
        const val FETCHING = PlaybackStatus.FETCHING
        const val BUFFERING = PlaybackStatus.BUFFERING
        const val PLAYING = PlaybackStatus.PLAYING
        const val PAUSED = PlaybackStatus.PAUSED
        const val FAILED = PlaybackStatus.FAILED
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val api = RadioApi()
    private val selectCommand = SessionCommand(SELECT_STATION, Bundle.EMPTY)
    private val speechCommand = SessionCommand(TOGGLE_SPEECH, Bundle.EMPTY)
    private lateinit var speech: RadioSpeech
    private val audioTap = RadioAudioTap { samples, rate -> speech.accept(samples, rate) }
    private var speechEnabled = false
    private var speechRunning = false
    private var speechStatus: String? = null
    private var speechText: String? = null
    private var speechProgress = 0
    private lateinit var player: ExoPlayer
    private var mediaSession: MediaSession? = null
    private var currentStation: RadioStation = tianjinRadioStations.first()
    private var requestJob: Job? = null
    private var watchdogJob: Job? = null
    private var programJob: Job? = null
    private var programBoundaryJob: Job? = null
    private var currentProgram: Program? = null
    private var retryCount = 0
    private var generation = 0L
    private var wantsPlayback = false
    private var changingPlayer = false
    private var offline = false
    private var status = PAUSED
    @StringRes private var message: Int? = null
    private lateinit var connectivity: ConnectivityManager

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            serviceScope.launch {
                val wasOffline = offline
                offline = false
                if (wasOffline && status == PAUSED) message = null
                publishState()
            }
        }

        override fun onLost(network: Network) {
            serviceScope.launch {
                if (connectivity.activeNetwork != null) return@launch
                offline = true
                wantsPlayback = false
                cancelAttempt()
                player.pause()
                status = PAUSED
                message = R.string.network_disconnected_resume
                publishState()
            }
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (changingPlayer) return
            wantsPlayback = playWhenReady
            if (!playWhenReady) {
                cancelAttempt()
                status = PAUSED
                publishState()
            } else if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST &&
                 !offline
            ) {
                message = null
                if (player.currentMediaItem == null || player.playerError != null) {
                    retryCount = 0
                    launchAttempt(0)
                } else {
                    startWatchdog(generation)
                }
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_BUFFERING && wantsPlayback) {
                status = BUFFERING
                publishState()
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            updateSpeech()
            if (isPlaying) {
                watchdogJob?.cancel()
                watchdogJob = null
                retryCount = 0
                status = PLAYING
                message = null
                publishState()
            } else publishState()
        }

        override fun onPlaybackSuppressionReasonChanged(playbackSuppressionReason: Int) {
            if (playbackSuppressionReason != Player.PLAYBACK_SUPPRESSION_REASON_NONE) {
                watchdogJob?.cancel()
                watchdogJob = null
            } else if (wantsPlayback && !player.isPlaying && player.currentMediaItem != null) {
                startWatchdog(generation)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            if (wantsPlayback && requestJob?.isActive != true) {
                Log.w("RadioPlayback", "Playback failed", error)
                handleFailure(R.string.playback_failed)
            }
        }
    }

    private val sessionCallback = object : MediaSession.Callback {
        override fun onConnectAsync(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): ListenableFuture<MediaSession.ConnectionResult> {
            val builder = MediaSession.ConnectionResult.AcceptedResultBuilder(session, controller)
            if (controller.packageName == packageName) {
                val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                    .buildUpon().add(selectCommand).add(speechCommand).build()
                builder.setAvailableSessionCommands(commands)
            }
            return Futures.immediateFuture(builder.build())
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            if (controller.packageName != packageName) {
                return Futures.immediateFuture(SessionResult(SessionError.ERROR_NOT_SUPPORTED))
            }
            if (customCommand.customAction == TOGGLE_SPEECH) {
                if (currentStation.type != ChannelType.RADIO) return Futures.immediateFuture(SessionResult(SessionError.ERROR_BAD_VALUE))
                speechEnabled = !speechEnabled
                updateSpeech()
                publishState()
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
            if (customCommand.customAction != SELECT_STATION) return Futures.immediateFuture(SessionResult(SessionError.ERROR_NOT_SUPPORTED))
            val station = (tianjinRadioStations + tianjinTvStations).firstOrNull { it.channelId == args.getString(STATION_ID) }
                ?: return Futures.immediateFuture(SessionResult(SessionError.ERROR_BAD_VALUE))
            selectStation(station)
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }

    override fun onCreate() {
        super.onCreate()
        speech = RadioSpeech(filesDir.resolve("speech-model"), serviceScope) { newStatus, text, progress ->
            speechStatus = newStatus
            if (text != null) speechText = text
            speechProgress = progress
            audioTap.enabled = newStatus == "listening" && speechEnabled && player.isPlaying
            publishState()
        }
        val renderers = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioOutputPlaybackParameters: Boolean): AudioSink =
                DefaultAudioSink.Builder(context).setAudioProcessors(arrayOf(audioTap))
                    .setEnableAudioOutputPlaybackParameters(enableAudioOutputPlaybackParameters).build()
        }
        player = ExoPlayer.Builder(this, renderers).build().apply {
            setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
                true,
            )
            addListener(playerListener)
        }
        mediaSession = Builder(this, player).setCallback(sessionCallback).build()
        connectivity = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        val capabilities = connectivity.getNetworkCapabilities(connectivity.activeNetwork)
        offline = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) != true
        connectivity.registerDefaultNetworkCallback(networkCallback)
        publishState()
        startProgramUpdates()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    private fun selectStation(station: RadioStation) {
        cancelAttempt()
        stopSpeech()
        if (station.type == ChannelType.TV) speechEnabled = false
        currentStation = station
        currentProgram = null
        startProgramUpdates()
        retryCount = 0
        message = null
        wantsPlayback = !offline
        changingPlayer = true
        player.stop()
        player.clearMediaItems()
        player.playWhenReady = wantsPlayback
        changingPlayer = false
        if (offline) {
            status = PAUSED
            message = R.string.network_unavailable_resume
            publishState()
        } else {
            launchAttempt(0)
        }
    }

    private fun cancelAttempt() {
        generation++
        requestJob?.cancel()
        requestJob = null
        watchdogJob?.cancel()
        watchdogJob = null
    }

    private fun launchAttempt(delayMillis: Long) {
        val station = currentStation
        val attempt = ++generation
        requestJob?.cancel()
        watchdogJob?.cancel()
        status = FETCHING
        publishState()
        val job = serviceScope.launch(start = CoroutineStart.LAZY) {
            if (delayMillis > 0) delay(delayMillis.milliseconds)
            val result = api.fetchPlayUrl(station)
            if (attempt != generation || !wantsPlayback || offline) return@launch
            result.fold(
                onSuccess = { url ->
                    val metadata = MediaMetadata.Builder().setTitle(stationName(station))
                        .setArtworkUri(station.iconUrl.toUri()).build()
                    val item = MediaItem.Builder().setMediaId(station.channelId).setUri(url)
                        .setMimeType(MimeTypes.APPLICATION_M3U8).setMediaMetadata(metadata).build()
                    changingPlayer = true
                    player.setMediaItem(item)
                    player.prepare()
                    player.playWhenReady = true
                    changingPlayer = false
                    startWatchdog(attempt)
                },
                onFailure = {
                    Log.w("RadioPlayback", "Failed to get playback URL", it)
                    handleFailure(R.string.fetch_play_url_failed)
                },
            )
        }
        requestJob = job
        job.start()
    }

    private fun startWatchdog(attempt: Long) {
        watchdogJob?.cancel()
        watchdogJob = serviceScope.launch {
            delay(8_000.milliseconds)
            if (attempt == generation && wantsPlayback && !player.isPlaying &&
                player.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE
            ) handleFailure(R.string.playback_start_timeout)
        }
    }

    private fun handleFailure(@StringRes reason: Int) {
        if (!wantsPlayback || offline) return
        cancelAttempt()
        if (retryCount >= 2) {
            wantsPlayback = false
            changingPlayer = true
            player.pause()
            changingPlayer = false
            status = FAILED
            message = reason
            publishState()
            return
        }
        retryCount++
        message = reason
        launchAttempt(1_000)
    }

    private fun publishState() {
        mediaSession?.sessionExtras = Bundle().apply {
            putString(STATION_ID, currentStation.channelId)
            putString(STATUS, status)
            putInt(ERROR, message ?: 0)
            putBoolean(OFFLINE, offline)
            putString(PROGRAM, currentProgram?.text)
            putBoolean(SPEECH_ENABLED, speechEnabled)
            putString(SPEECH_STATUS, speechStatus)
            putString(SPEECH_TEXT, speechText)
            putInt(SPEECH_PROGRESS, speechProgress)
        }
    }

    private fun updateSpeech() {
        if (speechEnabled && currentStation.type == ChannelType.RADIO && player.isPlaying) {
            if (!speechRunning) {
                speechRunning = true
                speechText = null
                speech.start()
            }
        } else stopSpeech()
    }

    private fun stopSpeech() {
        audioTap.enabled = false
        if (speechRunning) speech.stop()
        speechRunning = false
        speechStatus = null
        speechText = null
        speechProgress = 0
    }

    private fun startProgramUpdates() {
        programJob?.cancel()
        programBoundaryJob?.cancel()
        val station = currentStation
        scheduleProgramBoundary()
        programJob = serviceScope.launch {
            while (true) {
                val date = LocalDate.now()
                val result = api.fetchCurrentProgram(station, date.toKotlinLocalDate())
                if (station.channelId != currentStation.channelId) return@launch
                if (date != LocalDate.now()) {
                    currentProgram = null
                    publishState()
                    startProgramUpdates()
                    return@launch
                }
                result.onFailure { Log.w("RadioPlayback", "Failed to get current program", it) }
                currentProgram = result.getOrNull()
                publishState()
                scheduleProgramBoundary()
                delay(60_000.milliseconds)
            }
        }
    }

    private fun scheduleProgramBoundary() {
        programBoundaryJob?.cancel()
        val zone = ZoneId.systemDefault()
        val now = java.time.ZonedDateTime.now(zone)
        val midnight = now.toLocalDate().plusDays(1).atStartOfDay(zone)
        val programEnd = currentProgram?.let {
            LocalDateTime.parse(it.endTime, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
                .atZone(zone)
        }
        val boundary = if (programEnd != null && programEnd.isBefore(midnight)) programEnd else midnight
        val waitMillis = Duration.between(now, boundary).toMillis().coerceAtLeast(1)
        programBoundaryJob = serviceScope.launch {
            delay(waitMillis.milliseconds)
            currentProgram = null
            publishState()
            startProgramUpdates()
        }
    }

    private fun stationName(station: RadioStation): String =
        station.nameKey?.let { getString(radioTextId(it)) } ?: station.name

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val station = currentStation
        val item = player.currentMediaItem ?: return
        val index = player.currentMediaItemIndex
        if (index == C.INDEX_UNSET || item.mediaId != station.channelId) return
        val metadata = item.mediaMetadata.buildUpon().setTitle(stationName(station)).build()
        player.replaceMediaItem(index, item.buildUpon().setMediaMetadata(metadata).build())
    }

    override fun onDestroy() {
        stopSpeech()
        cancelAttempt()
        programJob?.cancel()
        programBoundaryJob?.cancel()
        serviceScope.cancel()
        connectivity.unregisterNetworkCallback(networkCallback)
        player.removeListener(playerListener)
        player.release()
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }
}
