package io.github.benderblog.tianjinradio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
                RadioView(
                    state = state,
                    onToggle = viewModel::togglePlayback,
                    onPrevious = { viewModel.selectAdjacent(-1) },
                    onNext = { viewModel.selectAdjacent(1) },
                    onStationClick = viewModel::selectStation,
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
