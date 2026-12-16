package io.github.benderblog.tianjinradio.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.benderblog.tianjinradio.ui.icon.info
import io.github.benderblog.tianjinradio.model.RadioStation
import io.github.benderblog.tianjinradio.model.RadioUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadioView(
    state: RadioUiState,
    onToggle: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onStationClick: (RadioStation) -> Unit,
) {
    var showAboutDialog by rememberSaveable { mutableStateOf(false) }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(radioText("screen_title"), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            actions = { IconButton(onClick = { showAboutDialog = true }) { Icon(info, contentDescription = radioText("about_title")) } }
        )
    }) { paddingValues ->
        Column(modifier = Modifier.padding(paddingValues), horizontalAlignment = Alignment.CenterHorizontally) {
            RadioPlayer(state, onToggle, onPrevious, onNext)
            HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
            RadioList(onStationClick)
        }
    }
    if (showAboutDialog) {
        RadioAboutDialog(
            onDismiss = { showAboutDialog = false }
        )
    }
}
