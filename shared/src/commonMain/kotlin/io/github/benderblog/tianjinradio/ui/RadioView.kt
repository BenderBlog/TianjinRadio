package io.github.benderblog.tianjinradio.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.benderblog.tianjinradio.ui.icon.info
import io.github.benderblog.tianjinradio.ui.icon.fullscreenExit
import io.github.benderblog.tianjinradio.ui.icon.pause
import io.github.benderblog.tianjinradio.ui.icon.play_arrow
import io.github.benderblog.tianjinradio.model.RadioStation
import io.github.benderblog.tianjinradio.model.RadioUiState
import io.github.benderblog.tianjinradio.model.ChannelType
import io.github.benderblog.tianjinradio.model.stationsFor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadioView(
    state: RadioUiState,
    onToggle: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleSpeech: () -> Unit,
    onStationClick: (RadioStation) -> Unit,
    isFullscreen: Boolean,
    onFullscreenChange: (Boolean) -> Unit,
    video: @Composable (Modifier) -> Unit,
) {
    var showAboutDialog by rememberSaveable { mutableStateOf(false) }
    var selectedType by rememberSaveable { mutableStateOf(ChannelType.RADIO) }
    LaunchedEffect(isFullscreen, state.station.type) {
        if (isFullscreen && state.station.type != ChannelType.TV) onFullscreenChange(false)
    }
    if (isFullscreen && state.station.type == ChannelType.TV) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            video(Modifier.fillMaxSize())
            IconButton(onClick = { onFullscreenChange(false) },
                modifier = Modifier.align(Alignment.TopEnd).background(Color.Black.copy(alpha = 0.55f), CircleShape)) {
                Icon(fullscreenExit, contentDescription = radioText("exit_fullscreen"), tint = Color.White)
            }
            IconButton(
                onClick = onToggle,
                enabled = state.connected && !state.offline,
                modifier = Modifier.align(Alignment.BottomCenter).background(Color.Black.copy(alpha = 0.55f), CircleShape),
            ) {
                Icon(if (state.playWhenReady) pause else play_arrow,
                    contentDescription = radioText(if (state.playWhenReady) "pause" else "play"), tint = Color.White)
            }
        }
        return
    }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(radioText("screen_title"), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            actions = { IconButton(onClick = { showAboutDialog = true }) { Icon(info, contentDescription = radioText("about_title")) } }
        )
    }) { paddingValues ->
        Column(modifier = Modifier.padding(paddingValues), horizontalAlignment = Alignment.CenterHorizontally) {
            RadioPlayer(state, onToggle, onPrevious, onNext, { onFullscreenChange(true) }, onToggleSpeech, video)
            HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
            TabRow(selectedTabIndex = selectedType.ordinal) {
                ChannelType.entries.forEach { type ->
                    Tab(selected = selectedType == type, onClick = { selectedType = type },
                        text = { Text(radioText(if (type == ChannelType.RADIO) "radio" else "television")) })
                }
            }
            RadioList(stationsFor(selectedType), onStationClick)
        }
    }
    if (showAboutDialog) {
        RadioAboutDialog(
            onDismiss = { showAboutDialog = false }
        )
    }
}
