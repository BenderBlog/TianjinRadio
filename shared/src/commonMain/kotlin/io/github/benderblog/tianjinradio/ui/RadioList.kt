package io.github.benderblog.tianjinradio.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.benderblog.tianjinradio.model.RadioStation

@Composable
internal fun RadioStation.localizedName(): String =
    nameKey?.let { radioText(it) } ?: name

@Composable
fun RadioList(stations: List<RadioStation>, onStationClick: (RadioStation) -> Unit, modifier: Modifier = Modifier) {
    LazyColumn(modifier = modifier) {
        items(stations, key = { it.channelId }) { station ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clickable { onStationClick(station) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                if (station.iconUrl.isNotEmpty()) AsyncImage(
                    model = station.iconUrl,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)),
                ) else Text("TV", modifier = Modifier.size(48.dp).padding(8.dp))
                Text(station.localizedName(), modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}
