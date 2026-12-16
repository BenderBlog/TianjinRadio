package io.github.benderblog.tianjinradio.desktop

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import io.github.benderblog.tianjinradio.ui.RadioView

fun main() = application {
    val controller = remember { DesktopRadioController() }
    val state by controller.state.collectAsState()
    Window(onCloseRequest = { controller.close(); exitApplication() }, title = "Tianjin Radio") {
        MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
            RadioView(
                state = state,
                onToggle = controller::toggle,
                onPrevious = { controller.selectAdjacent(-1) },
                onNext = { controller.selectAdjacent(1) },
                onStationClick = controller::select,
            )
        }
    }
}
