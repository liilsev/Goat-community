package com.example.ui.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GOAT_ECOSYSTEM_APPS
import com.example.data.PhotoPost
import com.example.data.PostReaction
import com.example.data.UiState
import com.example.ui.components.Base64PhotoImage
import com.example.ui.components.BouncyLikeButton
import com.example.ui.components.EmptyIllustratedCard
import com.example.ui.components.GlassPill
import com.example.ui.components.LocalDrawableAsyncImage
import com.example.ui.components.MemberAvatar
import com.example.ui.components.PostReactionsBar
import com.example.ui.components.clearGlassCard
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.LocalGlassTokens

@Composable
fun PhotoFeedScreen(
    postsState: UiState<List<PhotoPost>>,
    likedPostIds: Set<String>,
    postReactions: Map<String, PostReaction>,
    currentUserId: String,
    onSharePhotoClick: () -> Unit,
    onOpenPost: (PhotoPost) -> Unit,
    onEditPost: (PhotoPost) -> Unit,
    onDeletePost: (PhotoPost) -> Unit,
    onToggleLike: (String) -> Unit,
    onReact: (String, PostReaction) -> Unit,
    onVisitAuthor: (String) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
) {
    var selectedFilter by remember { mutableStateOf("All") }
    var pendingDelete by remember { mutableStateOf<PhotoPost?>(null) }

    val filteredPosts by remember(postsState, selectedFilter, likedPostIds) {
        derivedStateOf {
            val list = (postsState as? UiState.Success)?.data.orEmpty()
            when (selectedFilter) {
                "All" -> list
                "Liked" -> list.filter { it.id in likedPostIds }
                else -> list.filter { it.goatName.equals(selectedFilter, ignoreCase = true) }
            }
        }
    }

    val tokens = LocalGlassTokens.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "hero_banner") {
            FeedHeroBanner(
                postCount = (postsState as? UiState.Success)?.data?.size ?: 0,
                onSharePhotoClick = onSharePhotoClick,
            )
        }

        // App filter row — clear frosted glass chips
        item(key = "filters") {
            val chipColors = FilterChipDefaults.filterChipColors(
                containerColor = tokens.chipUnselectedTint,
                labelColor = MaterialTheme.colorScheme.onSurface,
                iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.88f),
                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
            )
            val chipBorder = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = false,
                borderColor = tokens.chipBorder,
                borderWidth = 1.dp,
                selectedBorderColor = Color.White.copy(alpha = 0.55f),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = selectedFilter == "All",
                    onClick = { selectedFilter = "All" },
                    label = { Text("All Apps") },
                    shape = RoundedCornerShape(999.dp),
                    colors = chipColors,
                    border = chipBorder,
                    modifier = Modifier.testTag("feed_filter_all"),
                )
                FilterChip(
                    selected = selectedFilter == "Liked",
                    onClick = { selectedFilter = "Liked" },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = { Text("Liked") },
                    shape = RoundedCornerShape(999.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = tokens.chipUnselectedTint,
                        labelColor = MaterialTheme.colorScheme.onSurface,
                        iconColor = MaterialTheme.colorScheme.secondary,
                        selectedContainerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.88f),
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondary,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondary,
                    ),
                    border = chipBorder,
                    modifier = Modifier.testTag("feed_filter_liked"),
                )
                GOAT_ECOSYSTEM_APPS.take(4).forEach { appName ->
                    FilterChip(
                        selected = selectedFilter == appName,
                        onClick = {
                            selectedFilter = if (selectedFilter == appName) "All" else appName
                        },
                        label = { Text(appName) },
                        shape = RoundedCornerShape(999.dp),
                        colors = chipColors,
                        border = chipBorder,
                    )
                }
            }
        }

        when (postsState) {
            is UiState.Loading -> {
                item(key = "loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            is UiState.Error -> {
                item(key = "error") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = postsState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(18.dp),
                        )
                    }
                }
            }

            is UiState.Success -> {
                if (filteredPosts.isEmpty()) {
                    item(key = "empty") {
                        EmptyIllustratedCard(
                            imageRes = R.drawable.img_hub_appstore_1798720982174,
                            title = when (selectedFilter) {
                                "Liked" -> "No liked posts yet"
                                "All" -> stringResource(R.string.empty_feed_title)
                                else -> "No posts for $selectedFilter yet"
                            },
                            body = when (selectedFilter) {
                                "Liked" -> "Tap the heart on any app screenshot or post to save it here."
                                else -> stringResource(R.string.empty_feed_body)
                            },
                            actionLabel = if (selectedFilter == "All") {
                                stringResource(R.string.action_share_photo)
                            } else {
                                "Show All Apps"
                            },
                            actionTestTag = "empty_feed_action",
                            onAction = {
                                if (selectedFilter == "All") onSharePhotoClick() else selectedFilter = "All"
                            },
                        )
                    }
                } else {
                    items(filteredPosts, key = { it.id }) { post ->
                        PhotoPostCard(
                            post = post,
                            isLiked = post.id in likedPostIds,
                            selectedReaction = postReactions[post.id],
                            isAuthor = post.authorId == currentUserId,
                            onOpenPost = { onOpenPost(post) },
                            onToggleLike = { onToggleLike(post.id) },
                            onReact = { reaction -> onReact(post.id, reaction) },
                            onVisitAuthor = { onVisitAuthor(post.authorId) },
                            onEdit = { onEditPost(post) },
                            onDeleteRequest = { pendingDelete = post },
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { post ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = tokens.modalTint,
            title = { Text("Delete post?", style = MaterialTheme.typography.headlineSmall) },
            text = { Text("This removes your screenshot and caption from the Goat Community feed.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePost(post)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun FeedHeroBanner(
    postCount: Int,
    onSharePhotoClick: () -> Unit,
) {
    val tokens = LocalGlassTokens.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 7.5f)
            .clip(RoundedCornerShape(26.dp))
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        tokens.specularBorderTop,
                        tokens.specularBorderMid,
                        tokens.specularBorderBottom,
                    )
                ),
                shape = RoundedCornerShape(26.dp),
            )
            .clickable(onClick = onSharePhotoClick)
            .testTag("feed_hero_banner"),
    ) {
        LocalDrawableAsyncImage(
            resId = R.drawable.img_goat_hub_hero_1798720983028,
            contentDescription = stringResource(R.string.cd_hero_pasture),
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.72f),
                        )
                    )
                )
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Goat App Ecosystem",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                )
                Text(
                    text = if (postCount == 1) "1 app post shared" else "$postCount app posts shared by members",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.88f),
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            GlassPill(
                tint = MaterialTheme.colorScheme.secondary.copy(alpha = 0.86f),
                borderColor = Color.White.copy(alpha = 0.65f),
                horizontalPadding = 13.dp,
                verticalPadding = 8.dp,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddPhotoAlternate,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Post",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                )
            }
        }
    }
}

