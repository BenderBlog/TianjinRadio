package io.github.benderblog.tianjinradio.viewmodel

import android.app.Application
import android.content.ComponentName
import android.os.Bundle
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import io.github.benderblog.tianjinradio.R
import io.github.benderblog.tianjinradio.ui.radioTextKey
import io.github.benderblog.tianjinradio.model.RadioStation
import io.github.benderblog.tianjinradio.model.RadioUiState
import io.github.benderblog.tianjinradio.model.tianjinRadioStations
import io.github.benderblog.tianjinradio.model.tianjinTvStations
import io.github.benderblog.tianjinradio.model.stationsFor
import io.github.benderblog.tianjinradio.service.RadioPlaybackService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class RadioStateViewModel(application: Application) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(RadioUiState())
    val uiState = _uiState.asStateFlow()
    private var controller: MediaController? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private val selectCommand = SessionCommand(RadioPlaybackService.SELECT_STATION, Bundle.EMPTY)
    private val speechCommand = SessionCommand(RadioPlaybackService.TOGGLE_SPEECH, Bundle.EMPTY)

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            _uiState.update { it.copy(isPlaying = player.isPlaying, playWhenReady = player.playWhenReady) }
        }
    }

    private val controllerListener = object : MediaController.Listener {
        override fun onExtrasChanged(controller: MediaController, extras: Bundle) {
            updateExtras(extras)
        }

        override fun onDisconnected(controller: MediaController) {
            if (this@RadioStateViewModel.controller === controller) {
                this@RadioStateViewModel.controller = null
                _uiState.update { it.copy(connected = false, isPlaying = false) }
            }
        }
    }

    fun connect() {
        if (controllerFuture != null) return
        val context = getApplication<Application>()
        val token = SessionToken(context, ComponentName(context, RadioPlaybackService::class.java))
        val future = MediaController.Builder(context, token).setListener(controllerListener).buildAsync()
        controllerFuture = future
        future.addListener({
            if (controllerFuture !== future) return@addListener
            try {
                val connectedController = future.get()
                controller = connectedController
                connectedController.addListener(playerListener)
                _uiState.update {
                    it.copy(connected = true, isPlaying = connectedController.isPlaying,
                        playWhenReady = connectedController.playWhenReady, error = null)
                }
                updateExtras(connectedController.sessionExtras)
            } catch (error: Exception) {
                Log.w("RadioController", "Failed to connect to playback service", error)
                controllerFuture = null
                MediaController.releaseFuture(future)
                _uiState.update { it.copy(connected = false, error = "connection_failed") }
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun disconnect() {
        controller?.removeListener(playerListener)
        controller = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        _uiState.update { it.copy(connected = false, isPlaying = false) }
    }

    fun selectStation(station: RadioStation) {
        val connectedController = controller ?: return
        connectedController.sendCustomCommand(selectCommand, Bundle().apply {
            putString(RadioPlaybackService.STATION_ID, station.channelId)
        })
    }

    fun togglePlayback() {
        val connectedController = controller ?: return
        if (_uiState.value.offline) return
        if (connectedController.playWhenReady) {
            connectedController.pause()
        } else if (connectedController.currentMediaItem == null) {
            selectStation(_uiState.value.station)
        } else {
            connectedController.play()
        }
    }

    fun toggleSpeech() {
        controller?.sendCustomCommand(speechCommand, Bundle.EMPTY)
    }

    fun selectAdjacent(offset: Int) {
        val stations = stationsFor(_uiState.value.station.type)
        val index = stations.indexOfFirst { it.channelId == _uiState.value.station.channelId }
        val nextIndex = index + offset
        if (index >= 0 && nextIndex in stations.indices) selectStation(stations[nextIndex])
    }

    fun videoPlayer(): Player? = controller

    private fun updateExtras(extras: Bundle) {
        val station = (tianjinRadioStations + tianjinTvStations).firstOrNull {
            it.channelId == extras.getString(RadioPlaybackService.STATION_ID)
        }
        _uiState.update {
            it.copy(station = station ?: it.station,
                status = extras.getString(RadioPlaybackService.STATUS) ?: RadioPlaybackService.PAUSED,
                offline = extras.getBoolean(RadioPlaybackService.OFFLINE),
                program = extras.getString(RadioPlaybackService.PROGRAM),
                speechAvailable = true,
                speechEnabled = extras.getBoolean(RadioPlaybackService.SPEECH_ENABLED),
                speechStatus = extras.getString(RadioPlaybackService.SPEECH_STATUS),
                speechText = extras.getString(RadioPlaybackService.SPEECH_TEXT),
                speechProgress = extras.getInt(RadioPlaybackService.SPEECH_PROGRESS),
                error = extras.getInt(RadioPlaybackService.ERROR).takeIf { id -> id != 0 }?.let(::radioTextKey))
        }
    }

    override fun onCleared() {
        disconnect()
        super.onCleared()
    }
}
