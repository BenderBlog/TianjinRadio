package io.github.benderblog.tianjinradio.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import coil3.compose.AsyncImage
import io.github.benderblog.tianjinradio.ui.icon.pause
import io.github.benderblog.tianjinradio.ui.icon.play_arrow
import io.github.benderblog.tianjinradio.ui.icon.skip_next
import io.github.benderblog.tianjinradio.ui.icon.skip_previous
import io.github.benderblog.tianjinradio.ui.icon.fullscreen
import io.github.benderblog.tianjinradio.model.PlaybackStatus
import io.github.benderblog.tianjinradio.model.RadioUiState
import io.github.benderblog.tianjinradio.model.ChannelType

@Composable
fun RadioPlayer(
    state: RadioUiState,
    onToggle: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onFullscreen: () -> Unit,
    onToggleSpeech: () -> Unit,
    video: @Composable (Modifier) -> Unit,
) {
    val stationName = state.station.localizedName()
    Column(verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        if (state.station.type == ChannelType.TV) {
            video(Modifier.widthIn(max = 480.dp).fillMaxWidth().aspectRatio(16f / 9f))
        } else AsyncImage(
            model = state.station.iconUrl,
            contentDescription = stationName,
            modifier = Modifier.size(200.dp).clip(RoundedCornerShape(48.dp)),
        )
        Text(stationName, modifier = Modifier.padding(vertical = 16.dp))
        when {
            state.offline -> Text(radioText("network_disconnected"))
            state.status == PlaybackStatus.FETCHING -> Text(radioText("fetching_play_url"))
            state.status == PlaybackStatus.BUFFERING -> Text(radioText("buffering"))
            state.status == PlaybackStatus.FAILED -> Text(radioText(state.error ?: "playback_failed"))
            state.error != null -> Text(radioText(state.error))
            else -> state.program?.let { Text(radioText("current_program", it)) }
        }
        if (state.station.type == ChannelType.RADIO && state.speechAvailable) {
            TextButton(onClick = onToggleSpeech, enabled = state.connected) {
                Text(radioText(if (state.speechEnabled) "speech_disable" else "speech_enable"))
            }
            if (state.speechEnabled) {
                when (state.speechStatus) {
                    "downloading" -> Text(radioText("speech_downloading", state.speechProgress))
                    "error" -> Text(radioText("speech_error"))
                    "listening" -> Text(state.speechText ?: radioText("speech_listening"), maxLines = 3, overflow = TextOverflow.Ellipsis)
                    else -> Text(radioText("speech_paused"))
                }
            }
        }
        Row(modifier = Modifier.padding(top = 8.dp)) {
            IconButton(onClick = onPrevious, enabled = state.connected) {
                Icon(skip_previous, contentDescription = radioText("previous_station"))
            }
            IconButton(onClick = onToggle, enabled = state.connected && !state.offline) {
                Icon(if (state.playWhenReady) pause else play_arrow,
                    contentDescription = radioText(if (state.playWhenReady) "pause" else "play"))
            }
            IconButton(onClick = onNext, enabled = state.connected) {
                Icon(skip_next, contentDescription = radioText("next_station"))
            }
            if (state.station.type == ChannelType.TV) {
                IconButton(onClick = onFullscreen) {
                    Icon(fullscreen, contentDescription = radioText("fullscreen"))
                }
            }
        }
    }
}
