package io.github.benderblog.tianjinradio.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.benderblog.tianjinradio.R

@Composable
fun RadioAboutDialog(onDismiss: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    AlertDialog(
        icon = {
            Image(
                painter = painterResource(R.drawable.radio_dango),
                contentDescription = null,
                modifier = Modifier.size(80.dp).clip(RoundedCornerShape(20.dp)),
            )
        },
        title = {
            Text(stringResource(R.string.about_title))
        },
        text = {
            Text(stringResource(R.string.about_description))
        },
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = { uriHandler.openUri("https://github.com/BenderBlog/TianjinRadio") }) {
                Text(stringResource(R.string.view_on_github))
            }
        },
    )
}
