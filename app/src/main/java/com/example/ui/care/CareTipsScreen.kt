package com.example.ui.care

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.outlined.ThumbUp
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import com.example.data.BUNDLED_ESSENTIAL_GUIDES
import com.example.data.CareCategory
import com.example.data.CarePostType
import com.example.data.CareTip
import com.example.data.EssentialGuide
import com.example.data.UiState
import com.example.ui.components.CareCategoryBadge
import com.example.ui.components.CareTypeBadge
import com.example.ui.components.EmptyIllustratedCard
import com.example.ui.components.GlassPill
import com.example.ui.components.LocalDrawableAsyncImage
import com.example.ui.components.MemberAvatar
import com.example.ui.components.categoryIcon
import com.example.ui.components.clearGlassCard
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.LocalGlassTokens

@Composable
fun CareTipsScreen(
    tipsState: UiState<List<CareTip>>,
    helpfulTipIds: Set<String>,
    currentUserId: String,
    onCreateTipClick: (CarePostType) -> Unit,
    onOpenTip: (CareTip) -> Unit,
    onEditTip: (CareTip) -> Unit,
    onDeleteTip: (CareTip) -> Unit,
    onToggleHelpful: (String) -> Unit,
    onOpenGuide: (EssentialGuide) -> Unit,
    onVisitAuthor: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    topPadding: androidx.compose.ui.unit.Dp = 8.dp,
    bottomPadding: androidx.compose.ui.unit.Dp = 104.dp,
) {
    var selectedTypeFilter by remember { mutableStateOf<CarePostType?>(null) }
    var selectedCategory by remember { mutableStateOf<CareCategory?>(null) }
    var pendingDelete by remember { mutableStateOf<CareTip?>(null) }

    val filteredTips by remember(tipsState, selectedTypeFilter, selectedCategory) {
        derivedStateOf {
            val all = (tipsState as? UiState.Success)?.data.orEmpty()
            all.filter { tip ->
                val matchesType = selectedTypeFilter == null || tip.parsedType == selectedTypeFilter
                val matchesCat = selectedCategory == null || tip.parsedCategory == selectedCategory
                matchesType && matchesCat
            }
        }
    }

    val tokens = LocalGlassTokens.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = topPadding, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Essential Starter Guides horizontal carousel
        item(key = "guides_header") {
            Text(
                text = stringResource(R.string.essential_guides_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        item(key = "guides_carousel") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(BUNDLED_ESSENTIAL_GUIDES, key = { it.id }) { guide ->
                    EssentialGuideCard(
                        guide = guide,
                        onClick = { onOpenGuide(guide) },
                    )
                }
            }
        }

        // Community section header
        item(key = "community_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.community_discussions_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        // Tip / Questions segmented filter
        item(key = "type_toggle") {
            val options = listOf<Pair<CarePostType?, String>>(
                null to "All",
                CarePostType.ADVICE to "Tips",
                CarePostType.QUESTION to "Questions",
            )
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                options.forEachIndexed { index, (type, label) ->
                    SegmentedButton(
                        selected = selectedTypeFilter == type,
                        onClick = { selectedTypeFilter = type },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = tokens.activeNavPill,
                            activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            inactiveContainerColor = tokens.chipUnselectedTint,
                            inactiveContentColor = MaterialTheme.colorScheme.onSurface,
                            activeBorderColor = tokens.specularBorderTop,
                            inactiveBorderColor = tokens.chipBorder,
                        ),
                        modifier = Modifier.testTag("care_type_filter_${label.lowercase()}"),
                    ) {
                        Text(label)
                    }
                }
            }
        }

        // Category chips — clear frosted glass
        item(key = "category_chips") {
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
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("All Apps") },
                    shape = RoundedCornerShape(999.dp),
                    colors = chipColors,
                    border = chipBorder,
                    modifier = Modifier.testTag("care_category_all"),
                )
                CareCategory.entries.forEach { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = {
                            selectedCategory = if (selectedCategory == category) null else category
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = categoryIcon(category),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = { Text(category.displayLabel) },
                        shape = RoundedCornerShape(999.dp),
                        colors = chipColors,
                        border = chipBorder,
                        modifier = Modifier.testTag("care_category_${category.name.lowercase()}"),
                    )
                }
            }
        }

        when (tipsState) {
            is UiState.Loading -> {
                item(key = "care_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            is UiState.Error -> {
                item(key = "care_error") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    ) {
                        Text(
                            text = tipsState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(18.dp),
                        )
                    }
                }
            }

            is UiState.Success -> {
                if (filteredTips.isEmpty()) {
                    item(key = "care_empty") {
                        EmptyIllustratedCard(
                            imageRes = null,
                            title = stringResource(R.string.empty_care_title),
                            body = stringResource(R.string.empty_care_body),
                            actionLabel = if (selectedTypeFilter == CarePostType.QUESTION) {
                                stringResource(R.string.action_ask_question)
                            } else {
                                stringResource(R.string.action_post_tip)
                            },
                            actionTestTag = "empty_care_action",
                            onAction = {
                                onCreateTipClick(selectedTypeFilter ?: CarePostType.ADVICE)
                            },
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                } else {
                    items(filteredTips, key = { it.id }) { tip ->
                        CareTipCard(
                            tip = tip,
                            isHelpful = tip.id in helpfulTipIds,
                            isAuthor = tip.authorId == currentUserId,
                            onOpen = { onOpenTip(tip) },
                            onToggleHelpful = { onToggleHelpful(tip.id) },
                            onEdit = { onEditTip(tip) },
                            onDeleteRequest = { pendingDelete = tip },
                            onVisitAuthor = { onVisitAuthor(tip.authorId) },
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { tip ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = tokens.modalTint,
            title = { Text("Delete post?", style = MaterialTheme.typography.headlineSmall) },
            text = { Text("This removes \"${tip.title}\" from the App Hub.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTip(tip)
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
private fun EssentialGuideCard(
    guide: EssentialGuide,
    onClick: () -> Unit,
) {
    val tokens = LocalGlassTokens.current
    Box(
        modifier = Modifier
            .width(236.dp)
            .height(152.dp)
            .clip(RoundedCornerShape(24.dp))
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        tokens.specularBorderTop,
                        tokens.specularBorderMid,
                        tokens.specularBorderBottom,
                    )
                ),
                shape = RoundedCornerShape(24.dp),
            )
            .clickable(onClick = onClick)
            .testTag("guide_card_${guide.id}"),
    ) {
        LocalDrawableAsyncImage(
            resId = guide.imageRes,
            contentDescription = guide.title,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.08f),
                            Color.Black.copy(alpha = 0.78f),
                        )
                    )
                )
        )
        GlassPill(
            tint = Color.White.copy(alpha = 0.78f),
            borderColor = Color.White.copy(alpha = 0.85f),
            horizontalPadding = 10.dp,
            verticalPadding = 4.dp,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp),
        ) {
            Text(
                text = guide.category.displayLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(14.dp),
        ) {
            Text(
                text = guide.title,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = guide.readTime,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f),
            )
        }
    }
}

@Composable
fun CareTipCard(
    tip: CareTip,
    isHelpful: Boolean,
    isAuthor: Boolean,
    onOpen: () -> Unit,
    onToggleHelpful: () -> Unit,
    onEdit: () -> Unit,
    onDeleteRequest: () -> Unit,
    modifier: Modifier = Modifier,
    onVisitAuthor: (() -> Unit)? = null,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clearGlassCard(shape = RoundedCornerShape(24.dp))
            .clickable(onClick = onOpen)
            .testTag("care_tip_card_${tip.id}"),
    ) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 10.dp, top = 14.dp, bottom = 8.dp)) {
            // Top badges + optional author menu
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    CareTypeBadge(postType = tip.parsedType)
                    CareCategoryBadge(category = tip.parsedCategory)
                }
                if (isAuthor) {
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.testTag("tip_menu_${tip.id}"),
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
                                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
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

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = tip.title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 6.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = tip.body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 6.dp),
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Footer: author + helpful + replies
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .then(
                            if (onVisitAuthor != null && !isAuthor) {
                                Modifier.clickable(onClick = onVisitAuthor)
                            } else Modifier
                        )
                        .padding(vertical = 2.dp),
                ) {
                    MemberAvatar(name = tip.authorName, size = 28.dp, userId = tip.authorId)
                    Column {
                        Text(
                            text = tip.authorName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = formatRelativeTime(tip.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleHelpful,
                        modifier = Modifier.testTag("helpful_button_${tip.id}"),
                    ) {
                        Icon(
                            imageVector = if (isHelpful) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp,
                            contentDescription = stringResource(R.string.cd_helpful_tip),
                            tint = if (isHelpful) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Text(
                        text = tip.helpfulCount.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isHelpful) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = onOpen,
                        modifier = Modifier.testTag("reply_button_${tip.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChatBubbleOutline,
                            contentDescription = stringResource(R.string.cd_reply_tip),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Text(
                        text = tip.repliesCount.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 6.dp),
                    )
                }
            }
        }
    }
}
