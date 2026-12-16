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
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.painterResource
import io.github.benderblog.tianjinradio.resources.Res
import io.github.benderblog.tianjinradio.resources.radio_dango

@Composable
fun RadioAboutDialog(onDismiss: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    AlertDialog(
        icon = {
            Image(
                painter = painterResource(Res.drawable.radio_dango),
                contentDescription = null,
                modifier = Modifier.size(80.dp).clip(RoundedCornerShape(20.dp)),
            )
        },
        title = {
            Text(radioText("about_title"))
        },
        text = {
            Text(radioText("about_description"))
        },
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(radioText("confirm"))
            }
        },
        dismissButton = {
            TextButton(onClick = { uriHandler.openUri("https://github.com/BenderBlog/TianjinRadio") }) {
                Text(radioText("view_on_github"))
            }
        },
    )
}
