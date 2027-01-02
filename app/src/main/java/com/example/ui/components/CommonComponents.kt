package com.example.ui.components

import androidx.compose.foundation.layout.fillMaxSize
import com.example.data.MediaRef
import com.example.data.SecureFiles
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.Image
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.CareCategory
import com.example.data.CarePostType
import com.example.data.ImageEncoder
import com.google.firebase.Timestamp
import kotlin.math.abs

@Composable
fun LocalDrawableAsyncImage(
    @DrawableRes resId: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(resId) else null
    AsyncImage(
        model = resId,
        contentDescription = contentDescription,
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = contentScale,
        modifier = modifier,
    )
}

@Composable
fun Base64PhotoImage(
    base64: String,
    cacheKey: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
) {
    val items = MediaRef.items(base64)
    // A small preview of a post shows its first item and how many more there are.
    if (items.size > 1) {
        Box(modifier = modifier) {
            Base64PhotoImage(items[0], "$cacheKey/0", contentDescription, Modifier.fillMaxSize(), contentScale)
            Text(
                text = "+${items.size - 1}",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
        return
    }
    if (SecureFiles.isVideo(base64)) {
        VideoTile(ref = base64, modifier = modifier)
        return
    }
    val bytes: Any? = when {
        // Files and picked items go to the image loader as they are, which scales them to fit.
        SecureFiles.isRef(base64) -> produceState<Any?>(null, base64) {
            value = runCatching { SecureFiles.open(base64) }.getOrNull()
        }.value
        SecureFiles.isPicked(base64) -> SecureFiles.pickedUri(base64)
        else -> remember(cacheKey, base64.length) { ImageEncoder.decodeBase64(base64) }
    }
    if (bytes != null) {
        AsyncImage(
            model = bytes,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier,
        )
    } else {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Image,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(36.dp),
            )
        }
    }
}

/** Members' pictures by user id, filled from the member directory. */
object MemberPhotos {
    var byId by mutableStateOf<Map<String, ImageBitmap>>(emptyMap())
    /** The signed-in member's id and picture, straight from Goat Account. */
    var mine by mutableStateOf<Pair<String, ImageBitmap>?>(null)
}

@Composable
fun MemberAvatar(
    name: String,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier,
    userId: String = "",
) {
    val own = MemberPhotos.mine?.takeIf { it.first == userId }?.second
    (own ?: MemberPhotos.byId[userId])?.let { photo ->
        Image(
            bitmap = photo,
            contentDescription = name,
            contentScale = ContentScale.Crop,
            modifier = modifier.size(size).clip(CircleShape),
        )
        return
    }
    val initials = remember(name) {
        name.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifEmpty { "G" }
    }
    val palette = listOf(
        MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer,
        MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer,
        MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer,
    )
    val (bg, fg) = palette[abs(name.hashCode()) % palette.size]

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bg.copy(alpha = 0.85f))
            .border(1.2.dp, Color.White.copy(alpha = 0.65f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials,
            style = if (size >= 56.dp) MaterialTheme.typography.titleLarge else MaterialTheme.typography.labelLarge,
            color = fg,
            fontWeight = FontWeight.Bold,
        )
    }
}

fun categoryIcon(category: CareCategory): ImageVector = when (category) {
    CareCategory.APP_STORE -> Icons.Rounded.Storefront
    CareCategory.GOATED_TV -> Icons.Rounded.LiveTv
    CareCategory.KEYBOARD -> Icons.Rounded.Keyboard
    CareCategory.BROWSER -> Icons.Rounded.Language
    CareCategory.TIPS_TRICKS -> Icons.Rounded.AutoAwesome
    CareCategory.REQUESTS -> Icons.Rounded.RocketLaunch
}

