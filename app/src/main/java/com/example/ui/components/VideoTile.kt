package com.example.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.PlayerView
import com.example.data.SecureFiles
import com.example.media.SecureDataSource

/** A video with a play button. Nothing is downloaded until it is played. */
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

/** Plays while downloading: pieces are fetched and decrypted as the player reaches them. */
@OptIn(UnstableApi::class)
@Composable
private fun VideoPlayerDialog(ref: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val player = remember(ref) {
        ExoPlayer.Builder(context).build().apply {
            val source = ProgressiveMediaSource.Factory { SecureDataSource(ref) }
            setMediaSource(source.createMediaSource(MediaItem.fromUri(Uri.parse("goat://video"))))
            addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    Toast.makeText(context, "Could not play this video.", Toast.LENGTH_LONG).show()
                }
            })
            playWhenReady = true
            prepare()
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            AndroidView(
                factory = { viewContext ->
                    PlayerView(viewContext).apply {
                        this.player = player
                        setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
                        keepScreenOn = true
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 42.dp, end = 16.dp),
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
            }
        }
    }
}