@Composable
fun PhotoPostCard(
    post: PhotoPost,
    isLiked: Boolean,
    selectedReaction: PostReaction?,
    isAuthor: Boolean,
    onOpenPost: () -> Unit,
    onToggleLike: () -> Unit,
    onReact: (PostReaction) -> Unit,
    onVisitAuthor: () -> Unit,
    onEdit: () -> Unit,
    onDeleteRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clearGlassCard(shape = RoundedCornerShape(26.dp))
            .clickable(onClick = onOpenPost)
            .testTag("photo_post_card_${post.id}"),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = !isAuthor, onClick = onVisitAuthor)
                        .padding(vertical = 2.dp),
                ) {
                    MemberAvatar(name = post.authorName, size = 40.dp, userId = post.authorId)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = post.authorName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val subtitle = buildString {
                            if (post.authorFarm.isNotBlank()) {
                                append(post.authorFarm)
                                append(" • ")
                            }
                            append(formatRelativeTime(post.createdAt))
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (isAuthor) {
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.testTag("post_menu_${post.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.cd_more_options),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("Edit post") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Edit, contentDescription = null)
                                },
                                onClick = {
                                    menuExpanded = false
                                    onEdit()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Delete post", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onDeleteRequest()
                                },
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(18.dp)),
            ) {
                Base64PhotoImage(
                    base64 = post.photoBase64,
                    cacheKey = post.id,
                    contentDescription = post.goatName.ifBlank { stringResource(R.string.cd_goat_photo) },
                    modifier = Modifier.fillMaxSize(),
                )
                if (post.goatName.isNotBlank() || post.breed.isNotBlank()) {
                    GlassPill(
                        tint = Color.Black.copy(alpha = 0.48f),
                        borderColor = Color.White.copy(alpha = 0.45f),
                        horizontalPadding = 10.dp,
                        verticalPadding = 5.dp,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = listOf(post.goatName, post.breed)
                                .filter { it.isNotBlank() }
                                .joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Text(
                text = post.caption,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )

            // Interactive Emoji Reactions Bar
            PostReactionsBar(
                post = post,
                selectedReaction = selectedReaction,
                onSelectReaction = onReact,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 12.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BouncyLikeButton(
                        liked = isLiked,
                        count = post.likesCount,
                        contentDescription = stringResource(
                            if (isLiked) R.string.cd_unlike_post else R.string.cd_like_post
                        ),
                        testTag = "like_button_${post.id}",
                        onClick = onToggleLike,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onOpenPost,
                            modifier = Modifier.testTag("comment_button_${post.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ChatBubbleOutline,
                                contentDescription = stringResource(R.string.cd_comment_post),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Text(
                            text = post.commentsCount.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                TextButton(
                    onClick = onOpenPost,
                    modifier = Modifier.testTag("view_comments_${post.id}"),
                ) {
                    Text(
                        text = when (post.commentsCount) {
                            0L -> "Add comment"
                            1L -> "1 comment"
                            else -> "${post.commentsCount} comments"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