@Composable
fun CareCategoryBadge(
    category: CareCategory,
    modifier: Modifier = Modifier,
) {
    val (container, content) = when (category) {
        CareCategory.APP_STORE -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        CareCategory.GOATED_TV -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        CareCategory.KEYBOARD -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        CareCategory.BROWSER -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        CareCategory.TIPS_TRICKS -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        CareCategory.REQUESTS -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = container.copy(alpha = 0.78f),
        modifier = modifier.border(
            width = 1.dp,
            color = Color.White.copy(alpha = 0.45f),
            shape = RoundedCornerShape(999.dp),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = categoryIcon(category),
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = category.displayLabel,
                style = MaterialTheme.typography.labelSmall,
                color = content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun CareTypeBadge(
    postType: CarePostType,
    modifier: Modifier = Modifier,
) {
    val isQuestion = postType == CarePostType.QUESTION
    val container = if (isQuestion) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.primary
    }
    val content = if (isQuestion) {
        MaterialTheme.colorScheme.onSecondary
    } else {
        MaterialTheme.colorScheme.onPrimary
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = container.copy(alpha = 0.88f),
        modifier = modifier.border(
            width = 1.dp,
            color = Color.White.copy(alpha = 0.42f),
            shape = RoundedCornerShape(999.dp),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = if (isQuestion) Icons.AutoMirrored.Rounded.HelpOutline else Icons.Rounded.Lightbulb,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = postType.displayLabel,
                style = MaterialTheme.typography.labelSmall,
                color = content,
            )
        }
    }
}

@Composable
fun BouncyLikeButton(
    liked: Boolean,
    count: Long,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    activeTint: Color = MaterialTheme.colorScheme.secondary,
) {
    val scale by animateFloatAsState(
        targetValue = if (liked) 1.12f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "like_scale",
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.testTag(testTag),
        ) {
            Icon(
                imageVector = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = contentDescription,
                tint = if (liked) activeTint else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(22.dp)
                    .scale(scale),
            )
        }
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelLarge,
            color = if (liked) activeTint else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun PostReactionsBar(
    post: com.example.data.PhotoPost,
    selectedReaction: com.example.data.PostReaction?,
    onSelectReaction: (com.example.data.PostReaction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = com.example.ui.theme.LocalGlassTokens.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        com.example.data.PostReaction.entries.forEach { reaction ->
            val isSelected = selectedReaction == reaction
            val count = post.reactionCount(reaction)
            val scale by animateFloatAsState(
                targetValue = if (isSelected) 1.08f else 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
                label = "react_scale_${reaction.key}",
            )
            val pillShape = RoundedCornerShape(999.dp)
            Box(
                modifier = Modifier
                    .scale(scale)
                    .weight(1f)
                    .height(48.dp)
                    .clip(pillShape)
                    .padding(vertical = 7.dp)
                    .clip(pillShape)
                    .background(
                        if (isSelected) tokens.activeNavPill else tokens.chipUnselectedTint,
                        pillShape,
                    )
                    .border(
                        width = if (isSelected) 1.2.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else tokens.chipBorder,
                        shape = pillShape,
                    )
                    .clickable(
                        onClick = { onSelectReaction(reaction) },
                    )
                    .testTag("reaction_${post.id}_${reaction.key}"),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.padding(horizontal = 6.dp),
                ) {
                    Text(
                        text = reaction.emoji,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    if (count > 0L || isSelected) {
                        Text(
                            text = count.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyIllustratedCard(
    @DrawableRes imageRes: Int?,
    title: String,
    body: String,
    actionLabel: String,
    actionTestTag: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clearGlassCard(shape = RoundedCornerShape(26.dp)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (imageRes != null) {
                LocalDrawableAsyncImage(
                    resId = imageRes,
                    contentDescription = title,
                    modifier = Modifier
                        .size(132.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .border(1.5.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(24.dp)),
                )
                Spacer(modifier = Modifier.height(16.dp))
            } else {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RocketLaunch,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(30.dp),
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag(actionTestTag),
            ) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

fun formatRelativeTime(timestamp: Timestamp?): String {
    if (timestamp == null) return "Just now"
    val diffSec = ((System.currentTimeMillis() - timestamp.toDate().time) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> "Just now"
        diffSec < 3600L -> "${diffSec / 60L}m ago"
        diffSec < 86_400L -> "${diffSec / 3600L}h ago"
        diffSec < 604_800L -> "${diffSec / 86_400L}d ago"
        else -> "${diffSec / 604_800L}w ago"
    }
}
