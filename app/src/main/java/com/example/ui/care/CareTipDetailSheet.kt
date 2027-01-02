package com.example.ui.care

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.data.CarePostType
import com.example.data.CareReply
import com.example.data.CareTip
import com.example.data.EssentialGuide
import com.example.data.UiState
import com.example.ui.components.CareCategoryBadge
import com.example.ui.components.CareTypeBadge
import com.example.ui.components.ClearBlurGlassPanel
import com.example.ui.components.GlassAmbientBackdrop
import com.example.ui.components.LocalDrawableAsyncImage
import com.example.ui.components.MemberAvatar
import com.example.ui.components.clearGlassCard
import com.example.ui.components.formatRelativeTime
import com.example.ui.components.glassBackdropSource
import com.example.ui.components.rememberGlassBackdropState
import com.example.ui.feed.CommentBubble
import com.example.ui.theme.LocalGlassTokens

@Composable
fun CareTipDetailScreen(
    tip: CareTip,
    isHelpful: Boolean,
    repliesState: UiState<List<CareReply>>,
    currentUserId: String,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onToggleHelpful: () -> Unit,
    onSendReply: (String, () -> Unit) -> Unit,
    onDeleteReply: (String) -> Unit,
    onVisitAuthor: (String) -> Unit = {},
) {
    BackHandler(onBack = onBack)

    var replyDraft by remember { mutableStateOf("") }
    val backdropState = rememberGlassBackdropState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        // Source layer: ambient backdrop + scrollable thread content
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
                item(key = "tip_content") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CareTypeBadge(postType = tip.parsedType)
                            CareCategoryBadge(category = tip.parsedCategory)
                        }

                        Text(
                            text = tip.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(enabled = tip.authorId != currentUserId) {
                                        onVisitAuthor(tip.authorId)
                                    }
                                    .padding(vertical = 2.dp),
                            ) {
                                MemberAvatar(name = tip.authorName, size = 38.dp, userId = tip.authorId)
                                Column {
                                    Text(tip.authorName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = listOfNotNull(
                                            tip.authorFarm.takeIf { it.isNotBlank() },
                                            formatRelativeTime(tip.createdAt),
                                        ).joinToString(" • "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Button(
                                onClick = onToggleHelpful,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isHelpful) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    contentColor = if (isHelpful) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("detail_helpful_button"),
                            ) {
                                Icon(
                                    imageVector = if (isHelpful) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Helpful · ${tip.helpfulCount}")
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clearGlassCard(shape = RoundedCornerShape(22.dp)),
                        ) {
                            Text(
                                text = tip.body,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                }

                item(key = "replies_header") {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = if (tip.parsedType == CarePostType.QUESTION) {
                            "Answers (${tip.repliesCount})"
                        } else {
                            "Replies (${tip.repliesCount})"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                when (repliesState) {
                    is UiState.Loading -> {
                        item(key = "replies_loading") {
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
                        item(key = "replies_error") {
                            Text(
                                text = repliesState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }

                    is UiState.Success -> {
                        if (repliesState.data.isEmpty()) {
                            item(key = "replies_empty") {
                                Text(
                                    text = if (tip.parsedType == CarePostType.QUESTION) {
                                        "No answers yet — share your experience to help out!"
                                    } else {
                                        "No replies yet. Add a tip or follow-up question."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 12.dp),
                                )
                            }
                        } else {
                            items(repliesState.data, key = { it.id }) { reply ->
                                CommentBubble(
                                    authorName = reply.authorName,
                                    authorId = reply.authorId,
                                    text = reply.text,
                                    timeAgo = formatRelativeTime(reply.createdAt),
                                    canDelete = reply.authorId == currentUserId,
                                    onDelete = { onDeleteReply(reply.id) },
                                    onVisitAuthor = if (reply.authorId != currentUserId) {
                                        { onVisitAuthor(reply.authorId) }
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
                    modifier = Modifier.testTag("care_detail_back"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                    )
                }
                Text(
                    text = if (tip.parsedType == CarePostType.QUESTION) "Question Thread" else "Tip / Guide",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Sibling sticky clear blur glass composer
        ClearBlurGlassPanel(
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
            backdropState = backdropState,
            blurRadius = 26.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = replyDraft,
                    onValueChange = { replyDraft = it.take(800) },
                    placeholder = {
                        Text(
                            if (tip.parsedType == CarePostType.QUESTION) {
                                "Share an answer..."
                            } else {
                                "Add a follow-up reply..."
                            }
                        )
                    },
                    maxLines = 4,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("reply_input"),
                )
                IconButton(
                    onClick = {
                        val text = replyDraft.trim()
                        if (text.isNotEmpty()) {
                            onSendReply(text) { replyDraft = "" }
                        }
                    },
                    enabled = replyDraft.trim().isNotEmpty() && !isSubmitting,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("send_reply_button"),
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EssentialGuideSheet(
    guide: EssentialGuide,
    onDismiss: () -> Unit,
    onAskQuestion: () -> Unit,
) {
    val tokens = LocalGlassTokens.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = tokens.modalTint,
        scrimColor = tokens.scrimTint,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CareCategoryBadge(category = guide.category)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close))
                }
            }

            LocalDrawableAsyncImage(
                resId = guide.imageRes,
                contentDescription = guide.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                    .clip(RoundedCornerShape(20.dp)),
            )

            Text(
                text = guide.title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = guide.summary,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            guide.checklist.forEachIndexed { idx, step ->
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Text(
                        text = step,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Button(
                onClick = {
                    onDismiss()
                    onAskQuestion()
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            ) {
                Text("Ask a question about ${guide.category.displayLabel}")
            }
        }
    }
}
