package com.example.ui.components

import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.SecureFiles
import java.io.File

/** A video with a play button. The file is downloaded only when it is played. */
@Composable
fun VideoTile(ref: String, modifier: Modifier = Modifier) {
    var playing by remember { mutableStateOf(false) }
    Box(modifier = modifier.background(Color(0xFF15171C)), contentAlignment = Alignment.Center) {
        Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = "Play video",
            tint = Color.White,
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.22f))
                // A draft that is not uploaded yet has nothing to play.
                .clickable(enabled = SecureFiles.isRef(ref)) { playing = true }
                .padding(10.dp),
        )
    }
    if (playing) VideoPlayerDialog(ref) { playing = false }
}

@Composable
private fun VideoPlayerDialog(ref: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val file by produceState<File?>(null, ref) {
        value = runCatching { SecureFiles.open(ref) }
            .onFailure {
                Toast.makeText(context, it.message ?: "Could not load the video.", Toast.LENGTH_LONG).show()
                onDismiss()
            }
            .getOrNull()
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            val video = file
            if (video == null) {
                CircularProgressIndicator(color = Color.White)
            } else {
                AndroidView(
                    factory = { viewContext ->
                        VideoView(viewContext).apply {
                            val controls = MediaController(viewContext)
                            controls.setAnchorView(this)
                            setMediaController(controls)
                            setVideoPath(video.absolutePath)
                            setOnPreparedListener { start() }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopEnd).padding(top = 42.dp, end = 16.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
            }
        }
    }
}
