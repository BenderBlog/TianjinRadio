package io.github.benderblog.tianjinradio.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.benderblog.tianjinradio.ui.icon.pause
import io.github.benderblog.tianjinradio.ui.icon.play_arrow
import io.github.benderblog.tianjinradio.ui.icon.skip_next
import io.github.benderblog.tianjinradio.ui.icon.skip_previous
import io.github.benderblog.tianjinradio.R
import io.github.benderblog.tianjinradio.service.RadioPlaybackService
import io.github.benderblog.tianjinradio.viewmodel.RadioUiState

@Composable
fun RadioPlayer(
    state: RadioUiState,
    onToggle: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    val stationName = state.station.localizedName()
    Column(verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        AsyncImage(
            model = state.station.iconUrl,
            contentDescription = stationName,
            modifier = Modifier.size(200.dp).clip(RoundedCornerShape(48.dp)),
        )
        Text(stationName, modifier = Modifier.padding(vertical = 16.dp))
        when {
            state.offline -> Text(stringResource(R.string.network_disconnected))
            state.status == RadioPlaybackService.FETCHING -> Text(stringResource(R.string.fetching_play_url))
            state.status == RadioPlaybackService.BUFFERING -> Text(stringResource(R.string.buffering))
            state.status == RadioPlaybackService.FAILED -> Text(stringResource(state.error ?: R.string.playback_failed))
            state.error != null -> Text(stringResource(state.error))
            else -> state.program?.let { Text(stringResource(R.string.current_program, it)) }
        }
        Row(modifier = Modifier.padding(top = 8.dp)) {
            IconButton(onClick = onPrevious, enabled = state.connected) {
                Icon(skip_previous, contentDescription = stringResource(R.string.previous_station))
            }
            IconButton(onClick = onToggle, enabled = state.connected && !state.offline) {
                Icon(if (state.playWhenReady) pause else play_arrow,
                    contentDescription = stringResource(if (state.playWhenReady) R.string.pause else R.string.play))
            }
            IconButton(onClick = onNext, enabled = state.connected) {
                Icon(skip_next, contentDescription = stringResource(R.string.next_station))
            }
        }
    }
}
