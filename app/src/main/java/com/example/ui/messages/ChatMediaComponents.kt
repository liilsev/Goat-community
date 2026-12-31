package com.example.ui.messages

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.MAX_VOICE_DURATION_SEC
import com.example.data.formatDurationSec
import com.example.ui.components.Base64PhotoImage
import com.example.ui.theme.LocalGlassTokens
import kotlin.math.abs

/**
 * Compact waveform voice note bubble rendered inside a chat message.
 */
@Composable
fun VoiceMessageBubbleContent(
    messageId: String,
    durationSec: Int,
    isMine: Boolean,
    isPlaying: Boolean,
    isLoading: Boolean = false,
    progress: Float,
    elapsedSec: Int,
    onTogglePlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val barHeights = remember(messageId) {
        val seed = abs(messageId.hashCode())
        List(18) { idx ->
            val hash = abs((seed + idx * 31) * 17)
            0.26f + (hash % 74) / 100f
        }
    }

    val fgColor = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
    val activeBarColor = if (isMine) Color.White else MaterialTheme.colorScheme.primary
    val inactiveBarColor = if (isMine) {
        Color.White.copy(alpha = 0.36f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.34f)
    }
    val playBg = if (isMine) {
        Color.White.copy(alpha = 0.24f)
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
    }

    Row(
        modifier = modifier
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .width(214.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        IconButton(
            onClick = onTogglePlay,
            enabled = !isLoading,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(playBg)
                .border(1.dp, fgColor.copy(alpha = 0.28f), CircleShape)
                .testTag("voice_play_$messageId"),
        ) {
            if (isLoading) {
                androidx.compose.material3.CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                )
            } else {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(
                        if (isPlaying) R.string.cd_stop_voice else R.string.cd_play_voice
                    ),
                    tint = if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                barHeights.forEachIndexed { idx, frac ->
                    val threshold = idx.toFloat() / barHeights.size.toFloat()
                    val lit = isPlaying && threshold <= progress
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height((24.dp * frac).coerceAtLeast(5.dp))
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (lit) activeBarColor else inactiveBarColor),
                    )
                }
            }

            Text(
                text = if (isPlaying) {
                    "${formatDurationSec(elapsedSec)} / ${formatDurationSec(durationSec)}"
                } else {
                    "Voice note · ${formatDurationSec(durationSec)}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = fgColor.copy(alpha = 0.86f),
            )
        }
    }
}

/**
 * Live recording bar displayed inside the sticky glass composer while recording a voice note.
 */
@Composable
fun ChatRecordingBar(
    elapsedSec: Int,
    amplitudes: List<Float>,
    onCancel: () -> Unit,
    onStopAndSend: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalGlassTokens.current
    val pulseTransition = rememberInfiniteTransition(label = "rec_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(600),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "rec_alpha",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        IconButton(
            onClick = onCancel,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f))
                .testTag("voice_cancel_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = stringResource(R.string.cd_cancel_voice),
                tint = MaterialTheme.colorScheme.error,
            )
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(tokens.pillTint)
                .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .alpha(pulseAlpha)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.error),
            )
            Text(
                text = formatDurationSec(elapsedSec),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                amplitudes.forEach { level ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height((22.dp * level).coerceAtLeast(4.dp))
                            .clip(RoundedCornerShape(999.dp))
                            .background(MaterialTheme.colorScheme.error.copy(alpha = 0.85f)),
                    )
                }
            }
            Text(
                text = "/${formatDurationSec(MAX_VOICE_DURATION_SEC)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        IconButton(
            onClick = onStopAndSend,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            modifier = Modifier
                .size(48.dp)
                .testTag("voice_send_button"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Send,
                contentDescription = stringResource(R.string.cd_send_voice),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * Full-screen dark frosted photo viewer when tapping an image bubble in direct chat.
 */
@Composable
fun FullScreenImageViewerDialog(
    imageBase64: String,
    cacheKey: String,
    caption: String,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.90f))
                .clickable(onClick = onDismiss),
        ) {
            Base64PhotoImage(
                base64 = imageBase64,
                cacheKey = cacheKey,
                contentDescription = caption.ifBlank { stringResource(R.string.cd_goat_photo) },
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .padding(horizontal = 12.dp),
            )

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 42.dp, end = 16.dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.18f)),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_close),
                    tint = Color.White,
                )
            }

            if (caption.isNotBlank()) {
                Spacer(modifier = Modifier.height(1.dp))
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                ) {
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White,
                    )
                }
            }
        }
    }
}

/**
 * Returns true when text consists purely of 1..3 emoji/symbol characters (for larger display).
 */
fun isEmojiOnlyShortText(text: String): Boolean {
    val trimmed = text.trim()
    if (trimmed.isEmpty() || trimmed.length > 14) return false
    var hasEmojiLike = false
    for (cp in trimmed.codePoints().toArray()) {
        if (Character.isWhitespace(cp) || cp == 0x200D || cp == 0xFE0F) continue
        val type = Character.getType(cp)
        val isSymbol = type == Character.OTHER_SYMBOL.toInt() || cp in 0x1F000..0x1FAFF || cp in 0x2600..0x27BF
        if (!isSymbol) return false
        hasEmojiLike = true
    }
    return hasEmojiLike
}
