package io.github.benderblog.tianjinradio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.ui.PlayerView
import io.github.benderblog.tianjinradio.ui.RadioView
import io.github.benderblog.tianjinradio.ui.theme.TianjinRadioTheme
import io.github.benderblog.tianjinradio.viewmodel.RadioStateViewModel

class MainActivity : ComponentActivity() {
    private val viewModel by lazy { ViewModelProvider(this)[RadioStateViewModel::class.java] }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TianjinRadioTheme {
                val state by viewModel.uiState.collectAsState()
                var isFullscreen by rememberSaveable { mutableStateOf(false) }
                BackHandler(enabled = isFullscreen) { isFullscreen = false }
                val fullscreen = isFullscreen
                DisposableEffect(fullscreen) {
                    val insets = WindowCompat.getInsetsController(window, window.decorView)
                    val previousBehavior = insets.systemBarsBehavior
                    if (fullscreen) {
                        insets.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        insets.hide(WindowInsetsCompat.Type.systemBars())
                    }
                    onDispose {
                        if (fullscreen) {
                            insets.show(WindowInsetsCompat.Type.systemBars())
                            insets.systemBarsBehavior = previousBehavior
                        }
                    }
                }
                RadioView(
                    state = state,
                    onToggle = viewModel::togglePlayback,
                    onToggleSpeech = viewModel::toggleSpeech,
                    onPrevious = { viewModel.selectAdjacent(-1) },
                    onNext = { viewModel.selectAdjacent(1) },
                    onStationClick = viewModel::selectStation,
                    isFullscreen = isFullscreen,
                    onFullscreenChange = { isFullscreen = it },
                    video = { modifier ->
                        AndroidView(
                            factory = { context -> PlayerView(context).apply { useController = false } },
                            modifier = modifier,
                            update = { it.player = viewModel.videoPlayer() },
                            onRelease = { it.player = null },
                        )
                    },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.connect()
    }

    override fun onStop() {
        viewModel.disconnect()
        super.onStop()
    }
}
