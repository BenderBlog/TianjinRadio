package io.github.benderblog.tianjinradio.desktop

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.github.benderblog.tianjinradio.ui.RadioView
import org.openani.mediamp.mpv.compose.MpvMediampPlayerSurface

fun main() = application {
    val controller = remember { DesktopRadioController() }
    val state by controller.state.collectAsState()
    val videoPlayer by controller.videoPlayer.collectAsState()
    val windowState = rememberWindowState()
    var isFullscreen by remember { mutableStateOf(false) }
    var previousPlacement by remember { mutableStateOf(WindowPlacement.Floating) }
    fun setFullscreen(fullscreen: Boolean) {
        if (fullscreen == isFullscreen) return
        if (fullscreen) {
            previousPlacement = windowState.placement
            windowState.placement = WindowPlacement.Fullscreen
        } else {
            windowState.placement = previousPlacement
        }
        isFullscreen = fullscreen
    }
    LaunchedEffect(windowState.placement) {
        if (isFullscreen && windowState.placement != WindowPlacement.Fullscreen) isFullscreen = false
    }
    Window(
        onCloseRequest = { controller.close(); exitApplication() },
        state = windowState,
        title = "Tianjin Radio",
        onPreviewKeyEvent = {
            if (isFullscreen && it.type == KeyEventType.KeyDown && it.key == Key.Escape) {
                setFullscreen(false)
                true
            } else false
        },
    ) {
        MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
            RadioView(
                state = state,
                onToggle = controller::toggle,
                onToggleSpeech = controller::toggleSpeech,
                onPrevious = { controller.selectAdjacent(-1) },
                onNext = { controller.selectAdjacent(1) },
                onStationClick = controller::select,
                isFullscreen = isFullscreen,
                onFullscreenChange = ::setFullscreen,
                video = { modifier ->
                    Box(modifier) { videoPlayer?.let { MpvMediampPlayerSurface(it, Modifier.fillMaxSize()) } }
                },
            )
        }
    }
}
