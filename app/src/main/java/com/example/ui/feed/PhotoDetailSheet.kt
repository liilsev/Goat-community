package com.example.ui.feed

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.SentimentSatisfiedAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PhotoPost
import com.example.data.PostComment
import com.example.data.PostReaction
import com.example.data.UiState
import com.example.ui.components.Base64PhotoImage
import com.example.ui.components.BouncyLikeButton
import com.example.ui.components.ClearBlurGlassPanel
import com.example.ui.components.EmojiPickerPanel
import com.example.ui.components.GlassAmbientBackdrop
import com.example.ui.components.MemberAvatar
import com.example.ui.components.PostReactionsBar
import com.example.ui.components.clearGlassCard
import com.example.ui.components.formatRelativeTime
import com.example.ui.components.glassBackdropSource
import com.example.ui.components.rememberGlassBackdropState
import androidx.compose.foundation.clickable

@Composable
fun PhotoDetailScreen(
    post: PhotoPost,
    isLiked: Boolean,
    selectedReaction: PostReaction?,
    commentsState: UiState<List<PostComment>>,
    currentUserId: String,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onToggleLike: () -> Unit,
    onReact: (PostReaction) -> Unit,
    onVisitUser: (userId: String, fallbackName: String, fallbackHandle: String) -> Unit,
    onSendComment: (String, () -> Unit) -> Unit,
    onDeleteComment: (String) -> Unit,
) {
    BackHandler(onBack = onBack)

    var commentDraft by remember { mutableStateOf("") }
    var showEmojiPicker by remember { mutableStateOf(false) }
    val backdropState = rememberGlassBackdropState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        // Source layer: ambient backdrop + scrollable detail content
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassBackdropSource(backdropState),
        ) {
            GlassAmbientBackdrop()

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 74.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "post_hero") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(enabled = post.authorId != currentUserId) {
                                        onVisitUser(post.authorId, post.authorName, post.authorFarm)
                                    }
                                    .padding(vertical = 2.dp),
                            ) {
                                MemberAvatar(name = post.authorName, size = 42.dp, userId = post.authorId)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(post.authorName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = listOfNotNull(
                                            post.authorFarm.takeIf { it.isNotBlank() },
                                            formatRelativeTime(post.createdAt),
                                        ).joinToString(" • "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            BouncyLikeButton(
                                liked = isLiked,
                                count = post.likesCount,
                                contentDescription = stringResource(
                                    if (isLiked) R.string.cd_unlike_post else R.string.cd_like_post
                                ),
                                testTag = "detail_like_button",
                                onClick = onToggleLike,
                            )
                        }

                        Base64PhotoImage(
                            base64 = post.photoBase64,
                            cacheKey = post.id,
                            contentDescription = post.goatName.ifBlank { stringResource(R.string.cd_goat_photo) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(4f / 3f)
                                .clip(RoundedCornerShape(20.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
                        )

                        if (post.goatName.isNotBlank() || post.breed.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = listOf(post.goatName, post.breed)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" · "),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                )
                            }
                        }

                        Text(
                            text = post.caption,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        PostReactionsBar(
                            post = post,
                            selectedReaction = selectedReaction,
                            onSelectReaction = onReact,
                            modifier = Modifier.padding(horizontal = 0.dp),
                        )
                    }
                }

                item(key = "comments_header") {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                    Text(
                        text = "Comments (${post.commentsCount})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                when (commentsState) {
                    is UiState.Loading -> {
                        item(key = "comments_loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(28.dp))
                            }
                        }
                    }

                    is UiState.Error -> {
                        item(key = "comments_error") {
                            Text(
                                text = commentsState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }

                    is UiState.Success -> {
                        if (commentsState.data.isEmpty()) {
                            item(key = "comments_empty") {
                                Text(
                                    text = "No comments yet. Drop your thoughts!",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 12.dp),
                                )
                            }
                        } else {
                            items(commentsState.data, key = { it.id }) { comment ->
                                CommentBubble(
                                    authorName = comment.authorName,
                                    authorId = comment.authorId,
                                    text = comment.text,
                                    timeAgo = formatRelativeTime(comment.createdAt),
                                    canDelete = comment.authorId == currentUserId,
                                    onDelete = { onDeleteComment(comment.id) },
                                    onVisitAuthor = if (comment.authorId != currentUserId) {
                                        { onVisitUser(comment.authorId, comment.authorName, "") }
                                    } else null,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Sibling floating clear blur glass top bar
        ClearBlurGlassPanel(
            shape = RoundedCornerShape(24.dp),
            backdropState = backdropState,
            blurRadius = 24.dp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("photo_detail_back"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                    )
                }
                Text(
                    text = post.goatName.ifBlank { "App Post" },
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Sibling sticky clear blur glass composer with emoji drawer
        ClearBlurGlassPanel(
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
            backdropState = backdropState,
            blurRadius = 26.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
            ) {
                AnimatedVisibility(visible = showEmojiPicker) {
                    EmojiPickerPanel(
                        onEmojiSelected = { emoji ->
                            if (commentDraft.length + emoji.length <= 500) {
                                commentDraft += emoji
                            }
                        },
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    IconButton(
                        onClick = { showEmojiPicker = !showEmojiPicker },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("comment_emoji_toggle"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SentimentSatisfiedAlt,
                            contentDescription = stringResource(R.string.cd_toggle_emojis),
                            tint = if (showEmojiPicker) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    OutlinedTextField(
                        value = commentDraft,
                        onValueChange = { commentDraft = it.take(500) },
                        placeholder = { Text("Add a friendly comment...") },
                        maxLines = 3,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("comment_input"),
                    )
                    IconButton(
                        onClick = {
                            val text = commentDraft.trim()
                            if (text.isNotEmpty()) {
                                showEmojiPicker = false
                                onSendComment(text) { commentDraft = "" }
                            }
                        },
                        enabled = commentDraft.trim().isNotEmpty() && !isSubmitting,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("send_comment_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = stringResource(R.string.action_send),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CommentBubble(
    authorName: String,
    text: String,
    timeAgo: String,
    canDelete: Boolean,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onVisitAuthor: (() -> Unit)? = null,
    authorId: String = "",
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        MemberAvatar(
            name = authorName,
            userId = authorId,
            size = 34.dp,
            modifier = if (onVisitAuthor != null) {
                Modifier
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .clickable(onClick = onVisitAuthor)
            } else Modifier,
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .clearGlassCard(shape = RoundedCornerShape(18.dp)),
        ) {
            Column(modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = authorName,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = timeAgo,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (canDelete) {
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(end = 4.dp),
                )
            }
        }
    }
}
